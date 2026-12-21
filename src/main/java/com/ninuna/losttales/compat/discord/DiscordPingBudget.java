package com.ninuna.losttales.compat.discord;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

final class DiscordPingBudget {
    static final int MOST_PINGS = 10;
    static final long WINDOW_MILLIS = 60000L;
    private static final int MOST_PLAYERS = 512;

    private final Map<UUID, Deque<Long>> spent = new HashMap<UUID, Deque<Long>>();

    synchronized boolean allows(UUID sender, int pings, long now) {
        if (pings <= 0) {
            return true;
        }
        if (sender == null || pings > MOST_PINGS) {
            return false;
        }
        Deque<Long> times = this.spent.get(sender);
        if (times == null) {
            return true;
        }
        dropExpired(times, now);
        return times.size() + pings <= MOST_PINGS;
    }

    synchronized void spend(UUID sender, int pings, long now) {
        if (sender == null || pings <= 0) {
            return;
        }
        Deque<Long> times = this.spent.get(sender);
        if (times == null) {
            if (this.spent.size() >= MOST_PLAYERS) {
                forgetIdle(now);
            }
            times = new ArrayDeque<Long>();
            this.spent.put(sender, times);
        }
        dropExpired(times, now);
        for (int index = 0; index < Math.min(pings, MOST_PINGS); index++) {
            times.addLast(Long.valueOf(now));
        }
        while (times.size() > MOST_PINGS) {
            times.pollFirst();
        }
    }

    private static void dropExpired(Deque<Long> times, long now) {
        while (!times.isEmpty() && now - times.peekFirst().longValue() >= WINDOW_MILLIS) {
            times.pollFirst();
        }
    }

    synchronized void clear() {
        this.spent.clear();
    }

    private void forgetIdle(long now) {
        Iterator<Map.Entry<UUID, Deque<Long>>> entries =
                this.spent.entrySet().iterator();
        while (entries.hasNext()) {
            Deque<Long> times = entries.next().getValue();
            if (times.isEmpty() || now - times.peekLast().longValue() >= WINDOW_MILLIS) {
                entries.remove();
            }
        }
    }
}
