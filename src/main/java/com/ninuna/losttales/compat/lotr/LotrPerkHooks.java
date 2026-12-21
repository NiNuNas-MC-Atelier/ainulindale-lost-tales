package com.ninuna.losttales.compat.lotr;

import java.util.Random;
import lotr.common.LOTRConfig;
import lotr.common.LOTRLevelData;
import lotr.common.LOTRMod;
import lotr.common.LOTRPlayerData;
import lotr.common.LOTRReflection;
import lotr.common.enchant.LOTREnchantment;
import lotr.common.enchant.LOTREnchantmentHelper;
import lotr.common.entity.item.LOTREntityArrowPoisoned;
import lotr.common.entity.npc.LOTREntityNPCRideable;
import lotr.common.entity.projectile.LOTREntityProjectileBase;
import lotr.common.item.LOTRItemBow;
import lotr.common.item.LOTRItemCoin;
import lotr.common.item.LOTRItemCrossbow;
import lotr.common.item.LOTRItemMug;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.Items;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemTool;
import net.minecraft.world.World;

public final class LotrPerkHooks {
    private static final int VANILLA_DRAW_TICKS = 20;
    // LOTR's mark that it rolled an item's random modifiers.
    private static final String RANDOM_ROLLED = "LOTRRandomEnch";

    private LotrPerkHooks() {}

    public static int drawTicks(ItemStack stack) {
        if (stack != null && stack.getItem() instanceof LOTRItemBow) {
            return ((LOTRItemBow) stack.getItem()).getMaxDrawTime();
        }
        if (stack != null && stack.getItem() instanceof LOTRItemCrossbow) {
            return ((LOTRItemCrossbow) stack.getItem()).getMaxDrawTime();
        }
        return VANILLA_DRAW_TICKS;
    }

    public static ItemStack arrowItem(EntityArrow arrow) {
        return new ItemStack(arrow instanceof LOTREntityArrowPoisoned
                ? LOTRMod.arrowPoisoned : Items.arrow);
    }

    public static boolean isMug(ItemStack stack) {
        return stack != null && stack.getItem() instanceof LOTRItemMug;
    }

    // Covers LOTR's friendly fire, fellowships and hired units.
    public static boolean mayStrike(EntityPlayer player, EntityLivingBase target) {
        return LOTRMod.canPlayerAttackEntity(player, target, false);
    }

    public static boolean modifiersOn(World world) {
        return LOTRConfig.isLOTREnchantingEnabled(world);
    }

    public static boolean isUnrolled(ItemStack stack) {
        return stack != null && (stack.getTagCompound() == null
                || !stack.getTagCompound().getBoolean(RANDOM_ROLLED));
    }

    // Rolls LOTR's random modifiers now, as LOTR would once it's in an inventory. Tempered makes it
    // durable. Masterwork adds Strong to a weapon, Protection to armour or Tool Speed to a tool.
    // Returns whether it came out fine.
    public static boolean forge(ItemStack stack, Random random, boolean durable, boolean fine) {
        if (stack == null || !LOTREnchantmentHelper.isReforgeable(stack)) {
            return false;
        }
        if (isUnrolled(stack)) {
            LOTREnchantmentHelper.applyRandomEnchantments(stack, random, false, false);
        }
        if (durable) {
            add(stack, LOTREnchantment.durable1);
        }
        if (fine) {
            LOTREnchantment good = stack.getItem() instanceof ItemArmor ? LOTREnchantment.protect1
                    : stack.getItem() instanceof ItemTool ? LOTREnchantment.toolSpeed1
                    : LOTREnchantment.strong1;
            return add(stack, good);
        }
        return false;
    }

    private static boolean add(ItemStack stack, LOTREnchantment modifier) {
        if (LOTREnchantmentHelper.hasEnchant(stack, modifier)
                || !modifier.canApply(stack, false)
                || !LOTREnchantmentHelper.checkEnchantCompatible(stack, modifier)) {
            return false;
        }
        LOTREnchantmentHelper.setHasEnchant(stack, modifier);
        return true;
    }

    public static void hastenFastTravel(EntityPlayer player, int ticks) {
        LOTRPlayerData data = LOTRLevelData.getData(player);
        if (data != null && ticks > 0) {
            data.setTimeSinceFT(data.getTimeSinceFT() + ticks);
        }
    }

    public static void calm(Entity mount, int amount) {
        if (mount instanceof EntityHorse && !((EntityHorse) mount).isTame()) {
            ((EntityHorse) mount).increaseTemper(amount);
        } else if (mount instanceof LOTREntityNPCRideable
                && !((LOTREntityNPCRideable) mount).isNPCTamed()) {
            ((LOTREntityNPCRideable) mount).increaseNPCTemper(amount);
        }
    }

    public static Entity throwerOf(Entity projectile) {
        return projectile instanceof LOTREntityProjectileBase
                ? ((LOTREntityProjectileBase) projectile).shootingEntity : null;
    }

    public static void setProjectileItem(Entity projectile, ItemStack stack) {
        if (projectile instanceof LOTREntityProjectileBase) {
            ((LOTREntityProjectileBase) projectile).setProjectileItem(stack);
        }
    }

    public static int coinsCarried(EntityPlayer player) {
        return LOTRItemCoin.getInventoryValue(player, false);
    }

    public static void takeCoins(EntityPlayer player, int value) {
        if (value > 0) {
            LOTRItemCoin.takeCoins(value, player);
        }
    }

    public static IAttribute horseJump() {
        return LOTRReflection.getHorseJumpStrength();
    }
}
