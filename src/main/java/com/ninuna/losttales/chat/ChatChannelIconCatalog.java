package com.ninuna.losttales.chat;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class ChatChannelIconCatalog {
    public static final int MAX_ICONS = 64;

    private static Map<String, ChatChannelIconSpec> current =
            Collections.emptyMap();

    private ChatChannelIconCatalog() {}

    public static synchronized Map<String, ChatChannelIconSpec> current() {
        return current;
    }

    public static synchronized void install(
            Map<String, ChatChannelIconSpec> icons) {
        Map<String, ChatChannelIconSpec> kept =
                new LinkedHashMap<String, ChatChannelIconSpec>();
        if (icons != null) {
            for (Map.Entry<String, ChatChannelIconSpec> entry
                    : icons.entrySet()) {
                String id = entry.getKey() == null ? ""
                        : entry.getKey().trim().toLowerCase(Locale.ROOT);
                if (id.length() == 0 || entry.getValue() == null
                        || kept.containsKey(id) || kept.size() >= MAX_ICONS) {
                    continue;
                }
                kept.put(id, entry.getValue());
            }
        }
        current = Collections.unmodifiableMap(kept);
    }

    public static synchronized void resetToDefaults() {
        current = Collections.emptyMap();
    }
}
