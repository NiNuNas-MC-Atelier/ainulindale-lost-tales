package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.chat.server.ChatHistory;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesChatOlderHistoryPacket;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.GuiNewChat;

// Stops asking once the game's history is nearly full, since it then drops its oldest line for
// every new one.
final class ClientChatOlderHistory {
    static final long ANSWER_NANOS = 2500L * 1000000L;
    static final int CAPACITY_MARGIN = ChatHistory.MAX_OLDER_PER_REQUEST + 16;

    private static final Map<ConversationPage, Long> ASKED_BEFORE = new HashMap<ConversationPage, Long>();
    private static final Map<ConversationPage, Long> ASKED_AT = new HashMap<ConversationPage, Long>();
    private static final Set<ConversationPage> EXHAUSTED = new HashSet<ConversationPage>();

    private ClientChatOlderHistory() {}

    static synchronized boolean requestIfAtTop(Minecraft minecraft, ConversationPage view,
                                               List<ChatLine> lines, boolean atTop) {
        if (!atTop || minecraft == null || minecraft.ingameGUI == null
                || view == null || view.isNpc() || lines == null
                || lines.isEmpty()) {
            return false;
        }
        GuiNewChat chat = minecraft.ingameGUI.getChatGUI();
        List<ChatLine> held = ChatWindowLines.messageHistory(chat);
        if (held == null) {
            return false;
        }
        long oldest = oldestNamedIn(lines);
        Decision decision = decide(view, oldest, System.nanoTime(), held.size(),
                LostTalesChatHistoryHooks.capacity());
        if (decision != Decision.ASK) {
            return false;
        }
        String scope = view.isWhisper() ? ConversationPage.viewedConversation(view).id()
                : ClientChatContextHistory.scopeOf(ConversationPage.viewedConversation(view));
        if (!view.isWhisper()
                && view.getChannel().isScoped() == (scope.length() == 0)) {
            return false;
        }
        try {
            LostTalesNetworkHandler.CHANNEL.sendToServer(
                    new LostTalesChatOlderHistoryPacket(view.getChannel(), scope,
                            oldest));
        } catch (IllegalArgumentException refused) {
            EXHAUSTED.add(key(view));
            return false;
        }
        return true;
    }

    enum Decision { ASK, WAIT, DONE }

    static synchronized Decision decide(ConversationPage view, long oldestMessageId, long now,
                                        int heldLines, int capacity) {
        ConversationPage key = key(view);
        if (key == null || !ChatMessageIds.isServerId(oldestMessageId)
                || EXHAUSTED.contains(key)) {
            return Decision.DONE;
        }
        if (heldLines + CAPACITY_MARGIN > capacity) {
            return Decision.DONE;
        }
        Long asked = ASKED_BEFORE.get(key);
        Long at = ASKED_AT.get(key);
        if (asked != null && at != null) {
            if (asked.longValue() == oldestMessageId) {
                if (now - at.longValue() < ANSWER_NANOS) {
                    return Decision.WAIT;
                }
                EXHAUSTED.add(key);
                return Decision.DONE;
            }
            if (asked.longValue() < oldestMessageId) {
                ASKED_BEFORE.remove(key);
                ASKED_AT.remove(key);
            }
        }
        ASKED_BEFORE.put(key, Long.valueOf(oldestMessageId));
        ASKED_AT.put(key, Long.valueOf(now));
        return Decision.ASK;
    }

    static Integer anchorFor(Minecraft minecraft, ConversationPage page, long messageId) {
        if (minecraft == null || minecraft.ingameGUI == null || page == null
                || !ChatMessageIds.isServerId(messageId)) {
            return null;
        }
        List<ChatLine> held = ChatWindowLines.messageHistory(
                minecraft.ingameGUI.getChatGUI());
        if (held == null) {
            return null;
        }
        ConversationPage view = key(page);
        for (int index = held.size() - 1; index >= 0; index--) {
            ChatLine line = held.get(index);
            if (line == null) {
                continue;
            }
            ConversationPage filed = ClientChatChannelViews.pageOf(line.getChatLineID());
            if (filed == null || !view.equals(key(filed))) {
                continue;
            }
            long named = ClientChatMessageIds.messageIdOf(line.getChatLineID());
            if (!ChatMessageIds.isServerId(named)) {
                continue;
            }
            return named > messageId ? Integer.valueOf(line.getChatLineID()) : null;
        }
        return null;
    }

    static long oldestNamedIn(List<ChatLine> lines) {
        for (int index = lines.size() - 1; index >= 0; index--) {
            ChatLine line = lines.get(index);
            if (line == null || ChatWindowLines.isFiller(line)) {
                continue;
            }
            long named = ClientChatMessageIds.messageIdOf(line.getChatLineID());
            if (ChatMessageIds.isServerId(named)) {
                return named;
            }
        }
        return ChatMessageIds.NONE;
    }

    static synchronized boolean isExhausted(ConversationPage view) {
        ConversationPage key = key(view);
        return key == null || EXHAUSTED.contains(key);
    }

    static synchronized void clear() {
        ASKED_BEFORE.clear();
        ASKED_AT.clear();
        EXHAUSTED.clear();
    }

    private static ConversationPage key(ConversationPage page) {
        return page == null ? null : ConversationPage.viewedConversation(page);
    }
}
