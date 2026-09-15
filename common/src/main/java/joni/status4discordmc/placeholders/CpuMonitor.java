package joni.status4discordmc.placeholders;

import java.io.BufferedReader;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;
import java.lang.management.ThreadMXBean;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

/**
 * Determines the JVM process CPU usage as a percentage, relative to all
 * available CPU cores. Platform-independent: only standard JVM APIs and,
 * where available, the Linux cgroup filesystem are used.
 *
 * <p>Data source priority for each {@link #getCPU()} call:
 * <ol>
 *   <li>{@code OperatingSystemMXBean.getProcessCpuLoad()} - preferred, but may
 *       return -1 before the first sample or on unsupported platforms.</li>
 *   <li>Cgroup CPU accounting ({@code cpu.stat} on cgroup v2, {@code cpuacct.usage}
 *       on cgroup v1) - used when (1) does not provide a valid value. This
 *       targets containerized deployments (Docker, Pterodactyl Wings, and its
 *       older standalone daemon) where the native bean frequently reports a
 *       stuck 0 or -1 even though the container itself is under real load.</li>
 *   <li>Manual delta calculation using process CPU time and wall-clock time -
 *       fallback if (1) and (2) do not provide a valid value.</li>
 *   <li>Summed CPU time of all threads via {@link ThreadMXBean} - final fallback
 *       for JVMs that do not expose process CPU time and have no accessible
 *       cgroup data.</li>
 * </ol>
 * </p>
 */
public final class CpuMonitor {

    private final OperatingSystemMXBeanExtended osBean;
    private final ThreadMXBean threadBean = ManagementFactory.getThreadMXBean();
    private final CgroupCpuMonitor cgroupMonitor;

    private long previousCpuTime = -1L;
    private long previousWallTime = -1L;
    private double lastCpuPercent = 0.0;

    public CpuMonitor() {
        this.osBean = resolveOperatingSystemBean();
        this.cgroupMonitor = CgroupCpuMonitor.tryCreate();
    }

    /**
     * Returns the current JVM process CPU usage as a percentage (0.0 - 100.0),
     * rounded to one decimal place.
     *
     * <p>The returned value is based on the last successful sample if the
     * current measurement does not provide a valid value (for example, shortly
     * after startup before enough time has passed to calculate a delta).</p>
     */
    public synchronized double getCPU() {
        double processLoad = -1.0;

        if (osBean != null) {
            try {
                processLoad = osBean.getProcessCpuLoad();
            } catch (RuntimeException ignored) {
                // Fall back to cgroup / CPU-time sampling below.
            }
        }

        boolean hasProcessLoad = Double.isFinite(processLoad) && processLoad >= 0.0;

        // Always sample every available fallback source so their internal
        // deltas stay warm, even on calls where we don't end up needing them.
        double cgroupCpu = (cgroupMonitor != null) ? cgroupMonitor.sample() : -1.0;
        double sampledCpu = sampleCpuPercent(!hasProcessLoad && cgroupCpu < 0.0);

        if (hasProcessLoad && processLoad > 0.0) {
            lastCpuPercent = processLoad * 100.0;
        } else if (cgroupCpu >= 0.0) {
            // Native bean gave nothing usable, but the container's cgroup
            // accounting did (Docker / Pterodactyl Wings or legacy daemon).
            lastCpuPercent = cgroupCpu;
        } else if (sampledCpu >= 0.0) {
            // Some JVMs expose a valid but permanently zero process load.
            lastCpuPercent = sampledCpu;
        } else if (hasProcessLoad) {
            lastCpuPercent = processLoad * 100.0;
        }

        return roundCpuPercent(lastCpuPercent);
    }

    private static OperatingSystemMXBeanExtended resolveOperatingSystemBean() {
        OperatingSystemMXBean bean = ManagementFactory.getOperatingSystemMXBean();

        return bean instanceof com.sun.management.OperatingSystemMXBean
                ? new OperatingSystemMXBeanExtended(
                (com.sun.management.OperatingSystemMXBean) bean)
                : null;
    }

