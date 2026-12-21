package joni.status4discord;

import dev.dejvokep.boostedyaml.YamlDocument;
import joni.status4discordmc.config.ConfigManager;
import joni.status4discordmc.platform.ModLogger;
import joni.status4discordmc.platform.Platform;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;

import java.io.InputStream;
import java.nio.file.Path;

/**
 * NeoForge implementation of the common {@link Platform} interface.
 */
public class NeoForgePlatform implements Platform {

    private final ModLogger logger;
    private final MinecraftServer server;

    public NeoForgePlatform(MinecraftServer server) {
        this.server = server;
        Logger slf4j = Status4Discord.getLogger();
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
        ConfigManager cm = Status4Discord.getConfigManager();
        return cm != null ? cm.getConfig() : null;
    }

    @Override
    public Path getConfigDir() {
        return net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get().resolve(Status4Discord.MOD_ID);
    }

    @Override
    public double getTPS(int window) {
        return NeoForgeTPS.getTPS(window);
    }

    @Override
    public int getOnlinePlayers() {
        return server.getPlayerCount();
    }

    @Override
    public int getMaxPlayers() {
        return server.getPlayerList().getMaxPlayers();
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
        return Status4Discord.getStartUp();
    }

    @Override
    public InputStream getDefaultConfig() {
        return NeoForgePlatform.class.getResourceAsStream("/config.yml");
    }

}
