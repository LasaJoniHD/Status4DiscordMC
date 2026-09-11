package joni.status4discordmc.config;

import dev.dejvokep.boostedyaml.YamlDocument;
import dev.dejvokep.boostedyaml.dvs.versioning.BasicVersioning;
import dev.dejvokep.boostedyaml.settings.dumper.DumperSettings;
import dev.dejvokep.boostedyaml.settings.general.GeneralSettings;
import dev.dejvokep.boostedyaml.settings.loader.LoaderSettings;
import dev.dejvokep.boostedyaml.settings.updater.UpdaterSettings;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;

/**
 * Platform-independent config handling: loads config.yml from the platform's
 * config directory, using the bundled default resource as fallback.
 */
public class ConfigManager {

    private final YamlDocument config;

    public ConfigManager(File configFile, InputStream defaultResource) throws IOException {
        config = YamlDocument.create(
                configFile,
                defaultResource,
                GeneralSettings.builder()
                        .setUseDefaults(false)
                        .build(),
                LoaderSettings.builder()
                        .setAutoUpdate(true)
                        .build(),
                DumperSettings.DEFAULT,
                UpdaterSettings.builder()
                        .setKeepAll(true)
                        .setVersioning(new BasicVersioning("config-version"))
                        .build()
        );
    }

    public YamlDocument getConfig() {
        return config;
    }

    public void reloadConfig() throws IOException {
        config.reload();
    }

}
