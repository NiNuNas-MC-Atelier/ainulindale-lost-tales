package com.ninuna.losttales.quest;

import net.minecraft.item.ItemStack;

final class GatherCount {
    private GatherCount() {}

    interface Check {
        boolean matches(ItemStack stack);
    }

    static boolean takes(LostTalesQuestObjectiveDefinition objective) {
        return objective != null && LostTalesQuestObjectiveType.GATHER.is(objective)
                && !objective.isOptional()
                && "true".equals(LostTalesQuestParams.value(
                        objective.getParams(), LostTalesQuestParams.TAKE));
    }

    static int held(ItemStack[] inventory, ItemStack cursor, Check check) {
        long count = 0L;
        if (inventory != null) {
            for (ItemStack stack : inventory) {
                count += countOf(stack, check);
            }
        }
        count += countOf(cursor, check);
        return (int)Math.min(Integer.MAX_VALUE, count);
    }

    static int counted(boolean takes, int recorded, int held, int target) {
        return takes ? Math.min(held, target) : raised(recorded, held, target);
    }

    static int raised(int recorded, int held, int target) {
        return Math.max(recorded, Math.min(held, target));
    }

    static Taking take(ItemStack[] inventory, ItemStack cursor, Check[] checks,
                       int[] amounts) {
        ItemStack[] left = new ItemStack[inventory == null ? 0 : inventory.length];
        for (int slot = 0; slot < left.length; slot++) {
            left[slot] = ItemStack.copyItemStack(inventory[slot]);
        }
        ItemStack hand = ItemStack.copyItemStack(cursor);
        int[] got = new int[checks.length];
        boolean whole = true;
        for (int index = 0; index < checks.length; index++) {
            int wanted = Math.max(0, amounts[index]);
            int missing = wanted;
            for (int slot = 0; slot < left.length && missing > 0; slot++) {
                ItemStack stack = left[slot];
                if (countOf(stack, checks[index]) == 0) {
                    continue;
                }
                int taken = Math.min(missing, stack.stackSize);
                stack.stackSize -= taken;
                missing -= taken;
                if (stack.stackSize <= 0) {
                    left[slot] = null;
                }
            }
            if (missing > 0 && countOf(hand, checks[index]) > 0) {
                int taken = Math.min(missing, hand.stackSize);
                hand.stackSize -= taken;
                missing -= taken;
                if (hand.stackSize <= 0) {
                    hand = null;
                }
            }
            got[index] = wanted - missing;
            whole &= missing == 0;
        }
        return new Taking(left, hand, got, whole);
    }

    private static int countOf(ItemStack stack, Check check) {
        return stack != null && stack.stackSize > 0 && check.matches(stack)
                ? stack.stackSize : 0;
    }

    static final class Taking {
        final ItemStack[] inventory;
        final ItemStack cursor;
        final int[] got;
        final boolean whole;

        Taking(ItemStack[] inventory, ItemStack cursor, int[] got,
               boolean whole) {
            this.inventory = inventory;
            this.cursor = cursor;
            this.got = got;
            this.whole = whole;
        }
    }
}
