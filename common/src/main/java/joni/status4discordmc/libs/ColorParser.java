package joni.status4discordmc.libs;

import java.awt.*;
import java.lang.reflect.Field;

/**
 * Platform-independent color parsing for config values (used by embeds/logs).
 * Platform-specific chat formatting (BungeeCord ChatColor / Minecraft Component)
 * stays in the platform projects.
 */
public final class ColorParser {

    private ColorParser() {
    }

    public static Color parseColor(String value, Color fallback) {
        if (value == null) return fallback;

        try {
            // HEX support: #ff0000 or 0xff0000
            if (value.startsWith("#") || value.startsWith("0x")) {
                return Color.decode(value);
            }

            // Named colors: GREEN, RED, BLUE, CYAN, etc.
            Field field = Color.class.getField(value.toUpperCase());
            return (Color) field.get(null);

        } catch (Exception ignored) {
            return fallback;
        }
    }

}
