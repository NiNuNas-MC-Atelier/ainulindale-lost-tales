package com.ninuna.losttales.block.vessel;

import com.ninuna.losttales.item.block.LostTalesItemBlockUrn;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagList;

public final class VesselItems {
    public static final VesselContents.Items GAME = new VesselContents.Items() {
        @Override
        public int stackLimit(int itemId, int damage) {
            Item item = Item.getItemById(itemId);
            return item == null ? 0 : Math.max(1, new ItemStack(item, 1, damage).getMaxStackSize());
        }

        @Override
        public boolean isVessel(int itemId) {
            return Item.getItemById(itemId) instanceof LostTalesItemBlockUrn;
        }
    };

    private VesselItems() {}

    public static boolean isFilledVessel(ItemStack stack) {
        return stack != null && stack.getItem() instanceof LostTalesItemBlockUrn
                && VesselContents.holdsItems(stack.getTagCompound());
    }

    public static ItemStack filled(Block block, NBTTagList items) {
        ItemStack stack = new ItemStack(block, 1, 0);
        stack.setTagCompound(VesselContents.write(null, items));
        return stack;
    }

    public static ItemStack[] slots(ItemStack vessel, int slots) {
        ItemStack[] bySlot = new ItemStack[Math.max(0, slots)];
        if (vessel == null) {
            return bySlot;
        }
        NBTTagList items = VesselContents.read(vessel.getTagCompound(), slots, GAME);
        for (int index = 0; index < items.tagCount(); index++) {
            int slot = items.getCompoundTagAt(index).getByte("Slot") & 255;
            ItemStack stack = ItemStack.loadItemStackFromNBT(items.getCompoundTagAt(index));
            if (stack != null && stack.getItem() != null && slot < bySlot.length) {
                bySlot[slot] = stack;
            }
        }
        return bySlot;
    }
}