    private double sampleCpuPercent(boolean allowThreadFallback) {
        long cpuTime = -1L;

        if (osBean != null) {
            try {
                cpuTime = osBean.getProcessCpuTime();
            } catch (RuntimeException ignored) {
                // Try the standard ThreadMXBean fallback below.
            }
        }

        if (cpuTime < 0L && allowThreadFallback) {
            cpuTime = getThreadCpuTime();
        }

        if (cpuTime < 0L) {
            previousCpuTime = -1L;
            previousWallTime = -1L;
            return -1.0;
        }

        long wallTime = System.nanoTime();
        double cpuPercent = -1.0;

        if (previousCpuTime >= 0L && previousWallTime >= 0L) {
            long cpuDelta = cpuTime - previousCpuTime;
            long wallDelta = wallTime - previousWallTime;

            if (cpuDelta >= 0L && wallDelta > 0L) {
                int processors = getAvailableProcessors();

                cpuPercent = (cpuDelta * 100.0) / wallDelta / processors;

                if (!Double.isFinite(cpuPercent)) {
                    cpuPercent = -1.0;
                }
            }
        }

        previousCpuTime = cpuTime;
        previousWallTime = wallTime;

        return cpuPercent;
    }

    private long getThreadCpuTime() {
        try {
            if (!threadBean.isThreadCpuTimeSupported()) {
                return -1L;
            }

            if (!threadBean.isThreadCpuTimeEnabled()) {
                threadBean.setThreadCpuTimeEnabled(true);
            }

            long totalCpuTime = 0L;
            boolean hasCpuTime = false;

            for (long threadId : threadBean.getAllThreadIds()) {
                long threadCpuTime = threadBean.getThreadCpuTime(threadId);

                if (threadCpuTime >= 0L) {
                    totalCpuTime += threadCpuTime;
                    hasCpuTime = true;
                }
            }

            return hasCpuTime ? totalCpuTime : -1L;
        } catch (RuntimeException ignored) {
            return -1L;
        }
    }

    private int getAvailableProcessors() {
        try {
            if (osBean != null) {
                return Math.max(1, osBean.getAvailableProcessors());
            }
        } catch (RuntimeException ignored) {
            // Use the Runtime fallback below.
        }

        return Math.max(1, Runtime.getRuntime().availableProcessors());
    }

    private static double roundCpuPercent(double cpuPercent) {
        cpuPercent = Math.max(0.0, Math.min(100.0, cpuPercent));
        return Math.round(cpuPercent * 10.0) / 10.0;
    }

    /**
     * Thin wrapper around {@link com.sun.management.OperatingSystemMXBean},
     * so the rest of the class does not directly depend on the com.sun type.
     * If this internal API changes in a future JDK version, only this wrapper
     * needs to be adjusted.
     */
    private static final class OperatingSystemMXBeanExtended {

        private final com.sun.management.OperatingSystemMXBean delegate;

        private OperatingSystemMXBeanExtended(
                com.sun.management.OperatingSystemMXBean delegate) {
            this.delegate = delegate;
        }

        double getProcessCpuLoad() {
            return delegate.getProcessCpuLoad();
        }

        long getProcessCpuTime() {
            return delegate.getProcessCpuTime();
        }

        int getAvailableProcessors() {
            return delegate.getAvailableProcessors();
        }
    }

    /**
     * Reads CPU usage directly from the Linux cgroup filesystem, bypassing
     * the JVM's native {@code OperatingSystemMXBean} entirely. This is the
     * data source that keeps working inside Docker / Pterodactyl Wings and
     * its older standalone daemon, both of which jail the process via
     * cgroups and commonly break {@code getProcessCpuLoad()}.
     *
     * <p>Supports both cgroup v2 (unified hierarchy, {@code cpu.stat}) and
     * cgroup v1 (separate {@code cpu} / {@code cpuacct} hierarchies, which
     * may be mounted combined as {@code cpu,cpuacct} depending on distro).
     * Resolves the process's own cgroup path via {@code /proc/self/cgroup}
     * rather than assuming the root, so nested cgroups (as used by some
     * Pterodactyl configurations) are handled correctly. Returns {@code null}
     * from {@link #tryCreate()} on any platform or environment where none of
     * this is available (Windows, macOS, restricted/hardened sandboxes, or a
     * bare Linux host without readable cgroupfs) - callers must fall back to
     * their existing logic in that case.</p>
     */
    private static final class CgroupCpuMonitor {

        private enum Version {V1, V2}

