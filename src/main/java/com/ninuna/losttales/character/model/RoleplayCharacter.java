package com.ninuna.losttales.character.model;

import com.ninuna.losttales.character.cape.CharacterCapeCatalog;
import com.ninuna.losttales.character.registry.CharacterBody;
import com.ninuna.losttales.character.registry.CharacterArmsRegistry;
import com.ninuna.losttales.character.registry.CharacterChestTypeRegistry;
import com.ninuna.losttales.character.registry.CharacterRaceDefinition;
import com.ninuna.losttales.character.registry.CharacterRaceRegistry;

import com.ninuna.losttales.util.LostTalesIdentifiers;
import java.util.Locale;
import java.util.UUID;

public class RoleplayCharacter {

    public static final int CURRENT_DATA_VERSION = 11;
    public static final boolean DEFAULT_SHOW_MINECRAFT_CAPE = true;
    public static final String DEFAULT_COSMETIC_CAPE_ID = CharacterCapeCatalog.NONE_ID;
    public static final int MAX_LOTR_TITLE_LENGTH = 64;

    private final UUID characterId;
    private final UUID ownerId;
    private final int slotIndex;
    private final String name;
    private final String raceId;
    private final String bodyTypeId;
    private final String skinId;
    private final String armsId;
    private final String chestTypeId;
    private final CharacterProfile profile;
    private final int age;
    private final String startingFactionId;
    private final String startingWaypointId;
    private final boolean unconventionalSettings;
    private final long creationTimestamp;

    private boolean showMinecraftCape;
    private String cosmeticCapeId;
    private CharacterBody body;
    private String pledgedFactionId;
    private long factionSince;
    private String lotrTitle;

    public static Builder builder(UUID characterId, UUID ownerId) {
        return new Builder(characterId, ownerId);
    }

    public static Builder builder(RoleplayCharacter source) {
        if (source == null) {
            throw new IllegalArgumentException("source must not be null");
        }
        return new Builder(source.characterId, source.ownerId)
                .slot(source.slotIndex).name(source.name).race(source.raceId)
                .bodyType(source.bodyTypeId).skin(source.skinId).age(source.age)
                .startingFaction(source.startingFactionId)
                .pledgedFaction(source.pledgedFactionId)
                .factionSince(source.factionSince)
                .lotrTitle(source.lotrTitle)
                .createdAt(source.creationTimestamp)
                .minecraftCapeVisible(source.showMinecraftCape)
                .cosmeticCape(source.cosmeticCapeId)
                .body(source.body)
                .startingWaypoint(source.startingWaypointId)
                .unconventionalSettings(source.unconventionalSettings)
                .profile(source.profile)
                .arms(source.armsId)
                .chestType(source.chestTypeId);
    }

    private RoleplayCharacter(Builder builder) {
        this.characterId = builder.characterId;
        this.ownerId = builder.ownerId;
        this.slotIndex = builder.slotIndex;
        this.name = builder.name;
        this.raceId = builder.raceId;
        this.bodyTypeId = builder.bodyTypeId;
        this.skinId = builder.skinId;
        this.armsId = CharacterArmsRegistry.contains(builder.armsId)
                ? LostTalesIdentifiers.normalize(builder.armsId)
                : CharacterArmsRegistry.defaultFor(builder.bodyTypeId);
        this.chestTypeId = CharacterChestTypeRegistry.contains(builder.chestTypeId)
                ? LostTalesIdentifiers.normalize(builder.chestTypeId)
                : CharacterChestTypeRegistry.defaultFor(builder.bodyTypeId);
        this.profile = builder.profile;
        this.age = builder.age;
        this.startingFactionId = builder.startingFactionId;
        this.startingWaypointId = builder.startingWaypointId;
        this.unconventionalSettings = builder.unconventionalSettings;
        this.pledgedFactionId = normalizeFactionId(builder.pledgedFactionId);
        this.creationTimestamp = Math.max(0L, builder.creationTimestamp);
        this.factionSince = Math.max(builder.factionSince,
                this.creationTimestamp);
        this.lotrTitle = normalizeTitle(builder.lotrTitle);
        this.showMinecraftCape = builder.showMinecraftCape;
        this.cosmeticCapeId = builder.cosmeticCapeId;
        this.body = builder.body != null ? builder.body : bodyOf(builder.raceId);
    }

