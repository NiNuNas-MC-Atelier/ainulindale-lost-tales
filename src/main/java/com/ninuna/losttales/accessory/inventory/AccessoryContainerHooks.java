package com.ninuna.losttales.accessory.inventory;

import com.ninuna.losttales.accessory.player.AccessoryInventory;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.ContainerPlayer;
import net.minecraft.inventory.Slot;

import java.util.List;

// Called from the coremod's container hooks.
public final class AccessoryContainerHooks {

    private AccessoryContainerHooks() {}

    // Replaces vanilla's container in the player's constructor. If this fails, the coremod uses
    // vanilla's.
    public static ContainerPlayer playerContainer(InventoryPlayer inventory,
                                                  boolean localWorld,
                                                  EntityPlayer player) {
        return new LostTalesContainerPlayer(inventory, localWorld, player);
    }

    // Keeps creative pick-block on vanilla's hotbar slots 36-44.
    public static int resolveVanillaInventorySlotCount(List slots) {
        if (slots != null && slots.size()
                == LostTalesContainerPlayer.TOTAL_SLOT_COUNT) {
            Object value = slots.get(
                    LostTalesContainerPlayer.ACCESSORY_SLOT_INDEX);
            if (value instanceof Slot
                    && ((Slot)value).inventory instanceof AccessoryInventory) {
                return LostTalesContainerPlayer.VANILLA_SLOT_COUNT;
            }
        }
        return slots == null ? 0 : slots.size();
    }
}
