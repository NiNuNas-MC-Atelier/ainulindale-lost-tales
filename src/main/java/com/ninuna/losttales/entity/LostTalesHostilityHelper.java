package com.ninuna.losttales.entity;

import com.ninuna.losttales.entity.combat.LostTalesCombatEngagement;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

public final class LostTalesHostilityHelper {
    private LostTalesHostilityHelper() {}

    public static LostTalesCombatEngagement getDirectEngagement(EntityLivingBase living, EntityPlayer player) {
        if (living == null || player == null || living == player || !living.isEntityAlive()) {
            return LostTalesCombatEngagement.NONE;
        }
        if (living instanceof EntityLiving && ((EntityLiving) living).getAttackTarget() == player) {
            return LostTalesCombatEngagement.TARGETING;
        }
        return LostTalesCombatEngagement.NONE;
    }
}
