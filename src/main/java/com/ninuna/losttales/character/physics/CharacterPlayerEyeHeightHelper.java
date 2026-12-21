package com.ninuna.losttales.character.physics;

import net.minecraft.entity.player.EntityPlayer;

public final class CharacterPlayerEyeHeightHelper {

    private static final float MINIMUM_ABSOLUTE_EYE_HEIGHT = 0.1F;

    private CharacterPlayerEyeHeightHelper() {}

    // eyeHeight is added to posY and the feet are at posY - yOffset + ySize, so this holds the
    // offset from posY to the eyes.
    public static void apply(
            EntityPlayer player,
            CharacterRaceDimensions dimensions,
            boolean hasRace) {
        if (player == null) {
            return;
        }
        if (!hasRace || dimensions == null || player.isPlayerSleeping()) {
            restoreVanilla(player);
            return;
        }

        float absoluteEyeHeight = dimensions.getEyeHeight(player.isSneaking());
        player.eyeHeight = toPlayerEyeHeightField(player, absoluteEyeHeight);
    }

    public static void restoreVanilla(EntityPlayer player) {
        if (player != null) {
            player.eyeHeight = player.getDefaultEyeHeight();
        }
    }

    static float toPlayerEyeHeightField(
            EntityPlayer player, float absoluteEyeHeight) {
        return toPlayerEyeHeightField(
                absoluteEyeHeight, player.yOffset, player.ySize);
    }

    static float toPlayerEyeHeightField(
            float absoluteEyeHeight, float yOffset, float ySize) {
        float safeAbsolute = Math.max(
                MINIMUM_ABSOLUTE_EYE_HEIGHT, absoluteEyeHeight);
        return safeAbsolute - yOffset + ySize;
    }
}
