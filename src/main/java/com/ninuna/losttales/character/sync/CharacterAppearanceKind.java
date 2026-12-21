package com.ninuna.losttales.character.sync;

public enum CharacterAppearanceKind {
    NONE(0),
    CHARACTER(1),
    ACCOUNT(2);

    private final int code;

    CharacterAppearanceKind(int code) {
        this.code = code;
    }

    public int getCode() {
        return this.code;
    }

    public static CharacterAppearanceKind fromCode(int code) {
        for (CharacterAppearanceKind kind : values()) {
            if (kind.code == code) {
                return kind;
            }
        }
        return null;
    }
}
