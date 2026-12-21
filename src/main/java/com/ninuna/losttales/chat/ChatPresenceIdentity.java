package com.ninuna.losttales.chat;

import java.util.UUID;

public final class ChatPresenceIdentity {
    public static final ChatPresenceIdentity ACCOUNT =
            new ChatPresenceIdentity(null);
    private static final String ACCOUNT_TEXT = "account";

    private final UUID characterId;

    private ChatPresenceIdentity(UUID characterId) {
        this.characterId = characterId;
    }

    public static ChatPresenceIdentity character(UUID characterId) {
        return characterId == null ? ACCOUNT
                : new ChatPresenceIdentity(characterId);
    }

    public boolean isAccount() {
        return this.characterId == null;
    }

    public UUID getCharacterId() {
        return this.characterId;
    }

    public String toText() {
        return this.characterId == null ? ACCOUNT_TEXT
                : this.characterId.toString();
    }

    public static ChatPresenceIdentity fromText(String text) {
        if (ACCOUNT_TEXT.equals(text)) {
            return ACCOUNT;
        }
        try {
            return text == null || text.length() != 36 ? null
                    : character(UUID.fromString(text));
        } catch (IllegalArgumentException notAnId) {
            return null;
        }
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ChatPresenceIdentity)) {
            return false;
        }
        UUID theirs = ((ChatPresenceIdentity)other).characterId;
        return this.characterId == null ? theirs == null
                : this.characterId.equals(theirs);
    }

    @Override
    public int hashCode() {
        return this.characterId == null ? 0 : this.characterId.hashCode();
    }

    @Override
    public String toString() {
        return toText();
    }
}
