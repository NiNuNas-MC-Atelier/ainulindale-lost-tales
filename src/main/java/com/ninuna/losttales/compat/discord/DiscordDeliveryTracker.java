package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.chat.ChatDeliveryMark;
import com.ninuna.losttales.chat.ChatMessageIds;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Worker thread only. Nothing here is synchronized.
final class DiscordDeliveryTracker {
    static final long RETRY_MARK_AFTER_MILLIS = 5000L;
    static final int MAX_TRACKED = 1024;
    static final int MAX_REMEMBERED_LOST = 256;

    private final LinkedHashMap<Long, Entry> entries = new LinkedHashMap<Long, Entry>();
    private final LinkedHashSet<Long> lostIds = new LinkedHashSet<Long>();

    void queued(long messageId, UUID senderId, long queuedAtMillis) {
        if (senderId == null || !ChatMessageIds.isServerId(messageId)) {
            return;
        }
        Long key = Long.valueOf(messageId);
        if (this.lostIds.contains(key)) {
            return;
        }
        Entry entry = this.entries.get(key);
        if (entry == null) {
            entry = new Entry(senderId, queuedAtMillis);
            this.entries.put(key, entry);
            while (this.entries.size() > MAX_TRACKED) {
                Iterator<Long> oldest = this.entries.keySet().iterator();
                oldest.next();
                oldest.remove();
            }
        }
        entry.pending++;
    }

    void limited(long messageId) {
        waitsOn(messageId, ChatDeliveryMark.Reason.LIMITED);
    }

    void failed(long messageId) {
        waitsOn(messageId, ChatDeliveryMark.Reason.FAILING);
    }

    Mark delivered(long messageId) {
        Long key = Long.valueOf(messageId);
        Entry entry = this.entries.get(key);
        if (entry == null) {
            return null;
        }
        entry.pending--;
        if (entry.pending > 0) {
            return null;
        }
        settle(key, entry);
        return entry.clockShown && !entry.copyLost
                ? new Mark(entry.senderId, messageId,
                        ChatDeliveryMark.State.NONE, ChatDeliveryMark.Reason.NONE)
                : null;
    }

    Mark lost(long messageId, ChatDeliveryMark.Reason reason) {
        Long key = Long.valueOf(messageId);
        Entry entry = this.entries.get(key);
        if (entry == null) {
            return null;
        }
        entry.pending--;
        boolean first = !entry.copyLost;
        entry.copyLost = true;
        if (entry.pending <= 0) {
            settle(key, entry);
        }
        return first ? new Mark(entry.senderId, messageId,
                ChatDeliveryMark.State.FAILED, reason) : null;
    }

    List<Mark> due(long nowMillis) {
        List<Mark> marks = null;
        for (Map.Entry<Long, Entry> item : this.entries.entrySet()) {
            Entry entry = item.getValue();
            if (nowMillis - entry.queuedAtMillis < RETRY_MARK_AFTER_MILLIS) {
                break;
            }
            if (entry.clockShown || entry.copyLost) {
                continue;
            }
            entry.clockShown = true;
            if (marks == null) {
                marks = new ArrayList<Mark>();
            }
            marks.add(new Mark(entry.senderId, item.getKey().longValue(),
                    ChatDeliveryMark.State.RETRYING, entry.cause));
        }
        return marks == null ? Collections.<Mark>emptyList() : marks;
    }

    long nextDueMillis() {
        for (Entry entry : this.entries.values()) {
            if (!entry.clockShown && !entry.copyLost) {
                return entry.queuedAtMillis + RETRY_MARK_AFTER_MILLIS;
            }
        }
        return Long.MAX_VALUE;
    }

    List<Mark> abandon() {
        List<Mark> marks = new ArrayList<Mark>();
        for (Map.Entry<Long, Entry> item : this.entries.entrySet()) {
            Entry entry = item.getValue();
            if (!entry.copyLost) {
                marks.add(new Mark(entry.senderId, item.getKey().longValue(),
                        ChatDeliveryMark.State.FAILED,
                        ChatDeliveryMark.Reason.STOPPED));
            }
        }
        this.entries.clear();
        this.lostIds.clear();
        return marks;
    }

    private void waitsOn(long messageId, ChatDeliveryMark.Reason cause) {
        Entry entry = this.entries.get(Long.valueOf(messageId));
        if (entry != null) {
            entry.cause = cause;
        }
    }

    private void settle(Long key, Entry entry) {
        this.entries.remove(key);
        if (entry.copyLost) {
            this.lostIds.add(key);
            while (this.lostIds.size() > MAX_REMEMBERED_LOST) {
                Iterator<Long> oldest = this.lostIds.iterator();
                oldest.next();
                oldest.remove();
            }
        }
    }

    static final class Mark {
        final UUID senderId;
        final long messageId;
        final ChatDeliveryMark.State state;
        final ChatDeliveryMark.Reason reason;

        Mark(UUID senderId, long messageId, ChatDeliveryMark.State state,
             ChatDeliveryMark.Reason reason) {
            this.senderId = senderId;
            this.messageId = messageId;
            this.state = state;
            this.reason = reason;
        }
    }

    private static final class Entry {
        final UUID senderId;
        final long queuedAtMillis;
        int pending;
        boolean clockShown;
        boolean copyLost;
        ChatDeliveryMark.Reason cause = ChatDeliveryMark.Reason.WAITING;

        Entry(UUID senderId, long queuedAtMillis) {
            this.senderId = senderId;
            this.queuedAtMillis = queuedAtMillis;
        }
    }
}
