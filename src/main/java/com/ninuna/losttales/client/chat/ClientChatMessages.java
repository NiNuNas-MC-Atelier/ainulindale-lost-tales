package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import net.minecraft.util.IChatComponent;
import java.util.Iterator;
import java.util.LinkedHashMap;

// An edited message is rebuilt from its parts with the new text. Patching the text in place would
// be less reliable.
final class ClientChatMessages {
    private static final LinkedHashMap<Long, Remembered> ENTRIES =
            new LinkedHashMap<Long, Remembered>();

    private ClientChatMessages() {}

    static synchronized void remember(LostTalesChatMessagePacket packet,
                                      ConversationPage page, int[] showcaseIds) {
        remember(packet, page, showcaseIds, ChatBodyKind.MESSAGE, null);
    }

    static synchronized void remember(LostTalesChatMessagePacket packet,
                                      ConversationPage page, int[] showcaseIds,
                                      ChatBodyKind kind, IChatComponent body) {
        if (packet == null || page == null
                || !ChatMessageIds.isServerId(packet.getMessageId())) {
            return;
        }
        ENTRIES.put(Long.valueOf(packet.getMessageId()),
                new Remembered(packet, page, showcaseIds, false, kind, body));
        while (ENTRIES.size() > ClientChatChannelViews.maxTrackedLines()) {
            Iterator<Long> oldest = ENTRIES.keySet().iterator();
            oldest.next();
            oldest.remove();
        }
    }

    static synchronized Remembered get(long messageId) {
        return ENTRIES.get(Long.valueOf(messageId));
    }

    static synchronized void rewrite(long messageId,
                                     LostTalesChatMessagePacket packet) {
        Remembered entry = ENTRIES.get(Long.valueOf(messageId));
        if (entry == null || packet == null) {
            return;
        }
        ENTRIES.put(Long.valueOf(messageId),
                new Remembered(packet, entry.page, entry.showcaseIds, true,
                        entry.kind, entry.body));
    }

    static synchronized void refresh(long messageId,
                                     LostTalesChatMessagePacket packet) {
        Remembered entry = ENTRIES.get(Long.valueOf(messageId));
        if (entry == null || packet == null) {
            return;
        }
        ENTRIES.put(Long.valueOf(messageId), new Remembered(packet,
                entry.page, entry.showcaseIds, entry.edited, entry.kind,
                entry.body));
    }

    static synchronized java.util.List<Long> replyingTo(long messageId) {
        java.util.List<Long> result = new java.util.ArrayList<Long>();
        if (!ChatMessageIds.isServerId(messageId)) {
            return result;
        }
        for (java.util.Map.Entry<Long, Remembered> entry
                : ENTRIES.entrySet()) {
            if (entry.getValue().packet.getReply().getMessageId()
                    == messageId) {
                result.add(entry.getKey());
            }
        }
        return result;
    }

    static synchronized void forget(long messageId) {
        ENTRIES.remove(Long.valueOf(messageId));
    }

    static synchronized void clear() {
        ENTRIES.clear();
    }

    static final class Remembered {
        final LostTalesChatMessagePacket packet;
        final ConversationPage page;
        final int[] showcaseIds;
        final boolean edited;
        final ChatBodyKind kind;
        final IChatComponent body;

        private Remembered(LostTalesChatMessagePacket packet, ConversationPage page,
                           int[] showcaseIds, boolean edited,
                           ChatBodyKind kind, IChatComponent body) {
            this.packet = packet;
            this.page = page;
            this.showcaseIds = showcaseIds;
            this.edited = edited;
            this.kind = kind == null ? ChatBodyKind.MESSAGE : kind;
            this.body = body;
        }
    }
}
