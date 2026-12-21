package com.ninuna.losttales.character.lore;

import com.ninuna.losttales.character.model.CharacterProfile;

public final class LoreCharacterDefinition {

    public static final int DEFAULT_AGE = 18;
    public static final int MAX_DESCRIPTION_LENGTH = 512;
    public static final int MAX_ID_LENGTH = 128;
    public static final int MAX_NAME_LENGTH = 64;
    public static final int MAX_NAME_BYTES = 128;

    private final String id;
    private final String name;
    private final String description;
    private final int age;
    private final Appearance appearance;
    private final String factionId;
    private final CharacterProfile profile;

    public LoreCharacterDefinition(String id, String name,
                                   String description, int age,
                                   Appearance appearance, String factionId,
                                   CharacterProfile profile) {
        this.id = id == null ? "" : id;
        this.name = name == null ? "" : name;
        this.description = description == null ? "" : description;
        this.age = age;
        this.appearance = appearance;
        this.factionId = factionId == null ? "" : factionId;
        this.profile = profile == null ? CharacterProfile.EMPTY : profile;
    }

    public String getId() {
        return this.id;
    }

    public String getName() {
        return this.name;
    }

    public String getDescription() {
        return this.description;
    }

    public int getAge() {
        return this.age;
    }

    public boolean hasAppearance() {
        return this.appearance != null;
    }

    public Appearance getAppearance() {
        return this.appearance;
    }

    public String getFactionId() {
        return this.factionId;
    }

    public CharacterProfile getProfile() {
        return this.profile;
    }

    public static final class Appearance {
        private final String raceId;
        private final String bodyTypeId;
        private final String skinId;

        public Appearance(String raceId, String bodyTypeId, String skinId) {
            this.raceId = raceId == null ? "" : raceId;
            this.bodyTypeId = bodyTypeId == null ? "" : bodyTypeId;
            this.skinId = skinId == null ? "" : skinId;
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
    }
}
