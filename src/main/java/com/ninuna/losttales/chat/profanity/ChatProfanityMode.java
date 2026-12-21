package com.ninuna.losttales.chat.profanity;

import java.util.Locale;

public enum ChatProfanityMode {
    OFF,
    SILLY,
    STARS;

    public static String[] names() {
        ChatProfanityMode[] modes = values();
        String[] names = new String[modes.length];
        for (int index = 0; index < modes.length; index++) {
            names[index] = modes[index].name();
        }
        return names;
    }

    public static ChatProfanityMode of(String name, ChatProfanityMode fallback) {
        if (name == null) {
            return fallback;
        }
        String wanted = name.trim().toUpperCase(Locale.ROOT);
        for (ChatProfanityMode mode : values()) {
            if (mode.name().equals(wanted)) {
                return mode;
            }
        }
        return fallback;
    }
}
