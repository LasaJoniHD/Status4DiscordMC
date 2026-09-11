package joni.status4discordmc;

import dev.dejvokep.boostedyaml.YamlDocument;
import joni.status4discordmc.config.ConfigManager;
import joni.status4discordmc.platform.ModLogger;
import joni.status4discordmc.platform.Platform;
import org.bukkit.Bukkit;

import java.io.InputStream;
import java.nio.file.Path;
import java.util.logging.Logger;

/**
 * Bukkit/Paper/Folia implementation of the common {@link Platform} interface.
 */
public class BukkitPlatform implements Platform {

    private final ModLogger logger;
    private final Status4Discord plugin;

    public BukkitPlatform(Status4Discord plugin) {
        this.plugin = plugin;
        Logger jul = plugin.getLogger();
        this.logger = new ModLogger() {
            @Override
            public void info(String msg) {
                jul.info(msg);
            }

            @Override
            public void warn(String msg) {
                jul.warning(msg);
            }

            @Override
            public void error(String msg) {
                jul.severe(msg);
            }
        };
    }

    @Override
    public ModLogger logger() {
        return logger;
    }

    @Override
    public YamlDocument getConfig() {
        ConfigManager cm = plugin.getConfigManager();
        return cm != null ? cm.getConfig() : null;
    }

    @Override
    public Path getConfigDir() {
        return plugin.getDataFolder().toPath();
    }

    @Override
    public double getTPS(int window) {
        if (!Status4Discord.isPaper())
            return 0.0;
        try {
            return Math.round(Bukkit.getServer().getTPS()[window] * 10.0) / 10.0;
        } catch (UnsupportedOperationException e) {
            // Folia: getTPS() only works on region tick threads - not available globally.
            return 0.0;
        }
    }

    @Override
    public int getOnlinePlayers() {
        return Bukkit.getServer().getOnlinePlayers().size();
    }

    @Override
    public int getMaxPlayers() {
        return Bukkit.getServer().getMaxPlayers();
    }

    @Override
    public String[] getPlayerNames() {
        return Bukkit.getOnlinePlayers().stream()
                .map(p -> p.getName())
                .toArray(String[]::new);
    }

    @Override
    public String getServerIp() {
        return Bukkit.getIp();
    }

    @Override
    public long getStartUpTime() {
        return plugin.getStartUp();
    }

    @Override
    public String preProcessPlaceholders(String msg) {
        if (Status4Discord.getInstance().getPapi() && msg != null)
            return me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(null, msg);
        return msg;
    }

    @Override
    public InputStream getDefaultConfig() {
        return plugin.getResource("config.yml");
    }

}
