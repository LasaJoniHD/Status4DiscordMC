package joni.status4discordmc.platform;

import dev.dejvokep.boostedyaml.YamlDocument;

import java.io.InputStream;
import java.nio.file.Path;

/**
 * Abstraction over the server platform (Bukkit/Paper, Fabric, NeoForge).
 * Initialized once by the platform entrypoint before any common code runs;
 * all common code accesses it via {@link #get()}.
 */
public interface Platform {

    ModLogger logger();

    /**
     * The loaded config document (common ConfigManager).
     */
    YamlDocument getConfig();

    /**
     * Stream of the bundled default config.yml resource, or null if unavailable.
     */
    default InputStream getDefaultConfig() {
        return null;
    }

    /**
     * Directory where config.yml is stored (plugin data folder / config dir).
     */
    Path getConfigDir();

    /**
     * TPS over the given window: 0 = 1min, 1 = 5min, 2 = 15min. Returns 0 if unsupported.
     */
    double getTPS(int window);

    int getOnlinePlayers();

    int getMaxPlayers();

    /**
     * Names of all online players.
     */
    String[] getPlayerNames();

    /**
     * The server bind IP as configured by the platform, empty string if not set.
     */
    String getServerIp();

    long getStartUpTime();

    /**
     * Hook for platform-specific placeholder preprocessing
     * (e.g. PlaceholderAPI on Bukkit). Runs before the common replacements.
     */
    default String preProcessPlaceholders(String msg) {
        return msg;
    }

    static Platform get() {
        return Provider.get();
    }

    static void init(Platform platform) {
        Provider.init(platform);
    }

    /**
     * Holds the initialized platform instance.
     */
    final class Provider {

        private static Platform instance;

        private Provider() {
        }

        static Platform get() {
            if (instance == null)
                throw new IllegalStateException("Platform not initialized yet!");
            return instance;
        }

        static void init(Platform platform) {
            instance = platform;
        }

    }

}
