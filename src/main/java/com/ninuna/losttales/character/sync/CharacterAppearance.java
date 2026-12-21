package com.ninuna.losttales.character.sync;

import com.ninuna.losttales.character.cape.CharacterCapeCatalog;
import com.ninuna.losttales.character.model.CharacterRoster;
import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.character.registry.CharacterArmsRegistry;
import com.ninuna.losttales.character.registry.CharacterChestTypeRegistry;
import com.ninuna.losttales.character.registry.CharacterRaceRegistry;
import com.ninuna.losttales.character.registry.CharacterSkinRegistry;

import com.ninuna.losttales.util.LostTalesIdentifiers;
import java.util.UUID;

public final class CharacterAppearance {

    private final CharacterAppearanceKind kind;
    private final UUID playerId;
    private final UUID characterId;
    private final String accountName;
    private final String characterName;
    private final String raceId;
    private final String bodyTypeId;
    private final String skinId;
    private final String armsId;
    private final String chestTypeId;
    private final boolean showMinecraftCape;
    private final String cosmeticCapeId;
    private final String factionId;
    private final int age;

    public CharacterAppearance(UUID playerId, String raceId,
                               String bodyTypeId, String skinId, String armsId,
                               String chestTypeId) {
        this(playerId, "", "", raceId, bodyTypeId, skinId,
                RoleplayCharacter.DEFAULT_SHOW_MINECRAFT_CAPE,
                RoleplayCharacter.DEFAULT_COSMETIC_CAPE_ID,
                "", 0, armsId, chestTypeId);
    }

    public static CharacterAppearance preview(UUID playerId, String raceId,
                                              String bodyTypeId, String skinId,
                                              String armsId, String chestTypeId,
                                              boolean showMinecraftCape,
                                              String cosmeticCapeId) {
        return new CharacterAppearance(playerId, "", "", raceId, bodyTypeId, skinId,
                showMinecraftCape, cosmeticCapeId, "", 0, armsId, chestTypeId);
    }

    public CharacterAppearance(UUID playerId, String accountName,
                               String characterName,
                               String raceId, String bodyTypeId, String skinId,
                               boolean showMinecraftCape, String cosmeticCapeId,
                               String factionId, int age, String armsId,
                               String chestTypeId) {
        this(CharacterAppearanceKind.CHARACTER, playerId, accountName,
                characterName, raceId, bodyTypeId, skinId, showMinecraftCape,
                cosmeticCapeId, factionId, age, armsId, chestTypeId);
    }

    public CharacterAppearance(CharacterAppearanceKind kind, UUID playerId,
                               String accountName, String characterName,
                               String raceId, String bodyTypeId, String skinId,
                               boolean showMinecraftCape, String cosmeticCapeId,
                               String factionId, int age, String armsId,
                               String chestTypeId) {
        this(kind, playerId, null, accountName, characterName, raceId, bodyTypeId,
                skinId, showMinecraftCape, cosmeticCapeId, factionId, age,
                armsId, chestTypeId);
    }

    public CharacterAppearance(CharacterAppearanceKind kind, UUID playerId,
                               UUID characterId,
                               String accountName, String characterName,
                               String raceId, String bodyTypeId, String skinId,
                               boolean showMinecraftCape, String cosmeticCapeId,
                               String factionId, int age, String armsId,
                               String chestTypeId) {
        if (playerId == null) {
            throw new IllegalArgumentException("playerId must not be null");
        }
        this.playerId = playerId;
        this.characterId = kind == CharacterAppearanceKind.CHARACTER
                ? characterId : null;
        this.accountName = normalizeName(accountName);
        this.characterName = normalizeName(characterName);
        this.raceId = LostTalesIdentifiers.normalize(raceId);
        this.bodyTypeId = LostTalesIdentifiers.normalize(bodyTypeId);
        this.skinId = LostTalesIdentifiers.normalize(skinId);
        this.armsId = CharacterArmsRegistry.contains(armsId)
                ? LostTalesIdentifiers.normalize(armsId)
                : CharacterArmsRegistry.defaultFor(this.bodyTypeId);
        this.chestTypeId = CharacterChestTypeRegistry.contains(chestTypeId)
                ? LostTalesIdentifiers.normalize(chestTypeId)
                : CharacterChestTypeRegistry.defaultFor(this.bodyTypeId);
        this.showMinecraftCape = showMinecraftCape;
        this.cosmeticCapeId = cosmeticCapeId == null ? "" : cosmeticCapeId;
        this.factionId = factionId == null ? "" : factionId.trim();
        this.age = Math.max(0, age);
        this.kind = kind == null || this.raceId.isEmpty()
                ? CharacterAppearanceKind.NONE : kind;
    }

