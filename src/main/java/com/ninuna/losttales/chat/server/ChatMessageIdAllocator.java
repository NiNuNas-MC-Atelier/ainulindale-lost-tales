package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.chat.ChatMessageIds;

// Ids stay strictly increasing, even if the clock jumps back.
public final class ChatMessageIdAllocator {
    private static long lastId;

    private ChatMessageIdAllocator() {}

    public static synchronized long next() {
        long now = System.currentTimeMillis();
        lastId = now > lastId ? now : lastId + 1L;
        return lastId;
    }

    public static synchronized void seed(long id) {
        if (id > lastId) {
            lastId = id;
        }
    }

    public static synchronized void reset() {
        lastId = 0L;
    }
}
