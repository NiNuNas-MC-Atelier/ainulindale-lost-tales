package com.ninuna.losttales.chat.emoji;

import com.ninuna.losttales.chat.share.ChatShareTokenParser;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ChatEmoticonConverter {
    private static final Map<String, ChatEmoji> BY_EMOTICON =
            new LinkedHashMap<String, ChatEmoji>();

    static {
        map(ChatEmoji.CUTESY, ":3");
        map(ChatEmoji.SLIGHT_SMILE, ":)", ":-)");
        map(ChatEmoji.FROWNING, ":(", ":-(");
        map(ChatEmoji.SMILE, ":D", ":-D");
        map(ChatEmoji.STUCK_OUT_TONGUE_CLOSED_EYES,
                ":P", ":-P", ":p", ":-p");
        map(ChatEmoji.LAUGHING, "xD", "XD");
        map(ChatEmoji.OPEN_MOUTH, ":O", ":-O", ":o", ":-o");
        map(ChatEmoji.SMILING_FACE_WITH_TEAR, ":')", ":'-)");
        map(ChatEmoji.SOB, ":'(", ":'-(");
        map(ChatEmoji.FEARFUL, "D:");
        map(ChatEmoji.HEART, "<3");
        map(ChatEmoji.BROKEN_HEART, "</3");
        map(ChatEmoji.KISSING_CLOSED_EYES, ":*", ":-*");
    }

    private static void map(ChatEmoji emoji, String... emoticons) {
        for (String emoticon : emoticons) {
            if (BY_EMOTICON.put(emoticon, emoji) != null) {
                throw new IllegalStateException(
                        "duplicate emoticon: " + emoticon);
            }
        }
    }

    private ChatEmoticonConverter() {}

    public static String convert(String message) {
        if (message == null || message.length() == 0
                || message.startsWith("/")) {
            return message == null ? "" : message;
        }
        List<ChatShareTokenParser.Token> shares =
                ChatShareTokenParser.parse(message);
        StringBuilder result = null;
        int index = 0;
        int length = message.length();
        while (index < length) {
            int start = index;
            while (index < length
                    && !Character.isWhitespace(message.charAt(index))) {
                index++;
            }
            if (index > start) {
                ChatEmoji emoji = insideShareToken(shares, start, index)
                        ? null
                        : BY_EMOTICON.get(message.substring(start, index));
                if (emoji != null && result == null) {
                    result = new StringBuilder(length + 16);
                    result.append(message, 0, start);
                }
                if (result != null) {
                    if (emoji != null) {
                        result.append(emoji.getShortcode());
                    } else {
                        result.append(message, start, index);
                    }
                }
            }
            int whitespaceStart = index;
            while (index < length
                    && Character.isWhitespace(message.charAt(index))) {
                index++;
            }
            if (result != null && index > whitespaceStart) {
                result.append(message, whitespaceStart, index);
            }
        }
        return result == null ? message : result.toString();
    }

    private static boolean insideShareToken(
            List<ChatShareTokenParser.Token> shares, int start, int end) {
        for (int index = 0; index < shares.size(); index++) {
            ChatShareTokenParser.Token token = shares.get(index);
            if (start < token.end && end > token.start) {
                return true;
            }
        }
        return false;
    }
}
