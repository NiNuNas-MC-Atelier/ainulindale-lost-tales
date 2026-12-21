package com.ninuna.losttales.client.chat;

final class ChatAutoAway {
    static final long IDLE_NANOS = 5L * 60L * 1000000000L;

    enum Change {
        NONE,
        GO_IDLE,
        COME_BACK
    }

    private ChatAutoAway() {}

    static Change step(boolean active, long nowNanos, long lastActivityNanos,
                       boolean idle) {
        if (active) {
            return idle ? Change.COME_BACK : Change.NONE;
        }
        if (!idle && nowNanos - lastActivityNanos >= IDLE_NANOS) {
            return Change.GO_IDLE;
        }
        return Change.NONE;
    }
}
