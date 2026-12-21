package com.ninuna.losttales.chat.server;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

// The note is taken on the network thread as it arrives, so it's in place before the command runs.
public final class ChatCommandContexts {
    static final long VALID_MILLIS = 5000L;
    static final int MAX_LINES_PER_COMMAND = 32;
    private static final int MAX_ENTRIES = 512;
    private static final ConcurrentHashMap<UUID, Entry> CONTEXTS =
            new ConcurrentHashMap<UUID, Entry>();
    private static final ConcurrentHashMap<UUID, Entry> RUNNING =
            new ConcurrentHashMap<UUID, Entry>();

    private ChatCommandContexts() {}

    public static void note(UUID playerId, String pageId, long nowMillis) {
        if (playerId == null || pageId == null || pageId.length() == 0) {
            return;
        }
        if (CONTEXTS.size() >= MAX_ENTRIES) {
            purge(nowMillis);
            if (CONTEXTS.size() >= MAX_ENTRIES) {
                return;
            }
        }
        CONTEXTS.put(playerId, new Entry(pageId, nowMillis));
    }

    public static String take(UUID playerId, long nowMillis) {
        Entry entry = playerId == null ? null : CONTEXTS.remove(playerId);
        if (entry == null || !entry.isFresh(nowMillis)) {
            return "";
        }
        return entry.pageId;
    }

    public static String beginCommand(UUID playerId, long nowMillis) {
        String pageId = take(playerId, nowMillis);
        if (playerId == null) {
            return "";
        }
        if (pageId.length() == 0) {
            RUNNING.remove(playerId);
            return "";
        }
        if (RUNNING.size() >= MAX_ENTRIES) {
            purge(RUNNING, nowMillis);
        }
        if (RUNNING.size() < MAX_ENTRIES) {
            RUNNING.put(playerId, new Entry(pageId, nowMillis));
        }
        return pageId;
    }

    public static String answerLine(UUID playerId, long nowMillis) {
        Entry entry = playerId == null ? null : RUNNING.get(playerId);
        if (entry == null) {
            return "";
        }
        if (!entry.isFresh(nowMillis) || entry.linesKept >= MAX_LINES_PER_COMMAND) {
            RUNNING.remove(playerId);
            return "";
        }
        entry.linesKept++;
        return entry.pageId;
    }

    private static void purge(long nowMillis) {
        purge(CONTEXTS, nowMillis);
    }

    private static void purge(Map<UUID, Entry> entries, long nowMillis) {
        Iterator<Map.Entry<UUID, Entry>> walk = entries.entrySet().iterator();
        while (walk.hasNext()) {
            Map.Entry<UUID, Entry> entry = walk.next();
            if (entry.getValue() == null
                    || !entry.getValue().isFresh(nowMillis)) {
                walk.remove();
            }
        }
    }

    public static void clear() {
        CONTEXTS.clear();
        RUNNING.clear();
    }

    static int size() {
        return CONTEXTS.size();
    }

    private static final class Entry {
        final String pageId;
        final long notedMillis;
        int linesKept;

        Entry(String pageId, long notedMillis) {
            this.pageId = pageId;
            this.notedMillis = notedMillis;
        }

        boolean isFresh(long nowMillis) {
            long age = nowMillis - this.notedMillis;
            return age >= 0L && age <= VALID_MILLIS;
        }
    }
}
