package com.ninuna.losttales.accessory.player;

import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.core.LostTalesClassTransformer;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;

// Called by the coremod from EntityPlayer.onDeath and EntityPlayerMP.onDeath, inside Forge's drop
// capture.
public final class AccessoryDeathHooks {

    private AccessoryDeathHooks() {}

    public static boolean serverDropLanded() {
        // Loading the class here lets the coremod patch it.
        Class<?> serverPlayer = EntityPlayerMP.class;
        return serverPlayer != null && Boolean.getBoolean(
                LostTalesClassTransformer.ACCESSORY_SERVER_DEATH_ACTIVE_PROPERTY);
    }

    public static void captureAccessoryDrop(EntityPlayer player) {
        if (player == null || player.worldObj == null || player.worldObj.isRemote
                || !player.captureDrops
                || !LostTalesConfig.ringDropsAtDeath
                || player.worldObj.getGameRules().getGameRuleBooleanValue(
                "keepInventory")) {
            return;
        }
        AccessoryPlayerData data = AccessoryPlayerData.get(player);
        AccessoryInventory inventory = data == null ? null : data.getInventory();
        if (inventory == null) {
            return;
        }
        ItemStack removed = inventory.decrStackSize(
                AccessoryInventory.RING_SLOT, 1);
        if (removed == null) {
            return;
        }
        int capturedBefore = player.capturedDrops == null
                ? 0 : player.capturedDrops.size();
        try {
            EntityItem drop = player.func_146097_a(removed, true, false);
            if (drop == null) {
                inventory.restoreValidated(removed);
            }
        } catch (RuntimeException exception) {
            // Keeps the ring if it can't be dropped, so it's never lost.
            if (player.capturedDrops == null
                    || player.capturedDrops.size() <= capturedBefore) {
                inventory.restoreValidated(removed);
            }
            throw exception;
        }
    }
}
