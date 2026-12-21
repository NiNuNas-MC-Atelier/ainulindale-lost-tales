package com.ninuna.losttales.character.identity;

import com.ninuna.losttales.character.model.CharacterRoster;
import com.ninuna.losttales.character.model.RoleplayCharacter;

import java.util.UUID;

// Character ids are random UUIDs, so they never clash with account ids.
public final class PlayableIdentity {

    private final UUID ownerId;
    private final UUID characterId;

    private PlayableIdentity(UUID ownerId, UUID characterId) {
        if (ownerId == null) {
            throw new IllegalArgumentException("ownerId must not be null");
        }
        this.ownerId = ownerId;
        this.characterId = characterId;
    }

    public static PlayableIdentity account(UUID ownerId) {
        return new PlayableIdentity(ownerId, null);
    }

    public static PlayableIdentity character(UUID ownerId, UUID characterId) {
        if (characterId == null) {
            throw new IllegalArgumentException("characterId must not be null");
        }
        return new PlayableIdentity(ownerId, characterId);
    }

    public static PlayableIdentity of(UUID ownerId, UUID activeCharacterIdOrNull) {
        return new PlayableIdentity(ownerId, activeCharacterIdOrNull);
    }

    public static PlayableIdentity fromRoster(CharacterRoster roster) {
        if (roster == null) {
            throw new IllegalArgumentException("roster must not be null");
        }
        return new PlayableIdentity(roster.getOwnerId(), roster.getActiveCharacterId());
    }

    public static UUID gameplayId(UUID characterIdOrNull, UUID ownerIdOrNull) {
        return characterIdOrNull != null ? characterIdOrNull : ownerIdOrNull;
    }

    public static String displayName(RoleplayCharacter character,
                                     String accountName) {
        if (character != null && character.getName() != null
                && character.getName().trim().length() > 0) {
            return character.getName().trim();
        }
        return accountName == null ? "" : accountName.trim();
    }

    public static String formatDisplayName(String displayName, String accountName,
                                           String characterName) {
        if (characterName == null || characterName.length() == 0) {
            return displayName;
        }
        int at = displayName == null || accountName == null
                || accountName.length() == 0 ? -1 : displayName.indexOf(accountName);
        return at < 0 ? characterName
                : displayName.substring(0, at) + characterName
                        + displayName.substring(at + accountName.length());
    }

    public UUID getOwnerId() {
        return this.ownerId;
    }

    public UUID getCharacterId() {
        return this.characterId;
    }

    public UUID getGameplayId() {
        return gameplayId(this.characterId, this.ownerId);
    }

    public boolean isAccount() {
        return this.characterId == null;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof PlayableIdentity)) {
            return false;
        }
        PlayableIdentity that = (PlayableIdentity) other;
        return this.ownerId.equals(that.ownerId)
                && (this.characterId == null ? that.characterId == null
                        : this.characterId.equals(that.characterId));
    }

    @Override
    public int hashCode() {
        return this.ownerId.hashCode() * 31
                + (this.characterId == null ? 0 : this.characterId.hashCode());
    }

    @Override
    public String toString() {
        return this.characterId == null
                ? "account:" + this.ownerId : "character:" + this.characterId;
    }
}
