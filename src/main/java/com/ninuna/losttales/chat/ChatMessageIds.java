package com.ninuna.losttales.chat;

public final class ChatMessageIds {
    public static final long NONE = 0L;

    private ChatMessageIds() {}

    public static boolean isServerId(long messageId) {
        return messageId > NONE;
    }

    public static boolean isLocalId(long messageId) {
        return messageId < NONE;
    }
}
