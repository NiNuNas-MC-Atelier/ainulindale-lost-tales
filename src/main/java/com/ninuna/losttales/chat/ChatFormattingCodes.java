package com.ninuna.losttales.chat;

// Players can't send section signs. Minecraft kicks clients that do.
public final class ChatFormattingCodes {
    private static final char SECTION_SIGN = 167;

    private ChatFormattingCodes() {}

    public static String stripSectionCodes(String text) {
        if (text == null) {
            return "";
        }
        if (text.indexOf(SECTION_SIGN) < 0) {
            return text;
        }
        StringBuilder stripped = new StringBuilder(text.length());
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            if (character == SECTION_SIGN) {
                if (index + 1 < text.length() && isFormattingCode(text.charAt(index + 1))) {
                    index++;
                }
                continue;
            }
            stripped.append(character);
        }
        return stripped.toString();
    }

    private static boolean isFormattingCode(char character) {
        char lower = Character.toLowerCase(character);
        return (lower >= '0' && lower <= '9')
                || (lower >= 'a' && lower <= 'f')
                || (lower >= 'k' && lower <= 'o')
                || lower == 'r';
    }
}
