package com.ninuna.losttales.chat;

import java.nio.charset.Charset;

public final class ChatTypedText {
    public static final String ACTION_PREFIX = "/me ";
    public static final int MAX_UTF8_BYTES = ChatMessageValidator.MAX_UTF8_BYTES
            + ACTION_PREFIX.length();

    private static final Charset UTF_8 = Charset.forName("UTF-8");

    private ChatTypedText() {}

    public static boolean isValid(String typed) {
        if (typed == null) {
            return false;
        }
        if (typed.length() == 0) {
            return true;
        }
        if (typed.getBytes(UTF_8).length > MAX_UTF8_BYTES) {
            return false;
        }
        String words = typed.startsWith(ACTION_PREFIX)
                ? typed.substring(ACTION_PREFIX.length()) : typed;
        return ChatMessageValidator.isValid(words);
    }

    public static String kept(String typed, String message) {
        if (typed == null || !isValid(typed) || typed.equals(message)) {
            return "";
        }
        return typed;
    }
}
