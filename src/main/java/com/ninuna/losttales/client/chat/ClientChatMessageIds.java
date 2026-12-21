package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatMessageIds;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

// Local ids are negative, so they can't be mistaken for server ids.
public final class ClientChatMessageIds {
    private static final LinkedHashMap<Integer, Long> BY_LINE =
            new LinkedHashMap<Integer, Long>();
    private static final Map<Long, Integer> BY_MESSAGE =
            new HashMap<Long, Integer>();
    private static long lastLocalId;

    private ClientChatMessageIds() {}

    public static synchronized long nextLocal() {
        lastLocalId--;
        return lastLocalId;
    }

    public static synchronized void remember(int chatLineId, long messageId) {
        if (messageId == ChatMessageIds.NONE) {
            return;
        }
        Long id = Long.valueOf(messageId);
        Long previous = BY_LINE.put(Integer.valueOf(chatLineId), id);
        if (previous != null) {
            BY_MESSAGE.remove(previous);
        }
        BY_MESSAGE.put(id, Integer.valueOf(chatLineId));
        while (BY_LINE.size() > ClientChatChannelViews.maxTrackedLines()) {
            Iterator<Map.Entry<Integer, Long>> oldest =
                    BY_LINE.entrySet().iterator();
            Map.Entry<Integer, Long> entry = oldest.next();
            oldest.remove();
            Integer line = BY_MESSAGE.get(entry.getValue());
            if (line != null && line.equals(entry.getKey())) {
                BY_MESSAGE.remove(entry.getValue());
            }
        }
    }

    public static synchronized long messageIdOf(int chatLineId) {
        Long id = BY_LINE.get(Integer.valueOf(chatLineId));
        return id == null ? ChatMessageIds.NONE : id.longValue();
    }

    public static synchronized Integer chatLineIdOf(long messageId) {
        return messageId == ChatMessageIds.NONE ? null
                : BY_MESSAGE.get(Long.valueOf(messageId));
    }

    public static synchronized void clear() {
        BY_LINE.clear();
        BY_MESSAGE.clear();
        lastLocalId = 0L;
    }
}
