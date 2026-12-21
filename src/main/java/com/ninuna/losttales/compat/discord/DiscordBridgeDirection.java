package com.ninuna.losttales.compat.discord;

import java.util.Locale;

public enum DiscordBridgeDirection {
    DISABLED(false, false),
    GAME_TO_DISCORD(true, false),
    DISCORD_TO_GAME(false, true),
    BIDIRECTIONAL(true, true);

    private final boolean sends;
    private final boolean reads;

    DiscordBridgeDirection(boolean sends, boolean reads) {
        this.sends = sends;
        this.reads = reads;
    }

    public boolean sendsToDiscord() {
        return this.sends;
    }

    public boolean readsFromDiscord() {
        return this.reads;
    }

    public DiscordBridgeDirection withoutReads() {
        return of(this.sends, false);
    }

    public DiscordBridgeDirection withoutSends() {
        return of(false, this.reads);
    }

    public static DiscordBridgeDirection of(boolean sends, boolean reads) {
        if (sends && reads) {
            return BIDIRECTIONAL;
        }
        if (sends) {
            return GAME_TO_DISCORD;
        }
        return reads ? DISCORD_TO_GAME : DISABLED;
    }

    public static DiscordBridgeDirection parse(String name) {
        if (name == null) {
            return null;
        }
        String wanted = name.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        for (DiscordBridgeDirection direction : values()) {
            if (direction.name().equals(wanted)) {
                return direction;
            }
        }
        return null;
    }
}
