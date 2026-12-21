package com.ninuna.losttales.chat;

import com.ninuna.losttales.util.LostTalesWords;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class ChatChannelSuggester {
    private ChatChannelSuggester() {}

    public static Query findQuery(String text, int cursor) {
        if (text == null || text.startsWith("/")) {
            return null;
        }
        int clamped = Math.max(0, Math.min(text.length(), cursor));
        int index = clamped - 1;
        while (index >= 0 && ChatMentions.isNameCharacter(text.charAt(index))) {
            index--;
        }
        if (index < 0 || text.charAt(index) != '#'
                || clamped - index - 1 > ChatCodeNames.MAX_LENGTH) {
            return null;
        }
        if (index > 0 && !Character.isWhitespace(text.charAt(index - 1))) {
            return null;
        }
        return new Query(index, text.substring(index + 1, clamped)
                .toLowerCase(Locale.ROOT));
    }

    public static List<ChatChannel> matches(String prefix,
                                            List<ChatChannel> channels,
                                            String factionScope, int limit,
                                            LostTalesWords words) {
        if (prefix == null || channels == null || limit <= 0) {
            return Collections.emptyList();
        }
        String query = prefix.toLowerCase(Locale.ROOT);
        List<ChatChannel> result = new ArrayList<ChatChannel>();
        for (ChatChannel channel : channels) {
            String word = channel == null ? null
                    : ChatCodeNames.of(channel, scopeFor(channel, factionScope));
            if (word == null || isPerConversation(channel)) {
                continue;
            }
            if (word.startsWith(query) || shownKey(words, channel).startsWith(query)) {
                result.add(channel);
                if (result.size() >= limit) {
                    break;
                }
            }
        }
        return result;
    }

    public static String token(ChatChannel channel, String factionScope) {
        String word = ChatCodeNames.of(channel, scopeFor(channel, factionScope));
        return word == null ? null : "#" + word;
    }

    public static final class Link {
        public final ChatChannel channel;
        public final String scope;
        public final int end;
        public final long messageId;

        Link(ChatChannel channel, String scope, int end, long messageId) {
            this.channel = channel;
            this.scope = scope;
            this.end = end;
            this.messageId = messageId;
        }
    }

    public static Link linkAt(String text, int hash) {
        if (text == null || hash < 0 || hash >= text.length()
                || text.charAt(hash) != '#') {
            return null;
        }
        int end = wordEnd(text, hash + 1);
        if (end <= hash + 1) {
            return null;
        }
        ChatCodeNames.Named named = ChatCodeNames.parse(
                text.substring(hash + 1, end));
        int linkEnd = messageIdEnd(text, end);
        if (named == null || (isPerConversation(named.channel) && linkEnd == end)) {
            return null;
        }
        return new Link(named.channel, named.scope, linkEnd,
                linkEnd > end ? Long.parseLong(text.substring(end + 1, linkEnd))
                        : ChatMessageIds.NONE);
    }

    private static boolean isPerConversation(ChatChannel channel) {
        return channel == ChatChannel.WHISPER || channel == ChatChannel.FELLOWSHIP;
    }

    public static String messageLink(ChatChannel channel, String scope,
                                     long messageId) {
        String word = ChatCodeNames.of(channel, scope);
        if (word == null || !ChatMessageIds.isServerId(messageId)) {
            return null;
        }
        return "#" + word + "/" + messageId;
    }

    public static int messageIdEnd(String text, int start) {
        if (start >= text.length() || text.charAt(start) != '/') {
            return start;
        }
        int end = start + 1;
        while (end < text.length() && end - start - 1 < 18
                && Character.isDigit(text.charAt(end))) {
            end++;
        }
        return end == start + 1 ? start : end;
    }

    public static int wordEnd(String text, int start) {
        int end = start;
        while (end < text.length() && ChatMentions.isNameCharacter(text.charAt(end))) {
            end++;
        }
        return end;
    }

    private static String scopeFor(ChatChannel channel, String factionScope) {
        return channel == ChatChannel.FACTION ? factionScope : "";
    }

    private static String shownKey(LostTalesWords words, ChatChannel channel) {
        return ChatNames.channel(words, channel).toLowerCase(Locale.ROOT)
                .replace(" ", "");
    }

    public static final class Query {
        public final int hashIndex;
        public final String prefix;

        Query(int hashIndex, String prefix) {
            this.hashIndex = hashIndex;
            this.prefix = prefix;
        }
    }
}
