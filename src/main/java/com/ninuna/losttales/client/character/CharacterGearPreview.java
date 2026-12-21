package com.ninuna.losttales.client.character;

import com.ninuna.losttales.character.sync.CharacterGear;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;

public final class CharacterGearPreview {

    private static Object owner;
    private static CharacterGear worn;

    private CharacterGearPreview() {}

    public static synchronized void set(Object screen, CharacterGear gear) {
        if (screen == null) {
            return;
        }
        owner = gear == null ? null : screen;
        worn = gear;
    }

    public static synchronized void clear(Object screen) {
        if (owner == screen) {
            owner = null;
            worn = null;
        }
    }

    public static synchronized void clear() {
        owner = null;
        worn = null;
    }

    public static Dressing dress(EntityPlayer player) {
        CharacterGear gear;
        synchronized (CharacterGearPreview.class) {
            gear = worn;
            if (gear == null || player == null) {
                return null;
            }
            Minecraft minecraft = Minecraft.getMinecraft();
            if (minecraft == null || player != minecraft.thePlayer
                    || owner == null || minecraft.currentScreen != owner) {
                return null;
            }
        }
        return dress(player.inventory, gear);
    }

    static Dressing dress(InventoryPlayer inventory, CharacterGear gear) {
        if (inventory == null || gear == null
                || inventory.armorInventory == null
                || inventory.armorInventory.length != CharacterGear.ARMOUR_SLOTS
                || inventory.mainInventory == null) {
            return null;
        }
        int held = inventory.currentItem;
        boolean hand = held >= 0 && held < InventoryPlayer.getHotbarSize()
                && held < inventory.mainInventory.length;
        Dressing dressing = new Dressing(inventory, hand ? held : -1);
        for (int slot = 0; slot < CharacterGear.ARMOUR_SLOTS; slot++) {
            dressing.own[slot] = inventory.armorInventory[slot];
            dressing.put[slot] = gear.get(slot);
            inventory.armorInventory[slot] = dressing.put[slot];
        }
        if (hand) {
            dressing.own[CharacterGear.HELD] = inventory.mainInventory[held];
            dressing.put[CharacterGear.HELD] = gear.get(CharacterGear.HELD);
            inventory.mainInventory[held] = dressing.put[CharacterGear.HELD];
        }
        return dressing;
    }

    public static void undress(Dressing dressing) {
        if (dressing == null) {
            return;
        }
        InventoryPlayer inventory = dressing.inventory;
        for (int slot = 0; slot < CharacterGear.ARMOUR_SLOTS; slot++) {
            if (inventory.armorInventory[slot] == dressing.put[slot]) {
                inventory.armorInventory[slot] = dressing.own[slot];
            }
        }
        if (dressing.heldSlot >= 0
                && inventory.mainInventory[dressing.heldSlot]
                        == dressing.put[CharacterGear.HELD]) {
            inventory.mainInventory[dressing.heldSlot] = dressing.own[CharacterGear.HELD];
        }
    }

    public static final class Dressing {
        final InventoryPlayer inventory;
        final int heldSlot;
        final ItemStack[] own = new ItemStack[CharacterGear.SLOTS];
        final ItemStack[] put = new ItemStack[CharacterGear.SLOTS];

        Dressing(InventoryPlayer inventory, int heldSlot) {
            this.inventory = inventory;
            this.heldSlot = heldSlot;
        }
    }
}
