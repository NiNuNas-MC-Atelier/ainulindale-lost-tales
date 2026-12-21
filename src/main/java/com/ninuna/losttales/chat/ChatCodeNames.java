package com.ninuna.losttales.chat;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ChatCodeNames {
    public static final int MAX_LENGTH = 24;

    private static volatile Map<String, String> factionIds =
            Collections.emptyMap();

    private ChatCodeNames() {}

    public static final class Named {
        public final ChatChannel channel;
        public final String scope;

        Named(ChatChannel channel, String scope) {
            this.channel = channel;
            this.scope = scope;
        }
    }

    public static void installFactions(Collection<String> ids) {
        Map<String, String> installed = new LinkedHashMap<String, String>();
        if (ids != null) {
            for (String id : ids) {
                String code = codeOfId(id);
                if (code.length() > 0 && ChatChannel.fromId(code) == null) {
                    installed.put(code, id.trim().toLowerCase(Locale.ROOT));
                }
            }
        }
        factionIds = Collections.unmodifiableMap(installed);
    }

    public static String of(ChatChannel channel, String scope) {
        if (channel == null) {
            return null;
        }
        if (channel != ChatChannel.FACTION) {
            return channel.getId();
        }
        String code = codeOfId(scope);
        return code.length() > 0 && factionIds.containsKey(code) ? code : null;
    }

    public static Named parse(String name) {
        if (name == null) {
            return null;
        }
        String key = name.trim().toLowerCase(Locale.ROOT);
        if (key.length() == 0 || key.length() > MAX_LENGTH) {
            return null;
        }
        ChatChannel channel = ChatChannel.fromId(key);
        if (channel != null) {
            return channel == ChatChannel.FACTION ? null
                    : new Named(channel, "");
        }
        String factionId = factionIds.get(key);
        return factionId == null ? null
                : new Named(ChatChannel.FACTION, factionId);
    }

    public static boolean isFaction(String name) {
        return name != null && factionIds.containsKey(
                name.trim().toLowerCase(Locale.ROOT));
    }

    public static List<String> factionCodes() {
        return Collections.unmodifiableList(
                new ArrayList<String>(factionIds.keySet()));
    }

    private static String codeOfId(String id) {
        String value = id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
        String code = value.substring(value.indexOf(':') + 1);
        if (code.length() == 0 || code.length() > MAX_LENGTH) {
            return "";
        }
        for (int index = 0; index < code.length(); index++) {
            char character = code.charAt(index);
            if (!(character >= 'a' && character <= 'z')
                    && !(character >= '0' && character <= '9')
                    && character != '_') {
                return "";
            }
        }
        return code;
    }
}
