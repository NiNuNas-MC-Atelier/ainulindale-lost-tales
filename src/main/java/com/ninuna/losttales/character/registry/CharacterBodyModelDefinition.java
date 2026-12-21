package com.ninuna.losttales.character.registry;

public final class CharacterBodyModelDefinition {

    private final String id;
    private final CharacterSkinLayout layout;
    private final boolean chestVariant;
    private final boolean armsChoice;
    private final boolean vanillaArmPivots;

    CharacterBodyModelDefinition(String id, CharacterSkinLayout layout,
                                 boolean chestVariant, boolean armsChoice,
                                 boolean vanillaArmPivots) {
        if (id == null || id.length() == 0) {
            throw new IllegalArgumentException("body model id must not be blank");
        }
        if (layout == null) {
            throw new IllegalArgumentException("body model layout must not be null");
        }
        this.id = id;
        this.layout = layout;
        this.chestVariant = chestVariant;
        this.armsChoice = armsChoice;
        this.vanillaArmPivots = vanillaArmPivots;
    }

    public String getId() {
        return this.id;
    }

    public CharacterSkinLayout getLayout() {
        return this.layout;
    }

    public boolean hasChestVariant() {
        return this.chestVariant;
    }

    public boolean supportsArms() {
        return this.armsChoice;
    }

    public boolean hasVanillaArmPivots() {
        return this.vanillaArmPivots;
    }
}
