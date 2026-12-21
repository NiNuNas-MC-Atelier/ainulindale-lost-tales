package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatDeliveryMark;
import com.ninuna.losttales.chat.ChatMessageIds;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ClientChatDeliveryMarks {
    static final int MAX_MARKS = 128;

    private static final LinkedHashMap<Long, Mark> BY_MESSAGE =
            new LinkedHashMap<Long, Mark>();

    private ClientChatDeliveryMarks() {}

    public static ChatDeliveryMark.State stateOf(int chatLineId) {
        Mark mark = markOf(chatLineId);
        return mark == null ? ChatDeliveryMark.State.NONE : mark.state;
    }

    public static ChatDeliveryMark.Reason reasonOf(int chatLineId) {
        Mark mark = markOf(chatLineId);
        return mark == null ? ChatDeliveryMark.Reason.NONE : mark.reason;
    }

    public static synchronized void apply(long messageId,
                                          ChatDeliveryMark.State state,
                                          ChatDeliveryMark.Reason reason) {
        if (!ChatMessageIds.isServerId(messageId) || state == null) {
            return;
        }
        Long key = Long.valueOf(messageId);
        if (state == ChatDeliveryMark.State.NONE) {
            BY_MESSAGE.remove(key);
            return;
        }
        Mark previous = BY_MESSAGE.get(key);
        if (previous != null && previous.state == ChatDeliveryMark.State.FAILED
                && state == ChatDeliveryMark.State.RETRYING) {
            return;
        }
        BY_MESSAGE.put(key, new Mark(state,
                reason == null ? ChatDeliveryMark.Reason.NONE : reason));
        while (BY_MESSAGE.size() > MAX_MARKS) {
            Iterator<Map.Entry<Long, Mark>> oldest =
                    BY_MESSAGE.entrySet().iterator();
            oldest.next();
            oldest.remove();
        }
    }

    public static synchronized void clear() {
        BY_MESSAGE.clear();
    }

    private static Mark markOf(int chatLineId) {
        synchronized (ClientChatDeliveryMarks.class) {
            if (BY_MESSAGE.isEmpty()) {
                return null;
            }
        }
        long messageId = ClientChatMessageIds.messageIdOf(chatLineId);
        if (!ChatMessageIds.isServerId(messageId)) {
            return null;
        }
        synchronized (ClientChatDeliveryMarks.class) {
            return BY_MESSAGE.get(Long.valueOf(messageId));
        }
    }

    private static final class Mark {
        final ChatDeliveryMark.State state;
        final ChatDeliveryMark.Reason reason;

        Mark(ChatDeliveryMark.State state, ChatDeliveryMark.Reason reason) {
            this.state = state;
            this.reason = reason;
        }
    }
}
