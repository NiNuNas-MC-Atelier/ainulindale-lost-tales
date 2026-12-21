package com.ninuna.losttales.character.physics;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

// Lines up F3+B hitboxes with the real player box.
public final class CharacterDebugHitboxHook {

    private CharacterDebugHitboxHook() {}

    public static double resolveRenderY(Entity entity, double interpolatedRenderY) {
        if (!(entity instanceof EntityPlayer) || entity.boundingBox == null) {
            return interpolatedRenderY;
        }
        return interpolatedRenderY + entity.boundingBox.minY - entity.posY;
    }
}
