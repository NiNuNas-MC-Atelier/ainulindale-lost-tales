package com.ninuna.losttales.compat.discord;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class DiscordLinkEntries {

    private DiscordLinkEntries() {}

    public static String format(String key, DiscordBridgeDirection direction,
                                String discordChannelId, String webhookUrl,
                                String language) {
        String chosen = language == null ? "" : language.trim();
        return key.toLowerCase(Locale.ROOT) + "=" + direction.name()
                + ";channel=" + (discordChannelId == null ? "" : discordChannelId.trim())
                + ";webhook=" + (webhookUrl == null ? "" : webhookUrl.trim())
                + (chosen.length() == 0 ? "" : ";language=" + chosen);
    }

    public static List<String> link(String[] entries, String key,
                                    DiscordBridgeDirection direction,
                                    String discordChannelId, String webhookUrl,
                                    String language) {
        List<String> result = removeChannel(entries, discordChannelId);
        result.add(format(key, direction, discordChannelId, webhookUrl, language));
        return result;
    }

    public static List<String> withLanguage(String[] entries, String discordChannelId,
                                            String language) {
        String chosen = language == null ? "" : language.trim();
        List<String> result = new ArrayList<String>();
        for (String entry : entries == null ? new String[0] : entries) {
            if (entry == null || !discordChannelId.equals(optionOf(entry, "channel"))) {
                result.add(entry);
                continue;
            }
            int equals = entry.indexOf('=');
            StringBuilder rewritten = new StringBuilder(entry.substring(0, equals + 1));
            boolean first = true;
            for (String part : entry.substring(equals + 1).split(";", -1)) {
                if (part.trim().toLowerCase(Locale.ROOT).startsWith("language=")) {
                    continue;
                }
                if (!first) {
                    rewritten.append(';');
                }
                rewritten.append(part);
                first = false;
            }
            if (chosen.length() > 0) {
                rewritten.append(";language=").append(chosen);
            }
            result.add(rewritten.toString());
        }
        return result;
    }

    public static List<String> removeKey(String[] entries, String key) {
        List<String> result = new ArrayList<String>();
        for (String entry : entries == null ? new String[0] : entries) {
            if (!key.equalsIgnoreCase(keyOf(entry))) {
                result.add(entry);
            }
        }
        return result;
    }

    public static List<String> removeChannel(String[] entries, String discordChannelId) {
        List<String> result = new ArrayList<String>();
        for (String entry : entries == null ? new String[0] : entries) {
            if (!discordChannelId.equals(optionOf(entry, "channel"))) {
                result.add(entry);
            }
        }
        return result;
    }

    public static List<String> webhooksRemoved(String[] before, List<String> after) {
        List<String> webhooks = new ArrayList<String>();
        for (String entry : before == null ? new String[0] : before) {
            String webhook = optionOf(entry, "webhook");
            if (webhook.length() > 0 && !after.contains(entry)
                    && !webhooks.contains(webhook)) {
                webhooks.add(webhook);
            }
        }
        return webhooks;
    }

    public static String keyOf(String entry) {
        if (entry == null) {
            return "";
        }
        int equals = entry.indexOf('=');
        return (equals < 0 ? entry : entry.substring(0, equals)).trim()
                .toLowerCase(Locale.ROOT);
    }

    public static String optionOf(String entry, String name) {
        if (entry == null) {
            return "";
        }
        int equals = entry.indexOf('=');
        String rest = equals < 0 ? "" : entry.substring(equals + 1);
        for (String part : rest.split(";")) {
            int split = part.indexOf('=');
            if (split > 0 && name.equalsIgnoreCase(part.substring(0, split).trim())) {
                return part.substring(split + 1).trim();
            }
        }
        return "";
    }
}