        private final Version version;
        private final Path usageFile;   // v1: cpuacct.usage ; v2: cpu.stat
        private final Path quotaFile;   // v1: cpu.cfs_quota_us ; v2 unused
        private final Path periodFile;  // v1: cpu.cfs_period_us ; v2 unused
        private final Path maxFile;     // v2: cpu.max ; v1 unused

        private long previousUsageNanos = -1L;
        private long previousWallTime = -1L;

        private CgroupCpuMonitor(Version version, Path usageFile, Path quotaFile,
                                 Path periodFile, Path maxFile) {
            this.version = version;
            this.usageFile = usageFile;
            this.quotaFile = quotaFile;
            this.periodFile = periodFile;
            this.maxFile = maxFile;
        }

        /**
         * Attempts to detect a usable cgroup CPU data source for the current
         * process. Detection runs once (here, at {@link CpuMonitor}
         * construction) rather than on every sample, since it involves
         * several filesystem checks.
         */
        static CgroupCpuMonitor tryCreate() {
            try {
                Path cgroupRoot = Paths.get("/sys/fs/cgroup");
                if (!Files.isDirectory(cgroupRoot)) {
                    return null;
                }

                Map<String, String> controllerToPath = readSelfCgroupPaths();

                Path v2Stat = resolveCgroupV2File(cgroupRoot, controllerToPath, "cpu.stat");
                if (v2Stat == null) {
                    // Unified hierarchy mounted at the root with no per-process
                    // nesting info available - still worth trying directly.
                    Path rootStat = cgroupRoot.resolve("cpu.stat");
                    v2Stat = Files.isReadable(rootStat) ? rootStat : null;
                }
                if (v2Stat != null) {
                    Path v2Max = resolveCgroupV2File(cgroupRoot, controllerToPath, "cpu.max");
                    return new CgroupCpuMonitor(Version.V2, v2Stat, null, null, v2Max);
                }

                Path usage = resolveCgroupV1File(cgroupRoot, controllerToPath,
                        "cpuacct", "cpuacct.usage", "cpuacct", "cpu,cpuacct");
                if (usage != null) {
                    Path quota = resolveCgroupV1File(cgroupRoot, controllerToPath,
                            "cpu", "cpu.cfs_quota_us", "cpu", "cpu,cpuacct");
                    Path period = resolveCgroupV1File(cgroupRoot, controllerToPath,
                            "cpu", "cpu.cfs_period_us", "cpu", "cpu,cpuacct");
                    return new CgroupCpuMonitor(Version.V1, usage, quota, period, null);
                }
            } catch (IOException | RuntimeException ignored) {
                // No accessible cgroup data - not a container, unsupported OS,
                // or a hardened runtime (e.g. gVisor) that blocks cgroupfs reads.
            }

            return null;
        }

        /**
         * Takes one sample and returns the CPU usage percentage since the
         * previous sample, or -1.0 if no delta could be computed yet (e.g.
         * the first call) or the cgroup files became unreadable.
         */
        double sample() {
            try {
                long usageNanos = readUsageNanos();
                if (usageNanos < 0L) {
                    return -1.0;
                }

                long wallTime = System.nanoTime();
                double cpuPercent = -1.0;

                if (previousUsageNanos >= 0L && previousWallTime >= 0L) {
                    long usageDelta = usageNanos - previousUsageNanos;
                    long wallDelta = wallTime - previousWallTime;

                    if (usageDelta >= 0L && wallDelta > 0L) {
                        double effectiveCores = readEffectiveCores();
                        cpuPercent = (usageDelta * 100.0) / wallDelta / effectiveCores;

                        if (!Double.isFinite(cpuPercent)) {
                            cpuPercent = -1.0;
                        }
                    }
                }

                previousUsageNanos = usageNanos;
                previousWallTime = wallTime;

                return cpuPercent;
            } catch (IOException | RuntimeException ignored) {
                previousUsageNanos = -1L;
                previousWallTime = -1L;
                return -1.0;
            }
        }

