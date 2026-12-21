package com.ninuna.losttales.chat;

import com.ninuna.losttales.chat.share.ChatShareTokenParser;
import java.util.List;
import net.minecraft.util.ChatAllowedCharacters;

public final class ChatMessageValidator {
    public static final int MAX_CHARACTERS = 1024;
    private static final int MAX_TOKEN_LENGTH =
            3 + ChatShareTokenParser.MAX_NAME_LENGTH + 4;
    public static final int MAX_RAW_CHARACTERS = MAX_CHARACTERS
            + ChatShareTokenParser.MAX_TOKENS * MAX_TOKEN_LENGTH;
    public static final int MAX_UTF8_BYTES = MAX_RAW_CHARACTERS * 3;
    public static final int MAX_PARAGRAPHS = 8;
    public static final char PARAGRAPH_BREAK = '\n';

    private ChatMessageValidator() {}

    public static boolean isValid(String message) {
        if (message == null || message.length() == 0
                || message.length() > MAX_RAW_CHARACTERS
                || visibleLength(message) > MAX_CHARACTERS
                || !message.equals(message.trim())) {
            return false;
        }
        int breaks = 0;
        for (int index = 0; index < message.length(); index++) {
            char character = message.charAt(index);
            if (character == PARAGRAPH_BREAK) {
                char before = message.charAt(index - 1);
                char after = message.charAt(index + 1);
                if (++breaks >= MAX_PARAGRAPHS || before == ' '
                        || after == ' ' || after == PARAGRAPH_BREAK) {
                    return false;
                }
                continue;
            }
            if (character == '\u00a7' || isHiddenBreak(character)
                    || isDirectionMark(character)
                    || !ChatAllowedCharacters.isAllowedCharacter(character)) {
                return false;
            }
        }
        return true;
    }

    static boolean isHiddenBreak(char character) {
        return character == '\u0085' || character == '\u2028'
                || character == '\u2029';
    }

    public static boolean isDirectionMark(char character) {
        return character >= '\u202a' && character <= '\u202e'
                || character >= '\u2066' && character <= '\u2069';
    }

    public static String paragraphs(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder plain = new StringBuilder(text.length());
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            if (character == '\r' || isHiddenBreak(character)) {
                plain.append('\n');
            } else if (!isDirectionMark(character)) {
                plain.append(character);
            }
        }
        String[] lines = plain.toString().split("\n");
        StringBuilder kept = new StringBuilder(text.length());
        int count = 0;
        for (String line : lines) {
            String words = line.trim();
            if (words.length() == 0) {
                continue;
            }
            if (count > 0) {
                kept.append(count < MAX_PARAGRAPHS ? PARAGRAPH_BREAK : ' ');
            }
            kept.append(words);
            count++;
        }
        return kept.toString();
    }

    public static String oneLine(String message) {
        return message == null ? ""
                : message.replace(PARAGRAPH_BREAK, ' ');
    }

    // Escapes line breaks so a message can't fake a log line. The coremod sends the game's chat log
    // through here too.
    public static String logged(String message) {
        if (message == null) {
            return "";
        }
        StringBuilder written = new StringBuilder(message.length() + 8);
        for (int index = 0; index < message.length(); index++) {
            char character = message.charAt(index);
            if (character == '\\') {
                written.append("\\\\");
            } else if (character == '\n') {
                written.append("\\n");
            } else if (character == '\r') {
                written.append("\\r");
            } else if (isHiddenBreak(character)) {
                written.append(String.format(java.util.Locale.ROOT,
                        "\\u%04x", Integer.valueOf(character)));
            } else {
                written.append(character);
            }
        }
        return written.toString();
    }

    public static String cleaned(String raw) {
        String text = raw == null ? "" : raw;
        StringBuilder kept = new StringBuilder(text.length());
        boolean skipCode = false;
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            if (skipCode) {
                skipCode = false;
            } else if (character == '\u00a7') {
                skipCode = true;
            } else if (character == '\n' || character == '\r'
                    || isHiddenBreak(character)) {
                kept.append(' ');
            } else if (!isDirectionMark(character)
                    && ChatAllowedCharacters.isAllowedCharacter(character)) {
                kept.append(character);
            }
        }
        String words = kept.toString().trim();
        while (words.length() > 0 && !isValid(words)) {
            words = words.substring(0, words.length() - 1).trim();
        }
        return words;
    }


    public static int visibleLength(String message) {
        if (message == null) {
            return 0;
        }
        List<ChatShareTokenParser.Token> tokens =
                ChatShareTokenParser.parse(message);
        int length = message.length();
        for (int index = 0; index < tokens.size(); index++) {
            ChatShareTokenParser.Token token = tokens.get(index);
            length -= (token.end - token.start) - 1;
        }
        return length;
    }
}
