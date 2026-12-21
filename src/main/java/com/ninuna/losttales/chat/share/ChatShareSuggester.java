package com.ninuna.losttales.chat.share;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class ChatShareSuggester {
    private ChatShareSuggester() {}

    public static Query findQuery(String text, int cursor) {
        if (text == null || text.startsWith("/")) {
            return null;
        }
        int clamped = Math.max(0, Math.min(text.length(), cursor));
        int open = -1;
        ChatShareKind kind = null;
        for (ChatShareKind candidate : ChatShareKind.values()) {
            int found = text.lastIndexOf(candidate.getOpener(), clamped);
            if (found > open) {
                open = found;
                kind = candidate;
            }
        }
        if (kind == null || open + kind.getOpener().length() > clamped) {
            return null;
        }
        String prefix = text.substring(
                open + kind.getOpener().length(), clamped);
        if (prefix.indexOf(ChatShareKind.TOKEN_CLOSE) >= 0
                || prefix.length() > ChatShareTokenParser.MAX_NAME_LENGTH) {
            return null;
        }
        return new Query(kind, open, prefix.toLowerCase(Locale.ROOT));
    }

    public static List<Integer> matches(String prefix, List<String> labels,
                                        int limit) {
        if (prefix == null || labels == null || limit <= 0) {
            return Collections.emptyList();
        }
        String query = ChatShareTokenParser.normalizeName(prefix);
        List<Integer> result = new ArrayList<Integer>();
        List<Integer> contained = new ArrayList<Integer>();
        for (int index = 0; index < labels.size(); index++) {
            String label = ChatShareTokenParser.normalizeName(
                    labels.get(index));
            if (label.length() == 0) {
                continue;
            }
            if (label.startsWith(query)) {
                result.add(Integer.valueOf(index));
            } else if (query.length() > 0 && label.contains(query)) {
                contained.add(Integer.valueOf(index));
            }
        }
        result.addAll(contained);
        return result.size() > limit
                ? new ArrayList<Integer>(result.subList(0, limit)) : result;
    }

    public static final class Query {
        public final ChatShareKind kind;
        public final int openIndex;
        public final String prefix;

        Query(ChatShareKind kind, int openIndex, String prefix) {
            this.kind = kind;
            this.openIndex = openIndex;
            this.prefix = prefix;
        }
    }
}
