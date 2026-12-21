package com.ninuna.losttales.chat.share;

// The opener and wire code are sent over the network, so don't change them.
public enum ChatShareKind {
    ITEM('i'),
    MARKER('m'),
    QUEST('q');

    public static final char TOKEN_CLOSE = ']';

    private final char code;
    private final String opener;

    ChatShareKind(char code) {
        this.code = code;
        this.opener = "[" + code + ":";
    }

    public char getCode() {
        return this.code;
    }

    public String getOpener() {
        return this.opener;
    }

    public static ChatShareKind fromCode(int code) {
        for (ChatShareKind kind : values()) {
            if (kind.code == code) {
                return kind;
            }
        }
        return null;
    }
}
