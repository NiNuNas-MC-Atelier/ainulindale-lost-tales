package com.ninuna.losttales.chat.emoji;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ChatEmojiParser {
    private ChatEmojiParser() {}

    public static List<Segment> split(String message) {
        if (message == null || message.length() == 0
                || message.indexOf(':') < 0) {
            return Collections.singletonList(Segment.text(
                    message == null ? "" : message));
        }
        List<Segment> segments = new ArrayList<Segment>();
        int literalStart = 0;
        int index = 0;
        int length = message.length();
        while (index < length) {
            if (message.charAt(index) != ':') {
                index++;
                continue;
            }
            int nameEnd = scanName(message, index + 1);
            ChatEmoji emoji = nameEnd > index + 1 && nameEnd < length
                    && message.charAt(nameEnd) == ':'
                    ? ChatEmoji.fromName(
                            message.substring(index + 1, nameEnd))
                    : null;
            if (emoji == null) {
                index++;
                continue;
            }
            if (literalStart < index) {
                segments.add(Segment.text(
                        message.substring(literalStart, index)));
            }
            segments.add(Segment.emoji(emoji));
            index = nameEnd + 1;
            literalStart = index;
        }
        if (literalStart < length) {
            segments.add(Segment.text(message.substring(literalStart)));
        }
        if (segments.isEmpty()) {
            segments.add(Segment.text(message));
        }
        return segments;
    }

    public static String normalizeAliases(String message) {
        if (message == null || message.indexOf(':') < 0) {
            return message == null ? "" : message;
        }
        StringBuilder result = null;
        int literalStart = 0;
        int index = 0;
        int length = message.length();
        while (index < length) {
            if (message.charAt(index) != ':') {
                index++;
                continue;
            }
            int nameEnd = scanName(message, index + 1);
            ChatEmoji emoji = nameEnd > index + 1 && nameEnd < length
                    && message.charAt(nameEnd) == ':'
                    ? ChatEmoji.fromInputName(
                            message.substring(index + 1, nameEnd))
                    : null;
            if (emoji == null) {
                index++;
                continue;
            }
            if (result == null) {
                result = new StringBuilder(length);
            }
            result.append(message, literalStart, index);
            result.append(emoji.getShortcode());
            index = nameEnd + 1;
            literalStart = index;
        }
        if (result == null) {
            return message;
        }
        result.append(message, literalStart, length);
        return result.toString();
    }

    private static int scanName(String message, int start) {
        int limit = Math.min(message.length(),
                start + ChatEmoji.longestName());
        int index = start;
        while (index < limit && isNameCharacter(message.charAt(index))) {
            index++;
        }
        return index;
    }

    private static boolean isNameCharacter(char character) {
        return (character >= 'a' && character <= 'z')
                || (character >= '0' && character <= '9')
                || character == '_';
    }

    public static final class Segment {
        private final String literalText;
        private final ChatEmoji emoji;

        private Segment(String literalText, ChatEmoji emoji) {
            this.literalText = literalText;
            this.emoji = emoji;
        }

        static Segment text(String literalText) {
            return new Segment(literalText, null);
        }

        static Segment emoji(ChatEmoji emoji) {
            return new Segment(null, emoji);
        }

        public boolean isEmoji() {
            return this.emoji != null;
        }

        public ChatEmoji getEmoji() {
            return this.emoji;
        }

        public String getText() {
            return this.literalText == null ? "" : this.literalText;
        }
    }
}
