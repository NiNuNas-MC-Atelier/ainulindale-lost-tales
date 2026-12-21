package com.ninuna.losttales.chat.emoji;

import com.ninuna.losttales.chat.share.ChatShareTokenParser;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class ChatEmojiSuggester {
    private ChatEmojiSuggester() {}

    public static Query findQuery(String text, int cursor) {
        if (text == null || text.startsWith("/")) {
            return null;
        }
        int clamped = Math.max(0, Math.min(text.length(), cursor));
        int index = clamped - 1;
        while (index >= 0 && isPrefixCharacter(text.charAt(index))) {
            index--;
        }
        if (index < 0 || text.charAt(index) != ':'
                || opensItemToken(text, index)) {
            return null;
        }
        int prefixLength = clamped - index - 1;
        if (prefixLength < 1 || prefixLength > ChatEmoji.longestName()
                || closesShortcode(text, index)) {
            return null;
        }
        return new Query(index, text.substring(index + 1, clamped)
                .toLowerCase(Locale.ROOT));
    }

    // A colon that closes a finished shortcode doesn't start a new query, otherwise completing
    // would break the emoji.
    private static boolean closesShortcode(String text, int colonIndex) {
        int index = colonIndex - 1;
        while (index >= 0 && isPrefixCharacter(text.charAt(index))) {
            index--;
        }
        return index >= 0 && index < colonIndex - 1
                && text.charAt(index) == ':'
                && ChatEmoji.fromName(text.substring(index + 1, colonIndex)
                        .toLowerCase(Locale.ROOT)) != null;
    }

    private static boolean opensItemToken(String text, int colonIndex) {
        return ChatShareTokenParser.opensShareToken(text, colonIndex);
    }

    public static List<ChatEmoji> matches(String prefix, int limit) {
        if (prefix == null || prefix.length() == 0 || limit <= 0) {
            return Collections.emptyList();
        }
        String query = prefix.toLowerCase(Locale.ROOT);
        List<ChatEmoji> result = new ArrayList<ChatEmoji>();
        for (ChatEmoji emoji : ChatEmoji.values()) {
            if (matchesPrefix(emoji, query)) {
                result.add(emoji);
                if (result.size() >= limit) {
                    break;
                }
            }
        }
        return result;
    }

    private static boolean matchesPrefix(ChatEmoji emoji, String query) {
        if (emoji.getName().startsWith(query)) {
            return true;
        }
        List<String> aliases = emoji.getAliases();
        for (int index = 0; index < aliases.size(); index++) {
            if (aliases.get(index).startsWith(query)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isPrefixCharacter(char character) {
        return (character >= 'a' && character <= 'z')
                || (character >= 'A' && character <= 'Z')
                || (character >= '0' && character <= '9')
                || character == '_';
    }

    public static final class Query {
        public final int colonIndex;
        public final String prefix;

        Query(int colonIndex, String prefix) {
            this.colonIndex = colonIndex;
            this.prefix = prefix;
        }
    }
}
