package com.ninuna.losttales.client.render.player;

import com.ninuna.losttales.character.registry.CharacterBodyModelRegistry;

enum PlayerBodyShape {

    PLAYER(0, false, false, false, false,
            0.0F, 0.0F, 0.0F, Float.NaN, 5.0F, 0.0F),
    HUMAN(16, false, false, false, false,
            0.0F, 0.0F, 0.0F, Float.NaN, 5.0F, 0.0F),
    ELF(16, true, false, false, false,
            0.0F, 0.0F, 0.0F, Float.NaN, 5.0F, 0.0F),
    DWARF(12, false, true, false, false,
            0.0F, 0.0F, 0.0F, Float.NaN, 5.0F, 0.0F),
    HOBBIT(12, false, false, true, false,
            4.0F, 4.8F, 4.8F, Float.NaN, 5.0F, 4.8F),
    ORC(0, false, false, false, true,
            0.0F, 0.0F, 0.0F, Float.NaN, 5.0F, 0.0F);

    static final float DWARF_WIDTH_SCALE = 1.25F;
    static final float HOBBIT_VERTICAL_SCALE = 10.0F / 12.0F;
    static final float DWARF_ARM_SHIFT = 1.0F;
    static final float DWARF_LEG_SHIFT = 0.25F;

    private final int lotrHeadwearHeight;
    private final boolean elfEars;
    private final boolean dwarfProportions;
    private final boolean hobbitProportions;
    private final boolean orcFeatures;
    private final float headDrop;
    private final float bodyPivotY;
    private final float armDrop;
    private final float armPivotOverride;
    private final float armReach;
    private final float legDrop;

    PlayerBodyShape(int lotrHeadwearHeight, boolean elfEars, boolean dwarfProportions,
                    boolean hobbitProportions, boolean orcFeatures,
                    float headDrop, float bodyPivotY, float armDrop,
                    float armPivotOverride, float armReach, float legDrop) {
        this.lotrHeadwearHeight = lotrHeadwearHeight;
        this.elfEars = elfEars;
        this.dwarfProportions = dwarfProportions;
        this.hobbitProportions = hobbitProportions;
        this.orcFeatures = orcFeatures;
        this.headDrop = headDrop;
        this.bodyPivotY = bodyPivotY;
        this.armDrop = armDrop;
        this.armPivotOverride = armPivotOverride;
        this.armReach = armReach;
        this.legDrop = legDrop;
    }

    int getLotrHeadwearHeight() {
        return this.lotrHeadwearHeight;
    }

    boolean hasElfEars() {
        return this.elfEars;
    }

    boolean hasDwarfProportions() {
        return this.dwarfProportions;
    }

    boolean hasHobbitProportions() {
        return this.hobbitProportions;
    }

    boolean hasOrcFeatures() {
        return this.orcFeatures;
    }

    boolean hasOwnPivots() {
        return this.headDrop != 0.0F || this.bodyPivotY != 0.0F || this.armDrop != 0.0F
                || !Float.isNaN(this.armPivotOverride) || this.armReach != 5.0F
                || this.legDrop != 0.0F;
    }

    float getHeadDrop() {
        return this.headDrop;
    }

    float getBodyPivotY() {
        return this.bodyPivotY;
    }

    float armPivotY(float bipedArmPivotY) {
        return Float.isNaN(this.armPivotOverride)
                ? bipedArmPivotY + this.armDrop : this.armPivotOverride;
    }

    // Shoulder pivot distance from the torso centre. Vanilla uses 5.
    float getArmReach() {
        return this.armReach;
    }

    float getLegDrop() {
        return this.legDrop;
    }

    // Never a reason to stop drawing, since the plain biped is the fallback.
    static PlayerBodyShape forModelIdOrDefault(String modelId) {
        PlayerBodyShape shape = forModelId(modelId);
        return shape == null ? PLAYER : shape;
    }

    static PlayerBodyShape forModelId(String modelId) {
        if (CharacterBodyModelRegistry.LOSTTALES_PLAYER.equals(modelId)) {
            return PLAYER;
        }
        if (CharacterBodyModelRegistry.LOTR_HUMAN.equals(modelId)) {
            return HUMAN;
        }
        if (CharacterBodyModelRegistry.LOTR_ELF.equals(modelId)) {
            return ELF;
        }
        if (CharacterBodyModelRegistry.LOTR_DWARF.equals(modelId)) {
            return DWARF;
        }
        if (CharacterBodyModelRegistry.LOTR_HOBBIT.equals(modelId)) {
            return HOBBIT;
        }
        if (CharacterBodyModelRegistry.LOTR_ORC.equals(modelId)
                || CharacterBodyModelRegistry.LOTR_URUK.equals(modelId)) {
            return ORC;
        }
        return null;
    }
}
