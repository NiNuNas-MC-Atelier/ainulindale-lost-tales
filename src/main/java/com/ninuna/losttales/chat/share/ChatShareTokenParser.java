package com.ninuna.losttales.chat.share;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class ChatShareTokenParser {
    // 1.7.10 refuses client payloads over 32767 bytes, so a message can't carry more than this.
    public static final int MAX_TOKENS = 32;
    // The anvil caps item names at 35. Marker names can be longer.
    public static final int MAX_NAME_LENGTH = 64;
    public static final int MAX_ORDINAL = 99;
    private static final char ORDINAL_SEPARATOR = '#';
    private static final char FORMATTING_ESCAPE = 167;

    private ChatShareTokenParser() {}

    public static List<Token> parse(String message) {
        if (message == null || message.indexOf('[') < 0) {
            return Collections.emptyList();
        }
        List<Token> tokens = new ArrayList<Token>(MAX_TOKENS);
        int index = 0;
        while (tokens.size() < MAX_TOKENS) {
            int start = -1;
            ChatShareKind kind = null;
            for (ChatShareKind candidate : ChatShareKind.values()) {
                int found = message.indexOf(candidate.getOpener(), index);
                if (found >= 0 && (start < 0 || found < start)) {
                    start = found;
                    kind = candidate;
                }
            }
            if (start < 0) {
                break;
            }
            int end = message.indexOf(ChatShareKind.TOKEN_CLOSE, start);
            if (end < 0) {
                break;
            }
            Token token = parseBody(message, kind, start, end);
            if (token == null) {
                index = start + kind.getOpener().length();
                continue;
            }
            tokens.add(token);
            index = end + 1;
        }
        return tokens;
    }

    private static Token parseBody(String message, ChatShareKind kind,
                                   int start, int end) {
        String body = message.substring(
                start + kind.getOpener().length(), end).trim();
        if (body.indexOf('[') >= 0) {
            return null;
        }
        int ordinal = 1;
        int separator = body.lastIndexOf(ORDINAL_SEPARATOR);
        if (separator >= 0) {
            String digits = body.substring(separator + 1).trim();
            if (digits.length() > 0 && isDigits(digits)) {
                if (digits.length() > 2) {
                    return null;
                }
                ordinal = Integer.parseInt(digits);
                body = body.substring(0, separator);
            }
        }
        String name = body.trim();
        if (name.length() == 0 || name.length() > MAX_NAME_LENGTH
                || ordinal < 1 || ordinal > MAX_ORDINAL) {
            return null;
        }
        return new Token(kind, start, end + 1, name, ordinal);
    }

    public static boolean opensShareToken(String text, int colonIndex) {
        if (text == null) {
            return false;
        }
        for (ChatShareKind kind : ChatShareKind.values()) {
            int openStart = colonIndex + 1 - kind.getOpener().length();
            if (openStart >= 0
                    && text.startsWith(kind.getOpener(), openStart)) {
                return true;
            }
        }
        return false;
    }

    public static String buildToken(ChatShareKind kind, String name,
                                    int ordinal) {
        String safeName = name == null ? "" : name.trim();
        String suffix = ordinal > 1
                ? String.valueOf(ORDINAL_SEPARATOR) + ordinal : "";
        return kind.getOpener() + safeName + suffix
                + ChatShareKind.TOKEN_CLOSE;
    }

    public static String normalizeName(String displayName) {
        if (displayName == null) {
            return "";
        }
        StringBuilder result = new StringBuilder(displayName.length());
        boolean pendingSpace = false;
        for (int index = 0; index < displayName.length(); index++) {
            char character = displayName.charAt(index);
            if (character == FORMATTING_ESCAPE) {
                index++;
                continue;
            }
            if (Character.isWhitespace(character)) {
                pendingSpace = result.length() > 0;
                continue;
            }
            if (pendingSpace) {
                result.append(' ');
                pendingSpace = false;
            }
            result.append(character);
        }
        return result.toString().toLowerCase(Locale.ROOT);
    }

    public static String plainName(String displayName) {
        if (displayName == null) {
            return "";
        }
        StringBuilder result = new StringBuilder(displayName.length());
        for (int index = 0; index < displayName.length(); index++) {
            char character = displayName.charAt(index);
            if (character == FORMATTING_ESCAPE) {
                index++;
                continue;
            }
            result.append(character);
        }
        return result.toString().trim();
    }

    private static boolean isDigits(String value) {
        for (int index = 0; index < value.length(); index++) {
            if (value.charAt(index) < '0' || value.charAt(index) > '9') {
                return false;
            }
        }
        return true;
    }

    public static final class Token {
        public final ChatShareKind kind;
        public final int start;
        public final int end;
        public final String name;
        public final int ordinal;

        Token(ChatShareKind kind, int start, int end, String name,
              int ordinal) {
            this.kind = kind;
            this.start = start;
            this.end = end;
            this.name = name;
            this.ordinal = ordinal;
        }

        public String normalizedName() {
            return normalizeName(this.name);
        }
    }
}