    private static CharacterBody bodyOf(String raceId) {
        CharacterRaceDefinition race = CharacterRaceRegistry.get(raceId);
        return race == null ? CharacterBody.HUMAN : race.getBody();
    }

    public static final class Builder {
        private final UUID characterId;
        private UUID ownerId;
        private int slotIndex;
        private String name = "";
        private String raceId = "";
        private String bodyTypeId = "";
        private String skinId = "";
        private int age;
        private String startingFactionId = "";
        private String pledgedFactionId = "";
        private long creationTimestamp;
        private long factionSince;
        private String lotrTitle = "";
        private boolean showMinecraftCape = DEFAULT_SHOW_MINECRAFT_CAPE;
        private String cosmeticCapeId = DEFAULT_COSMETIC_CAPE_ID;
        private CharacterBody body;
        private String startingWaypointId = "";
        private boolean unconventionalSettings;
        private CharacterProfile profile = CharacterProfile.EMPTY;
        private String armsId;
        private String chestTypeId;

        private Builder(UUID characterId, UUID ownerId) {
            if (characterId == null) {
                throw new IllegalArgumentException("characterId must not be null");
            }
            if (ownerId == null) {
                throw new IllegalArgumentException("ownerId must not be null");
            }
            this.characterId = characterId;
            this.ownerId = ownerId;
        }

        public Builder owner(UUID ownerId) {
            if (ownerId == null) {
                throw new IllegalArgumentException("ownerId must not be null");
            }
            this.ownerId = ownerId;
            return this;
        }

        public Builder slot(int slotIndex) {
            this.slotIndex = slotIndex;
            return this;
        }

        public Builder name(String name) {
            this.name = name == null ? "" : name;
            return this;
        }

        public Builder race(String raceId) {
            this.raceId = raceId == null ? "" : raceId;
            return this;
        }

        public Builder bodyType(String bodyTypeId) {
            this.bodyTypeId = bodyTypeId == null ? "" : bodyTypeId;
            return this;
        }

        public Builder skin(String skinId) {
            this.skinId = skinId == null ? "" : skinId;
            return this;
        }

        public Builder age(int age) {
            this.age = age;
            return this;
        }

        public Builder startingFaction(String startingFactionId) {
            this.startingFactionId = startingFactionId == null
                    ? "" : startingFactionId;
            return this;
        }

        public Builder pledgedFaction(String pledgedFactionId) {
            this.pledgedFactionId = pledgedFactionId == null
                    ? "" : pledgedFactionId;
            return this;
        }

        public Builder factionSince(long factionSince) {
            this.factionSince = factionSince;
            return this;
        }

        public Builder lotrTitle(String lotrTitle) {
            this.lotrTitle = lotrTitle == null ? "" : lotrTitle;
            return this;
        }

        public Builder createdAt(long creationTimestamp) {
            this.creationTimestamp = creationTimestamp;
            return this;
        }

        public Builder minecraftCapeVisible(boolean showMinecraftCape) {
            this.showMinecraftCape = showMinecraftCape;
            return this;
        }

        public Builder cosmeticCape(String cosmeticCapeId) {
            this.cosmeticCapeId = cosmeticCapeId == null ? "" : cosmeticCapeId;
            return this;
        }

        public Builder body(CharacterBody body) {
            this.body = body;
            return this;
        }

        public Builder startingWaypoint(String startingWaypointId) {
            this.startingWaypointId = startingWaypointId == null
                    ? "" : startingWaypointId;
            return this;
        }

        public Builder unconventionalSettings(boolean unconventionalSettings) {
            this.unconventionalSettings = unconventionalSettings;
            return this;
        }

