package joni.status4discordmc.platform;

/**
 * Minimal logging abstraction so common code does not depend on
 * java.util.logging (Bukkit) or SLF4J (Fabric/NeoForge).
 */
public interface ModLogger {

    void info(String msg);

    void warn(String msg);

    void error(String msg);

}
