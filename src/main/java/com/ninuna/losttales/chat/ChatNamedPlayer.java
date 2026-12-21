package com.ninuna.losttales.chat;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class ChatNamedPlayer {
    public static final int MAX_PER_LINE = 8;
    public static final int MAX_ACCOUNT_BYTES = 64;
    public static final int MAX_IDENTITY_BYTES = 256;
    public static final int MAX_SKIN_ID_BYTES = 128;

    private final UUID playerId;
    private final String account;
    private final UUID characterId;
    private final String identityName;
    private final String skinId;

    public ChatNamedPlayer(UUID playerId, String account, UUID characterId,
                           String identityName, String skinId) {
        this.playerId = playerId;
        this.account = account == null ? "" : account.trim();
        this.characterId = characterId;
        String identity = identityName == null ? "" : identityName.trim();
        this.identityName = identity.length() == 0 ? this.account : identity;
        this.skinId = characterId == null || skinId == null ? ""
                : skinId.trim();
    }

    public static ChatNamedPlayer account(UUID playerId, String account) {
        return new ChatNamedPlayer(playerId, account, null, account, "");
    }

    public UUID getPlayerId() {
        return this.playerId;
    }

    public String getAccount() {
        return this.account;
    }

    public UUID getCharacterId() {
        return this.characterId;
    }

    public String getIdentityName() {
        return this.identityName;
    }

    public String getSkinId() {
        return this.skinId;
    }

    public boolean isValid() {
        return this.account.length() > 0;
    }

    public static ChatNamedPlayer find(List<ChatNamedPlayer> named,
                                       String name) {
        if (named == null || name == null) {
            return null;
        }
        String wanted = name.trim().toLowerCase(Locale.ROOT);
        if (wanted.length() == 0) {
            return null;
        }
        for (int index = 0; index < named.size(); index++) {
            ChatNamedPlayer entry = named.get(index);
            if (entry != null && (entry.account.toLowerCase(Locale.ROOT)
                    .equals(wanted) || entry.identityName
                    .toLowerCase(Locale.ROOT).equals(wanted))) {
                return entry;
            }
        }
        return null;
    }

    public static boolean names(String text, String account) {
        if (text == null || account == null || account.length() == 0) {
            return false;
        }
        String haystack = text.toLowerCase(Locale.ROOT);
        String needle = account.toLowerCase(Locale.ROOT);
        int from = 0;
        while (true) {
            int at = haystack.indexOf(needle, from);
            if (at < 0) {
                return false;
            }
            int end = at + needle.length();
            boolean startsClean = at == 0
                    || !ChatMentions.isNameCharacter(haystack.charAt(at - 1));
            boolean endsClean = end >= haystack.length()
                    || !ChatMentions.isNameCharacter(haystack.charAt(end));
            if (startsClean && endsClean) {
                return true;
            }
            from = at + 1;
        }
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof ChatNamedPlayer)) {
            return false;
        }
        ChatNamedPlayer that = (ChatNamedPlayer)other;
        return same(this.playerId, that.playerId)
                && this.account.equals(that.account)
                && same(this.characterId, that.characterId)
                && this.identityName.equals(that.identityName)
                && this.skinId.equals(that.skinId);
    }

    private static boolean same(UUID one, UUID other) {
        return one == null ? other == null : one.equals(other);
    }

    @Override
    public int hashCode() {
        int hash = this.playerId == null ? 0 : this.playerId.hashCode();
        hash = hash * 31 + this.account.hashCode();
        hash = hash * 31 + (this.characterId == null ? 0
                : this.characterId.hashCode());
        hash = hash * 31 + this.identityName.hashCode();
        return hash * 31 + this.skinId.hashCode();
    }

    @Override
    public String toString() {
        return this.account + " as " + this.identityName;
    }
}
