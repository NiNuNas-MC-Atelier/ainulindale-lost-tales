package com.ninuna.losttales.chat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class ChatNameSuggester {
    private static final int MAX_PREFIX_LENGTH = 32;

    private ChatNameSuggester() {}

    // The character before @ can't be a name character, so mail@host doesn't open a query.
    public static Query findQuery(String text, int cursor) {
        if (text == null || text.startsWith("/")) {
            return null;
        }
        int clamped = Math.max(0, Math.min(text.length(), cursor));
        int index = clamped - 1;
        while (index >= 0 && isPrefixCharacter(text.charAt(index))) {
            index--;
        }
        if (index < 0 || text.charAt(index) != '@'
                || clamped - index - 1 > MAX_PREFIX_LENGTH) {
            return null;
        }
        if (index > 0 && ChatMentions.isNameCharacter(text.charAt(index - 1))) {
            return null;
        }
        return new Query(index, text.substring(index + 1, clamped)
                .toLowerCase(Locale.ROOT));
    }

    public static List<ChatMentionCandidate> matches(
            String prefix, List<ChatMentionCandidate> candidates, int limit) {
        if (prefix == null || candidates == null || limit <= 0) {
            return Collections.emptyList();
        }
        String query = prefix.toLowerCase(Locale.ROOT);
        Set<String> seenKeys = new HashSet<String>();
        List<ChatMentionCandidate> result =
                new ArrayList<ChatMentionCandidate>();
        for (int index = 0; index < candidates.size(); index++) {
            ChatMentionCandidate candidate = candidates.get(index);
            if (candidate == null || !candidate.isUsable()
                    || !candidate.matches(query)
                    || !seenKeys.add(candidate.getKey())) {
                continue;
            }
            result.add(candidate);
            if (result.size() >= limit) {
                break;
            }
        }
        return result;
    }

    private static boolean isPrefixCharacter(char character) {
        return ChatMentions.isNameCharacter(character) || character == ' ';
    }

    public static final class Query {
        public final int atIndex;
        public final String prefix;

        Query(int atIndex, String prefix) {
            this.atIndex = atIndex;
            this.prefix = prefix;
        }
    }
}
