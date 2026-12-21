package com.ninuna.losttales.client.chat;

import java.util.Locale;

public enum ChatLineChoice {
    EVERYTHING("everything"),
    ONLY_MENTIONS("mentions"),
    NOTHING("nothing");

    private final String id;

    ChatLineChoice(String id) {
        this.id = id;
    }

    public String id() {
        return this.id;
    }

    public static ChatLineChoice fromId(String id) {
        String word = id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
        for (ChatLineChoice choice : values()) {
            if (choice.id.equals(word)) {
                return choice;
            }
        }
        return null;
    }

    public boolean lets(boolean addressed) {
        return this == EVERYTHING || (this == ONLY_MENTIONS && addressed);
    }

    public String labelKey() {
        return "gui.losttales.chat.choice." + this.id;
    }
}
