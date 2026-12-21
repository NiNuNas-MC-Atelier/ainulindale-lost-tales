package com.ninuna.losttales.compat.discord;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

final class DiscordChannelCap {
    static final long WINDOW_MILLIS = 5000L;
    static final long REPORT_MILLIS = 60000L;
    static final int MOST_LINES = 256;
    private static final int MOST_CHANNELS = 512;

    private final Map<String, Deque<Long>> taken = new HashMap<String, Deque<Long>>();
    private final Map<String, Integer> dropped = new LinkedHashMap<String, Integer>();
    private long reportedAt;
    private boolean reported;

    synchronized boolean admits(String channelId, int most, long now) {
        String channel = channelId == null ? "" : channelId;
        int cap = Math.max(1, Math.min(MOST_LINES, most));
        Deque<Long> times = this.taken.get(channel);
        if (times == null) {
            if (this.taken.size() >= MOST_CHANNELS) {
                forgetIdle(now);
            }
            times = new ArrayDeque<Long>();
            this.taken.put(channel, times);
        }
        while (!times.isEmpty() && now - times.peekFirst().longValue() >= WINDOW_MILLIS) {
            times.pollFirst();
        }
        if (times.size() >= cap) {
            Integer count = this.dropped.get(channel);
            if (count == null && this.dropped.size() >= MOST_CHANNELS) {
                return false;
            }
            this.dropped.put(channel, Integer.valueOf(count == null ? 1
                    : count.intValue() + 1));
            return false;
        }
        times.addLast(Long.valueOf(now));
        return true;
    }

    synchronized Map<String, Integer> takeReport(long now) {
        if (this.dropped.isEmpty()
                || (this.reported && now - this.reportedAt < REPORT_MILLIS)) {
            return Collections.emptyMap();
        }
        Map<String, Integer> report = new LinkedHashMap<String, Integer>(this.dropped);
        this.dropped.clear();
        this.reported = true;
        this.reportedAt = now;
        return report;
    }

    synchronized void clear() {
        this.taken.clear();
        this.dropped.clear();
        this.reported = false;
        this.reportedAt = 0L;
    }

    private void forgetIdle(long now) {
        Iterator<Map.Entry<String, Deque<Long>>> entries = this.taken.entrySet().iterator();
        while (entries.hasNext()) {
            Deque<Long> times = entries.next().getValue();
            if (times.isEmpty() || now - times.peekLast().longValue() >= WINDOW_MILLIS) {
                entries.remove();
            }
        }
    }
}
