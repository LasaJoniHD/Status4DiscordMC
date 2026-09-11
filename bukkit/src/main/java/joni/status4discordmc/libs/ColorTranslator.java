package joni.status4discordmc.libs;

import net.md_5.bungee.api.ChatColor;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public interface ColorTranslator {

    Pattern HEX_PATTERN = Pattern.compile("&#(\\w{5}[0-9a-f])");

    static String translateColor(String textToTranslate) {

        Matcher matcher = HEX_PATTERN.matcher(textToTranslate);
        StringBuffer buffer = new StringBuffer();

        while (matcher.find()) {
            matcher.appendReplacement(buffer, ChatColor.of("#" + matcher.group(1)).toString());
        }

        String msg = ChatColor.translateAlternateColorCodes('&', matcher.appendTail(buffer).toString());

        return ChatColor.translateAlternateColorCodes('&', msg);

    }

}
