package joni.status4discord;

import dev.dejvokep.boostedyaml.YamlDocument;
import joni.status4discordmc.config.ConfigManager;
import joni.status4discord.placeholders.FabricTPS;
import joni.status4discordmc.platform.ModLogger;
import joni.status4discordmc.platform.Platform;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;

import java.io.InputStream;
import java.nio.file.Path;

/**
 * Fabric implementation of the common {@link Platform} interface.
 */
public class FabricPlatform implements Platform {

    private final ModLogger logger;
    private final MinecraftServer server;

    public FabricPlatform(MinecraftServer server) {
        this.server = server;
        Logger slf4j = Status4discord.getLogger();
        this.logger = new ModLogger() {
            @Override
            public void info(String msg) {
                slf4j.info(msg);
            }

            @Override
            public void warn(String msg) {
                slf4j.warn(msg);
            }

            @Override
            public void error(String msg) {
                slf4j.error(msg);
            }
        };
    }

    @Override
    public ModLogger logger() {
        return logger;
    }

    @Override
    public YamlDocument getConfig() {
        ConfigManager cm = Status4discord.getConfigManager();
        return cm != null ? cm.getConfig() : null;
    }

    @Override
    public Path getConfigDir() {
        return FabricLoader.getInstance().getConfigDir().resolve(Status4discord.MOD_ID);
    }

    @Override
    public double getTPS(int window) {
        return FabricTPS.getTPS(window);
    }

    @Override
    public int getOnlinePlayers() {
        return server.getPlayerCount();
    }

    @Override
    public int getMaxPlayers() {
        return server.getMaxPlayers();
    }

    @Override
    public String[] getPlayerNames() {
        return server.getPlayerNames();
    }

    @Override
    public String getServerIp() {
        return server.getLocalIp() != null ? server.getLocalIp() : "";
    }

    @Override
    public long getStartUpTime() {
        return Status4discord.getStartUp();
    }

    @Override
    public InputStream getDefaultConfig() {
        return FabricPlatform.class.getResourceAsStream("/config.yml");
    }

}
