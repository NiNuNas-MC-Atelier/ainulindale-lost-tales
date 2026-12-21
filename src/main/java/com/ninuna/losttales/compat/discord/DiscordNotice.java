package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.util.LostTalesWords;

public final class DiscordNotice {
    public enum Kind {
        PLAYER_JOINED, PLAYER_LEFT, PLAYER_DIED, ACHIEVEMENT
    }

    public static final int MAX_TEXT_LENGTH = 256;
    private static final String ELLIPSIS = "...";

    private final Kind kind;
    private final String mark;
    private final String key;
    private final String said;
    private final String iconUrl;
    private final int color;

    DiscordNotice(Kind kind, String mark, String key, String said, String iconUrl,
                  int color) {
        this.kind = kind;
        this.mark = mark == null ? "" : mark;
        this.key = key;
        this.said = said == null ? "" : said;
        this.iconUrl = iconUrl == null ? "" : iconUrl;
        this.color = color & 0xFFFFFF;
    }

    public Kind getKind() {
        return this.kind;
    }

    public boolean isEmpty() {
        return this.said.length() == 0;
    }

    public String getText(LostTalesWords words) {
        String line = this.key == null ? this.said : words.format(this.key, this.said);
        return bound(this.mark.length() == 0 ? line : this.mark + " " + line);
    }

    public String getIconUrl() {
        return this.iconUrl;
    }

    public int getColor() {
        return this.color;
    }

    private static String bound(String text) {
        String value = text == null ? "" : text.trim();
        if (value.length() <= MAX_TEXT_LENGTH) {
            return value;
        }
        return value.substring(0, MAX_TEXT_LENGTH - ELLIPSIS.length()).trim()
                + ELLIPSIS;
    }
}
