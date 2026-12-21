package joni.status4discord;

import joni.status4discord.placeholders.FabricTPS;
import joni.status4discordmc.config.ConfigManager;
import joni.status4discordmc.discord.Discord;
import joni.status4discordmc.libs.UpdateChecker;
import joni.status4discordmc.platform.Platform;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;

import java.io.File;
import java.io.IOException;
import java.util.List;

public class Status4Discord implements ModInitializer {
    public static final String MOD_ID = "status4discord";
    private static ConfigManager configManager;
    private static Discord discord;
    private static long startUp;
    private static MinecraftServer serverInstance;


    @Override
    public void onInitialize() {

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {

            serverInstance = server;

            // Initialize the common platform abstraction first
            Platform.init(new FabricPlatform(server));

            // Config
            try {
                File configFile = FabricLoader.getInstance().getConfigDir().resolve(MOD_ID).resolve("config.yml").toFile();
                configManager = new ConfigManager(configFile,
                        Status4Discord.class.getResourceAsStream("/config.yml"));
            } catch (IOException e) {
                getLogger().error("Failed to load/create config file! Please check if access to the file is granted!");
                getLogger().error("Disabling!");
                return;
            }

            startUp = System.currentTimeMillis();

            startDiscord();

            new UpdateChecker(MOD_ID, "status4discord", getVersion(), List.of("fabric"), List.of("26.4", "26.4.1"));

            getLogger().info("Status4Discord initialized successfully!");

        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            FabricTPS.recordTick();
        });

        Commands.register();

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            if (discord != null)
                discord.stop();
        });

    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    public static org.slf4j.Logger getLogger() {
        return org.slf4j.LoggerFactory.getLogger(MOD_ID);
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
        return FabricLoader.getInstance()
                .getModContainer(MOD_ID)
                .map(container -> container.getMetadata().getVersion().getFriendlyString())
                .orElse("unknown");
    }
}
