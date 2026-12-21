package com.ninuna.losttales.compat.discord;

import java.util.HashMap;
import java.util.Map;

// Not thread-safe. Each one belongs to a single worker.
final class DiscordRetryClock {
    static final long MIN_WAIT_MILLIS = 5000L;
    static final long MAX_WAIT_MILLIS = 60000L;

    private static final class Hold {
        long notBeforeMillis;
        long nextWaitMillis = MIN_WAIT_MILLIS;
    }

    private final Map<String, Hold> held = new HashMap<String, Hold>();

    boolean mayAsk(String key, long nowMillis) {
        Hold hold = this.held.get(key);
        return hold == null || nowMillis >= hold.notBeforeMillis;
    }

    void failed(String key, long nowMillis) {
        Hold hold = this.held.get(key);
        if (hold == null) {
            hold = new Hold();
            this.held.put(key, hold);
        }
        hold.notBeforeMillis = nowMillis + hold.nextWaitMillis;
        hold.nextWaitMillis = Math.min(MAX_WAIT_MILLIS, hold.nextWaitMillis * 2L);
    }

    void answered(String key) {
        this.held.remove(key);
    }
}
