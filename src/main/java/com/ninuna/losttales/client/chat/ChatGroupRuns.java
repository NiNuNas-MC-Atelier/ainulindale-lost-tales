package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.config.LostTalesConfig;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.UUID;
import net.minecraft.util.IChatComponent;

// Each view decides grouping itself, since a channel window and the feed see different neighbours.
// A run lasts eight minutes from its first message.
final class ChatGroupRuns {
    private static final long GROUP_WINDOW_MILLIS = 8L * 60L * 1000L;
    static final UUID NARRATOR_VOICE = UUID.nameUUIDFromBytes(
            "losttales:narrator".getBytes(java.nio.charset.Charset.forName("UTF-8")));
    static long feedRunMillis() {
        return ChatFeedPlacement.fadeTicks() * 1000L / 20L;
    }
    private static final LinkedHashMap<Integer, Entry> ENTRIES =
            new LinkedHashMap<Integer, Entry>();

    private ChatGroupRuns() {}

    static synchronized void remember(int chatLineId, ConversationPage page,
                                      UUID senderId, String identityName,
                                      boolean accountLine,
                                      long timestampMillis,
                                      boolean groupable,
                                      IChatComponent groupedLine) {
        if (page == null || senderId == null || identityName == null
                || groupedLine == null) {
            return;
        }
        ENTRIES.put(Integer.valueOf(chatLineId), new Entry(ConversationPage.viewedConversation(page),
                senderId, identityName, accountLine, timestampMillis,
                groupable, groupedLine));
        while (ENTRIES.size() > ClientChatChannelViews.maxTrackedLines()) {
            Iterator<Integer> oldest = ENTRIES.keySet().iterator();
            oldest.next();
            oldest.remove();
        }
    }

    static synchronized void replaceGroupedLine(int chatLineId,
                                                IChatComponent groupedLine) {
        Entry entry = ENTRIES.get(Integer.valueOf(chatLineId));
        if (entry == null || groupedLine == null) {
            return;
        }
        ENTRIES.put(Integer.valueOf(chatLineId), new Entry(entry.page,
                entry.senderId, entry.identityName, entry.accountLine,
                entry.timestampMillis, entry.groupable, groupedLine));
    }

    static synchronized void forget(int chatLineId) {
        ENTRIES.remove(Integer.valueOf(chatLineId));
    }

    static synchronized Entry of(int chatLineId) {
        return ENTRIES.get(Integer.valueOf(chatLineId));
    }

    static synchronized boolean[] continuationsOf(int[] lineIdsNewestFirst,
                                                  boolean[] opensRun) {
        return walk(lineIdsNewestFirst, Long.MAX_VALUE, opensRun);
    }

    static synchronized boolean[] continuationsInFeed(
            int[] lineIdsNewestFirst) {
        return walk(lineIdsNewestFirst, feedRunMillis(), null);
    }

    private static boolean[] walk(int[] lineIds, long previousSpanMillis,
                                  boolean[] opensRun) {
        boolean[] grouped = new boolean[lineIds == null ? 0 : lineIds.length];
        Entry previous = null;
        Entry runHead = null;
        for (int index = grouped.length - 1; index >= 0; index--) {
            Entry entry = of(lineIds[index]);
            boolean opens = opensRun != null && index < opensRun.length
                    && opensRun[index];
            grouped[index] = !opens && entry != null && entry.groupable
                    && sameVoice(previous, entry)
                    && runHead != null
                    && entry.timestampMillis - runHead.timestampMillis
                            <= GROUP_WINDOW_MILLIS
                    && entry.timestampMillis - previous.timestampMillis
                            <= previousSpanMillis;
            if (!grouped[index]) {
                runHead = entry;
            }
            previous = entry;
        }
        return grouped;
    }

    private static boolean sameVoice(Entry previous, Entry next) {
        return LostTalesConfig.enableChatMessageGrouping
                && previous != null && next != null
                && previous.page.equals(next.page)
                && previous.senderId.equals(next.senderId)
                && previous.accountLine == next.accountLine
                && previous.identityName.equalsIgnoreCase(next.identityName)
                && next.timestampMillis >= previous.timestampMillis;
    }

    static synchronized void clear() {
        ENTRIES.clear();
    }

    static final class Entry {
        final ConversationPage page;
        final UUID senderId;
        final String identityName;
        final boolean accountLine;
        final long timestampMillis;
        final boolean groupable;
        final IChatComponent groupedLine;

        private Entry(ConversationPage page, UUID senderId, String identityName,
                      boolean accountLine, long timestampMillis,
                      boolean groupable, IChatComponent groupedLine) {
            this.groupable = groupable;
            this.page = page;
            this.senderId = senderId;
            this.identityName = identityName;
            this.accountLine = accountLine;
            this.timestampMillis = timestampMillis;
            this.groupedLine = groupedLine;
        }
    }
}
