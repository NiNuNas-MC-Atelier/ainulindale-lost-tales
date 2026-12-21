package com.ninuna.losttales.chat;

public final class ChatColorMarkers {
    public static final String PREFIX = "losttales-chat-color:";

    private ChatColorMarkers() {}

    public static String value(int rgb) {
        return PREFIX + hex(rgb);
    }

    public static String hex(int rgb) {
        String hex = Integer.toHexString(rgb & 0xFFFFFF);
        StringBuilder result = new StringBuilder(6);
        for (int index = hex.length(); index < 6; index++) {
            result.append('0');
        }
        return result.append(hex).toString();
    }

    public static Integer decode(String value) {
        if (value == null || !value.startsWith(PREFIX)
                || value.length() != PREFIX.length() + 6) {
            return null;
        }
        try {
            return Integer.valueOf(Integer.parseInt(
                    value.substring(PREFIX.length()), 16) & 0xFFFFFF);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
