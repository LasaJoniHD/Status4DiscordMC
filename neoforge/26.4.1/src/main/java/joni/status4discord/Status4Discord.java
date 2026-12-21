package joni.status4discord;

import joni.status4discordmc.config.ConfigManager;
import joni.status4discordmc.discord.Discord;
import joni.status4discordmc.libs.UpdateChecker;
import joni.status4discordmc.platform.Platform;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.util.List;

@Mod(Status4Discord.MOD_ID)
public class Status4Discord {

    public static final String MOD_ID = "status4discord";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static ConfigManager configManager;
    private static Discord discord;
    private static long startUp;
    private static MinecraftServer serverInstance;
    private static String version = "unknown";

    public Status4Discord(ModContainer modContainer) {
        version = modContainer.getModInfo().getVersion().toString();

        // Register command definitions (game bus)
        Commands.register();

        // Server lifecycle + tick events (game bus)
        NeoForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        serverInstance = event.getServer();

        // Initialize the common platform abstraction first
        Platform.init(new NeoForgePlatform(serverInstance));

        // Config
        try {
            File configFile = FMLPaths.CONFIGDIR.get()
                    .resolve(MOD_ID)
                    .resolve("config.yml")
                    .toFile();
            configManager = new ConfigManager(configFile,
                    Status4Discord.class.getResourceAsStream("/config.yml"));
        } catch (IOException e) {
            getLogger().error("Failed to load/create config file! Please check if access to the file is granted!");
            getLogger().error("Disabling!");
            return;
        }

        startUp = System.currentTimeMillis();

        startDiscord();

        new UpdateChecker(MOD_ID, "status4discord", getVersion(), List.of("neoforge"), List.of("26.4.1"));

        getLogger().info("Status4Discord initialized successfully!");
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        NeoForgeTPS.recordTick();
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        if (discord != null)
            discord.stop();
    }

    public static org.slf4j.Logger getLogger() {
        return LOGGER;
    }

    public static void startDiscord() {
        discord = new Discord();
        discord.start();
    }

    public static ConfigManager getConfigManager() {
        return configManager;
    }

    public static Discord getDiscord() {
        return discord;
    }

    public static long getStartUp() {
        return startUp;
    }

    public static MinecraftServer getServerInstance() {
        return serverInstance;
    }

    public static String getVersion() {
        return version;
    }

}
