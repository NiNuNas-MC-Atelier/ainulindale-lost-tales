package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.config.LostTalesConfig;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;

// Discord fetches the image itself, so the template must be https or it isn't used.
public final class DiscordAvatarUrl {
    private DiscordAvatarUrl() {}

    public static String forPlayer(EntityPlayerMP player) {
        if (player == null) {
            return "";
        }
        String accountName = player.getGameProfile() == null
                ? player.getCommandSenderName()
                : player.getGameProfile().getName();
        return of(LostTalesConfig.discordAvatarUrlTemplate, accountName,
                player.getUniqueID());
    }

    public static String of(String template, String accountName, UUID accountId) {
        if (template == null || accountName == null) {
            return "";
        }
        String url = template.trim();
        if (!url.startsWith("https://")) {
            return "";
        }
        url = url.replace("{name}", encode(accountName.trim()));
        url = url.replace("{uuid}", accountId == null ? ""
                : accountId.toString().replace("-", ""));
        return url.contains("{") ? "" : url;
    }

    private static String encode(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException impossible) {
            return value;
        }
    }
}