        public Builder profile(CharacterProfile profile) {
            this.profile = profile == null ? CharacterProfile.EMPTY : profile;
            return this;
        }

        public Builder arms(String armsId) {
            this.armsId = armsId;
            return this;
        }

        public Builder chestType(String chestTypeId) {
            this.chestTypeId = chestTypeId;
            return this;
        }

        public RoleplayCharacter build() {
            return new RoleplayCharacter(this);
        }
    }

    public UUID getCharacterId() {
        return this.characterId;
    }

    public UUID getOwnerId() {
        return this.ownerId;
    }

    public int getSlotIndex() {
        return this.slotIndex;
    }

    public String getName() {
        return this.name;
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

    public CharacterProfile getProfile() {
        return this.profile;
    }

    public int getAge() {
        return this.age;
    }

    public String getStartingFactionId() {
        return this.startingFactionId;
    }

    public String getPledgedFactionId() {
        return this.pledgedFactionId;
    }

    public String getFactionId() {
        return factionOf(this.pledgedFactionId, this.startingFactionId);
    }

    public static String factionOf(String pledgedFactionId,
                                   String startingFactionId) {
        String pledged = normalizeFactionId(pledgedFactionId);
        if (pledged.length() > 0) {
            return pledged;
        }
        return startingFactionId == null ? "" : startingFactionId;
    }

    public boolean setPledgedFactionId(String pledgedFactionId, long now) {
        String normalized = normalizeFactionId(pledgedFactionId);
        if (normalized.equals(this.pledgedFactionId)) {
            return false;
        }
        String before = getFactionId();
        this.pledgedFactionId = normalized;
        if (!before.equals(getFactionId())) {
            this.factionSince = Math.max(this.creationTimestamp, now);
        }
        return true;
    }

    public long getFactionSince() {
        return this.factionSince;
    }

    private static String normalizeFactionId(String factionId) {
        return factionId == null ? ""
                : factionId.trim().toLowerCase(Locale.ROOT);
    }

    public String getLotrTitle() {
        return this.lotrTitle;
    }

    public boolean setLotrTitle(String lotrTitle) {
        String normalized = normalizeTitle(lotrTitle);
        if (normalized.equals(this.lotrTitle)) {
            return false;
        }
        this.lotrTitle = normalized;
        return true;
    }

    public static String normalizeTitle(String title) {
        if (title == null) {
            return "";
        }
        StringBuilder kept = new StringBuilder(title.length());
        for (int index = 0; index < title.length(); index++) {
            char c = title.charAt(index);
            if (c == '\u00a7') {
                index++;
            } else if (!Character.isISOControl(c)) {
                kept.append(c);
            }
        }
        String trimmed = kept.toString().trim();
        return trimmed.length() > MAX_LOTR_TITLE_LENGTH
                ? trimmed.substring(0, MAX_LOTR_TITLE_LENGTH).trim() : trimmed;
    }

    public String getStartingWaypointId() {
        return this.startingWaypointId;
    }

    public boolean hasUnconventionalSettings() {
        return this.unconventionalSettings;
    }

    public boolean isMinecraftCapeVisible() {
        return this.showMinecraftCape;
    }

    public String getCosmeticCapeId() {
        return this.cosmeticCapeId;
    }

    public boolean setCapeSettings(boolean showMinecraftCape, String cosmeticCapeId) {
        String capeId = cosmeticCapeId == null ? "" : cosmeticCapeId;
        boolean changed = this.showMinecraftCape != showMinecraftCape
                || !this.cosmeticCapeId.equals(capeId);
        this.showMinecraftCape = showMinecraftCape;
        this.cosmeticCapeId = capeId;
        return changed;
    }

    public CharacterBody getBody() {
        return this.body;
    }

    public boolean rememberBody(CharacterBody body) {
        if (body == null || body == this.body) {
            return false;
        }
        this.body = body;
        return true;
    }

    public long getCreationTimestamp() {
        return this.creationTimestamp;
    }
}
