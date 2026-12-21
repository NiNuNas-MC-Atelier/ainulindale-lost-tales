package com.ninuna.losttales.character.physics;

import com.ninuna.losttales.character.registry.CharacterRaceDefinition;
import com.ninuna.losttales.character.registry.CharacterRaceRegistry;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

public final class CharacterCameraHook {

    private static final float MINIMUM_EYE_HEIGHT = 0.1F;

    private CharacterCameraHook() {}

    // 1.7.10's EntityRenderer uses a hard-coded player height for the camera. This replaces only
    // that part.
    public static float resolveCameraOffset(
            EntityLivingBase viewEntity, float vanillaOffset) {
        if (!(viewEntity instanceof EntityPlayer)) {
            return vanillaOffset;
        }
        EntityPlayer player = (EntityPlayer)viewEntity;
        String raceId = CharacterRaceEntityData.getRaceId(player);
        if (player.isPlayerSleeping() || raceId.length() == 0) {
            return vanillaOffset;
        }

        float fallback = Math.max(MINIMUM_EYE_HEIGHT,
                player.yOffset - vanillaOffset);
        CharacterRaceDefinition definition = CharacterRaceRegistry.get(raceId);
        float desiredEyeHeight;
        if (definition != null) {
            desiredEyeHeight = player.isSneaking()
                    ? definition.getSneakingEyeHeight()
                    : definition.getStandingEyeHeight();
        } else {
            desiredEyeHeight = player.isSneaking()
                    ? CharacterRaceEntityData.getSneakingEyeHeight(
                    player, fallback)
                    : CharacterRaceEntityData.getStandingEyeHeight(
                    player, fallback);
        }
        desiredEyeHeight = Math.max(MINIMUM_EYE_HEIGHT, desiredEyeHeight);
        return player.yOffset - desiredEyeHeight;
    }
}
