package com.ninuna.losttales.chat;

public final class ChatStatusLine {
    public static final int MAX_CHARACTERS = 48;
    public static final int MAX_BYTES = MAX_CHARACTERS * 3;

    private ChatStatusLine() {}

    public static String clean(String line) {
        if (line == null) {
            return "";
        }
        StringBuilder kept = new StringBuilder(Math.min(line.length(),
                MAX_CHARACTERS));
        boolean space = false;
        for (int index = 0; index < line.length(); index++) {
            char character = line.charAt(index);
            if (character == '§') {
                index++;
                continue;
            }
            if (Character.isWhitespace(character)
                    || Character.isSpaceChar(character)) {
                space = kept.length() > 0;
                continue;
            }
            if (Character.isISOControl(character)
                    || ChatMessageValidator.isDirectionMark(character)) {
                continue;
            }
            if (space) {
                kept.append(' ');
                space = false;
            }
            kept.append(character);
        }
        if (kept.length() > MAX_CHARACTERS) {
            int end = MAX_CHARACTERS;
            if (Character.isHighSurrogate(kept.charAt(end - 1))) {
                end--;
            }
            kept.setLength(end);
        }
        return kept.toString().trim();
    }
}