        private long readUsageNanos() throws IOException {
            if (version == Version.V1) {
                String raw = readFirstLine(usageFile);
                return (raw == null || raw.isEmpty()) ? -1L : Long.parseLong(raw.trim());
            }

            // v2: cpu.stat contains several "key value" lines; we need usage_usec.
            for (String line : Files.readAllLines(usageFile)) {
                if (line.startsWith("usage_usec")) {
                    String[] parts = line.trim().split("\\s+");
                    if (parts.length == 2) {
                        return Long.parseLong(parts[1]) * 1000L; // microseconds -> nanoseconds
                    }
                }
            }

            return -1L;
        }

        private double readEffectiveCores() {
            try {
                if (version == Version.V1) {
                    if (quotaFile == null || periodFile == null) {
                        return fallbackProcessorCount();
                    }

                    String rawQuota = readFirstLine(quotaFile);
                    String rawPeriod = readFirstLine(periodFile);
                    if (rawQuota == null || rawPeriod == null) {
                        return fallbackProcessorCount();
                    }

                    long quota = Long.parseLong(rawQuota.trim());
                    long period = Long.parseLong(rawPeriod.trim());

                    // A quota of -1 means "unlimited" under cgroup v1.
                    if (quota <= 0L || period <= 0L) {
                        return fallbackProcessorCount();
                    }

                    return (double) quota / (double) period;
                }

                if (maxFile != null) {
                    String raw = readFirstLine(maxFile);
                    if (raw != null) {
                        String[] parts = raw.trim().split("\\s+");
                        if (parts.length == 2 && !"max".equals(parts[0])) {
                            long quota = Long.parseLong(parts[0]);
                            long period = Long.parseLong(parts[1]);
                            if (quota > 0L && period > 0L) {
                                return (double) quota / (double) period;
                            }
                        }
                    }
                }
            } catch (IOException | RuntimeException ignored) {
                // Fall through to the processor-count fallback below.
            }

            return fallbackProcessorCount();
        }

        private static double fallbackProcessorCount() {
            return Math.max(1, Runtime.getRuntime().availableProcessors());
        }

        private static String readFirstLine(Path path) throws IOException {
            try (BufferedReader reader = Files.newBufferedReader(path)) {
                return reader.readLine();
            }
        }

        /**
         * Parses {@code /proc/self/cgroup} into a controller-name -> relative
         * cgroup path map. The unified (v2) hierarchy is stored under the
         * empty-string key, since its controller field is always empty.
         */
        private static Map<String, String> readSelfCgroupPaths() throws IOException {
            Map<String, String> controllerToPath = new HashMap<>();
            Path selfCgroup = Paths.get("/proc/self/cgroup");

            if (!Files.isReadable(selfCgroup)) {
                return controllerToPath;
            }

            for (String line : Files.readAllLines(selfCgroup)) {
                String[] parts = line.split(":", 3);
                if (parts.length != 3) {
                    continue;
                }

                String controllers = parts[1];
                String path = parts[2];

                if (controllers.isEmpty()) {
                    controllerToPath.put("", path); // cgroup v2 unified hierarchy
                } else {
                    for (String controller : controllers.split(",")) {
                        controllerToPath.put(controller, path);
                    }
                }
            }

            return controllerToPath;
        }

        private static Path resolveCgroupV2File(Path cgroupRoot,
                                                Map<String, String> controllerToPath,
                                                String fileName) {
            String relative = controllerToPath.get("");
            if (relative == null) {
                return null;
            }

            Path candidate = resolveRelative(cgroupRoot, relative, fileName);
            return Files.isReadable(candidate) ? candidate : null;
        }

        private static Path resolveCgroupV1File(Path cgroupRoot,
                                                Map<String, String> controllerToPath,
                                                String controllerKey,
                                                String fileName,
                                                String... mountDirCandidates) {
            String relative = controllerToPath.get(controllerKey);
            if (relative == null) {
                return null;
            }

            for (String mountDir : mountDirCandidates) {
                Path base = cgroupRoot.resolve(mountDir);
                if (!Files.isDirectory(base)) {
                    continue;
                }

                Path candidate = resolveRelative(base, relative, fileName);
                if (Files.isReadable(candidate)) {
                    return candidate;
                }
            }

            return null;
        }

        private static Path resolveRelative(Path base, String relative, String fileName) {
            String trimmed = relative.startsWith("/") ? relative.substring(1) : relative;
            return trimmed.isEmpty() ? base.resolve(fileName) : base.resolve(trimmed).resolve(fileName);
        }
    }
}