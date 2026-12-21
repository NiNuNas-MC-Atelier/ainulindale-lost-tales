package com.ninuna.losttales.character.physics;

import net.minecraft.entity.player.EntityPlayer;

public final class CharacterSpawnOriginHelper {

    private static final double PLAYER_EYE_FIELD = 0.12D;

    // Offset vanilla arrows and LOTR projectiles use.
    private static final double PROJECTILE_DOWN_OFFSET = 0.10D;

    // Offset vanilla item drops use.
    private static final double ITEM_DROP_DOWN_OFFSET = 0.30D;

    private CharacterSpawnOriginHelper() {}

    public static double getProjectileOriginY(
            EntityPlayer player, CharacterRaceDimensions dimensions) {
        if (player == null || dimensions == null) {
            return player == null ? 0.0D : player.posY;
        }
        return getFeetY(player)
                + dimensions.getProjectileEyeReferenceHeight(player.isSneaking())
                + PLAYER_EYE_FIELD
                - PROJECTILE_DOWN_OFFSET;
    }

    public static double getItemDropOriginY(
            EntityPlayer player, CharacterRaceDimensions dimensions) {
        if (player == null || dimensions == null) {
            return player == null ? 0.0D : player.posY;
        }
        return getFeetY(player)
                + dimensions.getItemDropEyeReferenceHeight(player.isSneaking())
                + PLAYER_EYE_FIELD
                - ITEM_DROP_DOWN_OFFSET;
    }

    public static double getFeetY(EntityPlayer player) {
        if (player == null) {
            return 0.0D;
        }
        if (player.boundingBox != null) {
            return player.boundingBox.minY;
        }
        return player.posY - (double)player.yOffset + (double)player.ySize;
    }
}
