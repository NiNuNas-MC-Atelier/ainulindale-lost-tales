package com.ninuna.losttales.client.quest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;

public final class ClientQuestNews {
    static final int MAX_NEWS = 50;

    public static final class News {
        public final String questId;
        public final String line;
        public final long timeMillis;
        final long serial;

        News(String questId, String line, long timeMillis, long serial) {
            this.questId = questId;
            this.line = line;
            this.timeMillis = timeMillis;
            this.serial = serial;
        }
    }

    private static final LinkedList<News> NEWS = new LinkedList<News>();
    private static long nextSerial = 1L;
    private static long seenUpTo;

    private ClientQuestNews() {}

    public static synchronized void record(String questId, String line) {
        if (questId == null || questId.length() == 0 || line == null
                || line.length() == 0) {
            return;
        }
        NEWS.addLast(new News(questId, line, System.currentTimeMillis(),
                nextSerial++));
        while (NEWS.size() > MAX_NEWS) {
            NEWS.removeFirst();
        }
    }

    public static synchronized List<News> all() {
        List<News> newest = new ArrayList<News>(NEWS);
        Collections.reverse(newest);
        return newest;
    }

    public static synchronized int unseen() {
        int count = 0;
        for (News news : NEWS) {
            if (news.serial > seenUpTo) {
                count++;
            }
        }
        return count;
    }

    public static synchronized void markSeen() {
        seenUpTo = nextSerial - 1L;
    }

    public static synchronized void clear() {
        NEWS.clear();
        seenUpTo = nextSerial - 1L;
    }
}
