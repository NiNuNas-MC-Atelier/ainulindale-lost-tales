package com.ninuna.losttales.compat.discord;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

// Discord counts each bucket per webhook or channel, so state is kept per bucket and lane. Worker
// thread only.
final class DiscordRateBuckets {
    static final String ROUTE_WEBHOOK_POST = "webhook-post";
    static final String ROUTE_WEBHOOK_EDIT = "webhook-edit";
    static final String ROUTE_WEBHOOK_DELETE = "webhook-delete";
    static final String ROUTE_REACTION = "reaction";
    static final int MAX_STATES = 256;

    private final Map<String, String> bucketByRoute = new HashMap<String, String>();
    private final LinkedHashMap<String, Long> resets =
            new LinkedHashMap<String, Long>(16, 0.75F, true);
    private long globalResetMillis;

    void observe(String route, String major, DiscordRateLimit limit,
                 long nowMillis) {
        if (route == null || major == null || limit == null
                || limit == DiscordRateLimit.NONE) {
            return;
        }
        if (limit.bucket.length() > 0) {
            this.bucketByRoute.put(route, limit.bucket);
        }
        String key = key(route, major);
        if (limit.exhausted() && limit.resetAfterMillis > 0L) {
            this.resets.put(key, Long.valueOf(nowMillis + limit.resetAfterMillis));
            while (this.resets.size() > MAX_STATES) {
                Iterator<String> eldest = this.resets.keySet().iterator();
                eldest.next();
                eldest.remove();
            }
        } else if (limit.remaining > 0) {
            this.resets.remove(key);
        }
    }

    long holdUntil(String route, String major, long nowMillis) {
        if (route == null || major == null || this.resets.isEmpty()) {
            return 0L;
        }
        String key = key(route, major);
        Long reset = this.resets.get(key);
        if (reset == null) {
            return 0L;
        }
        if (reset.longValue() <= nowMillis) {
            this.resets.remove(key);
            return 0L;
        }
        return reset.longValue();
    }

    void holdGlobal(long untilMillis) {
        this.globalResetMillis = Math.max(this.globalResetMillis, untilMillis);
    }

    long globalHoldUntil(long nowMillis) {
        return this.globalResetMillis > nowMillis ? this.globalResetMillis : 0L;
    }

    private String key(String route, String major) {
        String bucket = this.bucketByRoute.get(route);
        return (bucket == null ? "route " + route : "bucket " + bucket)
                + '\n' + major;
    }
}
