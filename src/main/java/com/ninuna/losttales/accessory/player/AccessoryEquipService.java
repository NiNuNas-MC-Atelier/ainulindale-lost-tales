package com.ninuna.losttales.accessory.player;

import com.ninuna.losttales.accessory.AccessoryCompatibilityRegistry;
import com.ninuna.losttales.accessory.AccessorySlotType;
import com.ninuna.losttales.accessory.effect.AccessoryEffectService;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;

public final class AccessoryEquipService {

    private AccessoryEquipService() {}

    // Changes the hotbar directly. Otherwise creative mode puts the stack back and dupes the ring.
    public static boolean trySwapHeldRing(
            EntityPlayer player, ItemStack heldStack) {
        if (!(player instanceof EntityPlayerMP)
                || player.worldObj == null || player.worldObj.isRemote
                || player.inventory == null || heldStack == null
                || heldStack.stackSize != 1
                || heldStack.getItem() == null
                || player.inventory.currentItem < 0
                || player.inventory.currentItem >= 9
                || player.inventory.getCurrentItem() != heldStack) {
            return false;
        }

        AccessoryPlayerData data = AccessoryPlayerData.getOrCreate(player);
        AccessoryInventory accessory = data == null
                ? null : data.getInventory();
        if (accessory == null || !accessory.isItemValidForSlot(
                AccessoryInventory.RING_SLOT, heldStack)) {
            return false;
        }

        ItemStack previous = accessory.getStackInSlot(
                AccessoryInventory.RING_SLOT);
        if (previous == heldStack || previous != null
                && (previous.stackSize != 1
                || !AccessoryCompatibilityRegistry.server()
                .isCompatible(AccessorySlotType.RING, previous))) {
            return false;
        }

        ItemStack equipped = heldStack.copy();
        equipped.stackSize = 1;
        accessory.setInventorySlotContents(
                AccessoryInventory.RING_SLOT, equipped);
        if (accessory.getStackInSlot(
                AccessoryInventory.RING_SLOT) != equipped) {
            return false;
        }

        player.inventory.setInventorySlotContents(
                player.inventory.currentItem, previous);
        player.inventory.markDirty();
        player.inventoryContainer.detectAndSendChanges();
        if (player.openContainer != null
                && player.openContainer != player.inventoryContainer) {
            player.openContainer.detectAndSendChanges();
        }
        ((EntityPlayerMP)player).sendContainerToPlayer(
                player.inventoryContainer);
        AccessoryInventorySyncManager.send(player);
        AccessoryEffectService.reconcile(player);
        return true;
    }
}
