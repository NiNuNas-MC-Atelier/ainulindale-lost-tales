package com.ninuna.losttales.client.chat;

enum ChatLineMark {
    SAID('>'),
    COMMAND('/'),
    ACTION('*');

    final char symbol;
    final String separator;

    ChatLineMark(char symbol) {
        this.symbol = symbol;
        this.separator = symbol + " ";
    }

    static ChatLineMark of(char symbol) {
        for (ChatLineMark mark : values()) {
            if (mark.symbol == symbol) {
                return mark;
            }
        }
        return SAID;
    }

    static boolean isMark(String text) {
        String trimmed = text == null ? "" : text.trim();
        return trimmed.length() == 1 && of(trimmed.charAt(0)).symbol == trimmed.charAt(0);
    }
}
