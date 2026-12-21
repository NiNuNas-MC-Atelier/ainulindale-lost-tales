package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatSpeechRange;
import com.ninuna.losttales.config.LostTalesConfig;
import java.util.HashMap;
import java.util.Map;

final class ChatSpeechRanges {
    private static final Map<String, ChatSpeechRange> PICKED =
            new HashMap<String, ChatSpeechRange>();

    private ChatSpeechRanges() {}

    private static String keyOf(ConversationPage copy) {
        ConversationPage row = ConversationPage.row(copy);
        return row == null ? null : row.id();
    }

    static boolean hasRange(ConversationPage copy) {
        return copy != null && !copy.isNpc() && !copy.isWhisper()
                && ChatSpeechRange.appliesTo(copy.getChannel());
    }

    static ChatSpeechRange settingRange() {
        return ChatSpeechRange.of(LostTalesConfig.chatSpeechRange,
                ChatSpeechRange.TALK);
    }

    static synchronized ChatSpeechRange of(ConversationPage copy) {
        if (!hasRange(copy)) {
            return ChatSpeechRange.TALK;
        }
        String key = keyOf(copy);
        ChatSpeechRange picked = key == null ? null : PICKED.get(key);
        return picked != null ? picked : settingRange();
    }

    static ChatSpeechRange forLine(ConversationPage copy, ChatChannel channel) {
        return ChatSpeechRange.forChannel(channel, of(copy));
    }

    static synchronized ChatSpeechRange step(ConversationPage copy,
                                             boolean back) {
        if (!hasRange(copy)) {
            return ChatSpeechRange.TALK;
        }
        ChatSpeechRange now = of(copy);
        ChatSpeechRange next = back ? now.previous() : now.next();
        String key = keyOf(copy);
        if (key != null) {
            PICKED.put(key, next);
        }
        return next;
    }

    static synchronized void inherit(ConversationPage source,
                                     ConversationPage copy) {
        String from = keyOf(source);
        String to = keyOf(copy);
        ChatSpeechRange picked = from == null ? null : PICKED.get(from);
        if (to != null && picked != null) {
            PICKED.put(to, picked);
        }
    }

    static synchronized void forget(ConversationPage copy) {
        String key = keyOf(copy);
        if (key != null) {
            PICKED.remove(key);
        }
    }

    static synchronized void clear() {
        PICKED.clear();
    }
}
