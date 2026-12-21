package com.ninuna.losttales.compat.discord;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Discord limits each webhook on its own, so each gets its own lane and clock. Worker thread only.
final class DiscordOutboundLanes<T> {
    static final int MAX_PER_LANE = 128;
    static final long MIN_RETRY_MILLIS = 5000L;
    static final long MAX_RETRY_MILLIS = 60000L;

    private final Map<String, Lane<T>> lanes = new LinkedHashMap<String, Lane<T>>();

    boolean add(String webhook, T item) {
        Lane<T> lane = this.lanes.get(webhook);
        if (lane == null) {
            lane = new Lane<T>();
            this.lanes.put(webhook, lane);
        }
        if (lane.items.size() >= MAX_PER_LANE) {
            return false;
        }
        lane.items.add(item);
        return true;
    }

    List<String> due(long nowMillis) {
        List<String> due = new ArrayList<String>();
        for (Map.Entry<String, Lane<T>> entry : this.lanes.entrySet()) {
            Lane<T> lane = entry.getValue();
            if (!lane.items.isEmpty() && nowMillis >= lane.notBeforeMillis) {
                due.add(entry.getKey());
            }
        }
        return due;
    }

    T peek(String webhook) {
        Lane<T> lane = this.lanes.get(webhook);
        return lane == null ? null : lane.items.peek();
    }

    void poll(String webhook) {
        Lane<T> lane = this.lanes.get(webhook);
        if (lane != null) {
            lane.items.poll();
            lane.headFailures = 0;
        }
    }

    void delay(String webhook, long untilMillis) {
        Lane<T> lane = this.lanes.get(webhook);
        if (lane != null) {
            lane.notBeforeMillis = untilMillis;
        }
    }

    long failed(String webhook, long nowMillis) {
        Lane<T> lane = this.lanes.get(webhook);
        if (lane == null) {
            return nowMillis;
        }
        lane.failures = Math.min(lane.failures + 1, 31);
        lane.headFailures++;
        long wait = MIN_RETRY_MILLIS;
        for (int step = 1; step < lane.failures && wait < MAX_RETRY_MILLIS;
                step++) {
            wait *= 2L;
        }
        lane.notBeforeMillis = nowMillis + Math.min(MAX_RETRY_MILLIS, wait);
        return lane.notBeforeMillis;
    }

    void succeeded(String webhook) {
        Lane<T> lane = this.lanes.get(webhook);
        if (lane != null) {
            lane.failures = 0;
        }
    }

    // Counted per lane, since one correction can wait in several lanes.
    int headFailures(String webhook) {
        Lane<T> lane = this.lanes.get(webhook);
        return lane == null ? 0 : lane.headFailures;
    }

    void drop(String webhook) {
        Lane<T> lane = this.lanes.get(webhook);
        if (lane != null) {
            lane.items.clear();
            lane.headFailures = 0;
        }
    }

    List<T> items(String webhook) {
        Lane<T> lane = this.lanes.get(webhook);
        return lane == null ? Collections.<T>emptyList()
                : Collections.unmodifiableList(new ArrayList<T>(lane.items));
    }

    List<String> webhooks() {
        return Collections.unmodifiableList(new ArrayList<String>(this.lanes.keySet()));
    }

    long nextDueMillis() {
        long next = Long.MAX_VALUE;
        for (Lane<T> lane : this.lanes.values()) {
            if (!lane.items.isEmpty()) {
                next = Math.min(next, lane.notBeforeMillis);
            }
        }
        return next;
    }

    private static final class Lane<T> {
        final ArrayDeque<T> items = new ArrayDeque<T>();
        long notBeforeMillis;
        int failures;
        int headFailures;
    }
}
