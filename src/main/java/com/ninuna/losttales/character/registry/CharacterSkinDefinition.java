package com.ninuna.losttales.character.registry;

import com.ninuna.losttales.util.LostTalesIdentifiers;

// LOTR skins are only referenced by id, so no LOTR assets are copied.
public final class CharacterSkinDefinition {

    private final String id;
    private final String raceId;
    private final String bodyTypeId;
    private final String displayGroupId;
    private final String displayGroupName;
    private final int variantIndex;
    private final String textureLocation;
    private final String modelId;
    private final CharacterSkinLayout layout;
    private final boolean accountSkin;

    CharacterSkinDefinition(String id, String raceId, String bodyTypeId,
                            String displayGroupId, String displayGroupName,
                            int variantIndex, String textureLocation, String modelId,
                            CharacterSkinLayout layout, boolean accountSkin) {
        if (isBlank(id) || isBlank(raceId) || isBlank(displayGroupId)
                || isBlank(textureLocation) || isBlank(modelId)
                || layout == null || variantIndex < 0) {
            throw new IllegalArgumentException("character skin fields must be valid");
        }
        this.id = id;
        this.raceId = raceId;
        this.bodyTypeId = bodyTypeId == null ? "" : bodyTypeId;
        this.displayGroupId = displayGroupId;
        this.displayGroupName = displayGroupName == null ? "" : displayGroupName;
        this.variantIndex = variantIndex;
        this.textureLocation = textureLocation;
        this.modelId = modelId;
        this.layout = layout;
        this.accountSkin = accountSkin;
    }

    public String getId() {
        return this.id;
    }

    public String getRaceId() {
        return this.raceId;
    }

    public String getDisplayGroupId() {
        return this.displayGroupId;
    }

    public String getDisplayGroupName() {
        return this.displayGroupName;
    }

    public int getVariantIndex() {
        return this.variantIndex;
    }

    public String getTextureLocation() {
        return this.textureLocation;
    }

    public String getModelId() {
        return this.modelId;
    }

    public CharacterSkinLayout getLayout() {
        return this.layout;
    }

    public boolean isAccountSkin() {
        return this.accountSkin;
    }

    public boolean isCompatibleWith(String raceId, String bodyTypeId) {
        if (!this.raceId.equals(LostTalesIdentifiers.normalize(raceId))) {
            return false;
        }
        return this.bodyTypeId.length() == 0
                || this.bodyTypeId.equals(CharacterBodyTypeRegistry.appearanceBodyType(bodyTypeId));
    }

    private static boolean isBlank(String value) {
        return value == null || value.length() == 0;
    }
}
