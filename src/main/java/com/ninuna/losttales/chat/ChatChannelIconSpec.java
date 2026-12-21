package com.ninuna.losttales.chat;

import java.util.Locale;

public final class ChatChannelIconSpec {
    public enum Kind { EMOJI, ITEM, CHANNEL }

    public static final int MAX_TEXT_LENGTH = 96;
    public static final int MAX_META = Short.MAX_VALUE;

    private static final String ITEM_PREFIX = "item:";
    private static final String EMOJI_PREFIX = "emoji:";
    private static final String CHANNEL_PREFIX = "channel:";
    private static final int MAX_CODE_NAME_LENGTH = 24;

    private final Kind kind;
    private final String name;
    private final int meta;

    private ChatChannelIconSpec(Kind kind, String name, int meta) {
        this.kind = kind;
        this.name = name;
        this.meta = meta;
    }

    public static ChatChannelIconSpec parse(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        if (trimmed.length() == 0 || trimmed.length() > MAX_TEXT_LENGTH) {
            return null;
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith(ITEM_PREFIX)) {
            String id = trimmed.substring(ITEM_PREFIX.length()).trim();
            int meta = 0;
            int at = id.lastIndexOf('@');
            if (at >= 0) {
                String damage = id.substring(at + 1).trim();
                id = id.substring(0, at).trim();
                try {
                    meta = Integer.parseInt(damage);
                } catch (NumberFormatException notANumber) {
                    return null;
                }
                if (meta < 0 || meta > MAX_META) {
                    return null;
                }
            }
            return isItemId(id) ? new ChatChannelIconSpec(Kind.ITEM, id, meta)
                    : null;
        }
        if (lower.startsWith(CHANNEL_PREFIX)) {
            String codeName = lower.substring(CHANNEL_PREFIX.length()).trim();
            return isCodeName(codeName)
                    ? new ChatChannelIconSpec(Kind.CHANNEL, codeName, 0) : null;
        }
        String name = lower.startsWith(EMOJI_PREFIX)
                ? lower.substring(EMOJI_PREFIX.length()).trim() : lower;
        return isEmojiName(name) ? new ChatChannelIconSpec(Kind.EMOJI, name, 0)
                : null;
    }

    public String toText() {
        if (this.kind == Kind.ITEM) {
            return ITEM_PREFIX + this.name
                    + (this.meta == 0 ? "" : "@" + this.meta);
        }
        return (this.kind == Kind.CHANNEL ? CHANNEL_PREFIX : EMOJI_PREFIX)
                + this.name;
    }

    public Kind getKind() { return this.kind; }
    public String getName() { return this.name; }
    public int getMeta() { return this.meta; }

    private static boolean isItemId(String id) {
        if (id.length() == 0 || id.startsWith(":") || id.endsWith(":")) {
            return false;
        }
        for (int index = 0; index < id.length(); index++) {
            char character = id.charAt(index);
            if ((character < 'a' || character > 'z')
                    && (character < 'A' || character > 'Z')
                    && (character < '0' || character > '9')
                    && character != '_' && character != '.'
                    && character != '-' && character != ':') {
                return false;
            }
        }
        return true;
    }

    private static boolean isCodeName(String name) {
        if (name.length() == 0 || name.length() > MAX_CODE_NAME_LENGTH) {
            return false;
        }
        for (int index = 0; index < name.length(); index++) {
            char character = name.charAt(index);
            if ((character < 'a' || character > 'z')
                    && (character < '0' || character > '9')
                    && character != '_') {
                return false;
            }
        }
        return true;
    }

    private static boolean isEmojiName(String name) {
        if (name.length() == 0) {
            return false;
        }
        for (int index = 0; index < name.length(); index++) {
            char character = name.charAt(index);
            if ((character < 'a' || character > 'z')
                    && (character < '0' || character > '9')
                    && character != '_' && character != '+'
                    && character != '-') {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ChatChannelIconSpec)) {
            return false;
        }
        ChatChannelIconSpec that = (ChatChannelIconSpec)other;
        return this.kind == that.kind && this.meta == that.meta
                && this.name.equals(that.name);
    }

    @Override
    public int hashCode() {
        return (this.kind.hashCode() * 31 + this.name.hashCode()) * 31
                + this.meta;
    }

    @Override
    public String toString() {
        return toText();
    }
}
