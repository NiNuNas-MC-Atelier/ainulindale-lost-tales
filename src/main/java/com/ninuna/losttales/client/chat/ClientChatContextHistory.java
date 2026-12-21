package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesChatContextHistoryPacket;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

// The client adds replayed lines without clearing, so the request carries the newest message held
// and the answer only adds what's missing.
final class ClientChatContextHistory {

    private static final Set<String> ASKED = new HashSet<String>();
    private static final Map<String, Long> NEWEST = new HashMap<String, Long>();

    private ClientChatContextHistory() {}

    static synchronized void remember(ConversationPage page, long messageId) {
        if (page == null || !ChatMessageIds.isServerId(messageId)
                || !isScoped(page)) {
            return;
        }
        Long newest = NEWEST.get(page.id());
        if (newest == null || messageId > newest.longValue()) {
            NEWEST.put(page.id(), Long.valueOf(messageId));
        }
    }

    static synchronized void request(ConversationPage page, String scopeValue) {
        if (page == null || !isScoped(page) || scopeValue == null
                || scopeValue.length() == 0 || !ASKED.add(page.id())) {
            return;
        }
        Long newest = NEWEST.get(page.id());
        LostTalesNetworkHandler.CHANNEL.sendToServer(
                new LostTalesChatContextHistoryPacket(page.getChannel(), scopeValue,
                        newest == null ? ChatMessageIds.NONE : newest.longValue()));
    }

    private static boolean isScoped(ConversationPage page) {
        return page != null && !page.isWhisper() && page.getChannel() != null
                && page.getChannel().isScoped()
                && page.getOwnerKey().length() > 0;
    }

    static synchronized void clear() {
        ASKED.clear();
        NEWEST.clear();
    }

    static String scopeOf(ConversationPage page) {
        return isScoped(page) ? page.getOwnerKey() : "";
    }
}
