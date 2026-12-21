package com.ninuna.losttales.character.sync;

import net.minecraft.item.ItemStack;

public final class CharacterGear {
    public static final int SLOTS = 5;
    public static final int ARMOUR_SLOTS = 4;
    public static final int HELD = 4;
    public static final CharacterGear NONE = new CharacterGear(new ItemStack[SLOTS]);

    private final ItemStack[] stacks;

    private CharacterGear(ItemStack[] stacks) {
        this.stacks = stacks;
    }

    public static CharacterGear of(ItemStack[] stacks) {
        if (stacks == null || stacks.length != SLOTS) {
            throw new IllegalArgumentException("gear needs one stack for each slot");
        }
        ItemStack[] copies = new ItemStack[SLOTS];
        boolean empty = true;
        for (int slot = 0; slot < SLOTS; slot++) {
            copies[slot] = stacks[slot] == null ? null : stacks[slot].copy();
            empty &= copies[slot] == null;
        }
        return empty ? NONE : new CharacterGear(copies);
    }

    public ItemStack get(int slot) {
        return slot < 0 || slot >= SLOTS ? null : this.stacks[slot];
    }

    public boolean isEmpty() {
        for (ItemStack stack : this.stacks) {
            if (stack != null) {
                return false;
            }
        }
        return true;
    }
}