    public static CharacterAppearance forAccount(UUID playerId, String accountName,
                                                 String armsId) {
        return new CharacterAppearance(CharacterAppearanceKind.ACCOUNT, playerId,
                accountName, "", CharacterRaceRegistry.HUMAN, "",
                CharacterSkinRegistry.ACCOUNT_SKIN_ID, false,
                CharacterCapeCatalog.NONE_ID, "", 0,
                CharacterArmsRegistry.normalizeOrBroad(armsId),
                CharacterChestTypeRegistry.NONE);
    }

    public static CharacterAppearance fromRoster(UUID playerId, String accountName,
                                                 CharacterRoster roster,
                                                 String accountArmsId) {
        RoleplayCharacter active = roster == null ? null : roster.getActiveCharacter();
        return active == null
                ? forAccount(playerId, accountName, accountArmsId)
                : new CharacterAppearance(
                        CharacterAppearanceKind.CHARACTER,
                        playerId,
                        active.getCharacterId(),
                        accountName,
                        active.getName(),
                        active.getRaceId(),
                        active.getBodyTypeId(),
                        active.getSkinId(),
                        active.isMinecraftCapeVisible(),
                        active.getCosmeticCapeId(),
                        active.getFactionId(),
                        active.getAge(),
                        active.getArmsId(),
                        active.getChestTypeId());
    }

    public static CharacterAppearance removed(UUID playerId) {
        return new CharacterAppearance(CharacterAppearanceKind.NONE, playerId,
                "", "", "", "", "",
                RoleplayCharacter.DEFAULT_SHOW_MINECRAFT_CAPE,
                RoleplayCharacter.DEFAULT_COSMETIC_CAPE_ID,
                "", 0, "", "");
    }

    public CharacterAppearanceKind getKind() {
        return this.kind;
    }

    public UUID getPlayerId() {
        return this.playerId;
    }

    public String getAccountName() {
        return this.accountName;
    }

    public String getCharacterName() {
        return this.characterName;
    }

    public String getRaceId() {
        return this.raceId;
    }

    public String getBodyTypeId() {
        return this.bodyTypeId;
    }

    public String getSkinId() {
        return this.skinId;
    }

    public String getArmsId() {
        return this.armsId;
    }

    public String getChestTypeId() {
        return this.chestTypeId;
    }

    public boolean isMinecraftCapeVisible() {
        return this.showMinecraftCape;
    }

    public String getCosmeticCapeId() {
        return this.cosmeticCapeId;
    }

    public String getFactionId() {
        return this.factionId;
    }

    public int getAge() {
        return this.age;
    }


    public boolean isPresent() {
        return this.kind != CharacterAppearanceKind.NONE;
    }

    public boolean hasCharacter() {
        return this.kind == CharacterAppearanceKind.CHARACTER;
    }

    public UUID getCharacterId() {
        return this.characterId;
    }

    public boolean isAccount() {
        return this.kind == CharacterAppearanceKind.ACCOUNT;
    }

    private static String normalizeName(String value) {
        String name = value == null ? "" : value.trim();
        return name.length() > 64 ? name.substring(0, 64) : name;
    }


    public boolean sameAs(CharacterAppearance other) {
        return other != null
                && this.kind == other.kind
                && same(this.playerId, other.playerId)
                && same(this.characterId, other.characterId)
                && same(this.accountName, other.accountName)
                && same(this.characterName, other.characterName)
                && same(this.raceId, other.raceId)
                && same(this.bodyTypeId, other.bodyTypeId)
                && same(this.skinId, other.skinId)
                && same(this.armsId, other.armsId)
                && same(this.chestTypeId, other.chestTypeId)
                && this.showMinecraftCape == other.showMinecraftCape
                && same(this.cosmeticCapeId, other.cosmeticCapeId)
                && same(this.factionId, other.factionId)
                && this.age == other.age;
    }

    private static boolean same(Object a, Object b) {
        return a == null ? b == null : a.equals(b);
    }
}
