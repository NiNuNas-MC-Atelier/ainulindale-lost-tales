package com.ninuna.losttales.compat.lotr;

import com.ninuna.losttales.progression.count.CountEvents;
import com.ninuna.losttales.progression.perk.PerkIndex;
import com.ninuna.losttales.progression.perk.PerkShares;
import com.ninuna.losttales.progression.perk.Perks;
import com.ninuna.losttales.progression.skill.PerkEffect;
import lotr.common.inventory.LOTRContainerAnvil;
import lotr.common.inventory.LOTRContainerTrade;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;

// Coremod hooks into LOTR for the perks. Every hook returns what LOTR gave when the player has no
// such perk.
public final class LostTalesLotrPerkPatchHooks {
    private LostTalesLotrPerkPatchHooks() {}

    public static float alignmentGain(float gain, EntityPlayer player) {
        return PerkShares.gain(gain, Perks.of(player).total(PerkEffect.ALIGNMENT_GAIN));
    }

    public static int attackTime(int ticks, NetHandlerPlayServer handler) {
        EntityPlayerMP player = handler == null ? null : handler.playerEntity;
        return player == null ? ticks : attackTime(ticks, player);
    }

    public static int attackTime(int ticks, EntityPlayer player) {
        double share = Perks.of(player).total(PerkEffect.DAGGER_WORK,
                Perks.weapon(player.getHeldItem()));
        return PerkShares.shorter(ticks, share);
    }

    // A trade's price as LOTR checks, takes and shows it. Lower when you buy, higher when the
    // trader buys from you.
    public static int tradeCost(int cost, EntityPlayer player, Slot slot) {
        double share = Perks.of(player).total(PerkEffect.FAIR_DEALER);
        if (!(share > 0.0D) || player == null || slot == null) {
            return cost;
        }
        boolean buying = player.openContainer instanceof LOTRContainerTrade
                && slot.inventory == ((LOTRContainerTrade) player.openContainer).tradeInvBuy;
        return buying ? PerkShares.lower(cost, share) : PerkShares.raise(cost, share);
    }

    public static int sellValue(int value, EntityPlayer player) {
        return PerkShares.raise(value, Perks.of(player).total(PerkEffect.FAIR_DEALER));
    }

    // Runs after LOTR's anvil works out its output and price. Master Smith repairs more and Repair
    // costs less, on both sides, so the screen shows what the server takes.
    public static void anvilOutput(LOTRContainerAnvil anvil) {
        if (anvil == null || anvil.thePlayer == null) {
            return;
        }
        ItemStack input = anvil.invInput.getStackInSlot(0);
        ItemStack output = anvil.invOutput.getStackInSlot(0);
        if (!isRepair(input, output)) {
            return;
        }
        PerkIndex perks = Perks.of(anvil.thePlayer);
        double more = perks.total(PerkEffect.REPAIR_MORE);
        if (more > 0.0D) {
            int restored = input.getItemDamage() - output.getItemDamage();
            output.setItemDamage(Math.max(0, output.getItemDamage()
                    - (int) Math.round(restored * more)));
        }
        anvil.materialCost = PerkShares.lower(anvil.materialCost,
                perks.total(PerkEffect.REPAIR_COST));
    }

    // A repair taken from LOTR's anvil counts toward Smithing.
    public static void anvilTaken(EntityPlayer player, ItemStack taken) {
        if (!(player instanceof EntityPlayerMP)
                || !(player.openContainer instanceof LOTRContainerAnvil)) {
            return;
        }
        LOTRContainerAnvil anvil = (LOTRContainerAnvil) player.openContainer;
        if (isRepair(anvil.invInput.getStackInSlot(0), taken) && anvil.materialCost > 0) {
            CountEvents.repaired((EntityPlayerMP) player, taken, anvil.materialCost);
        }
    }

    private static boolean isRepair(ItemStack input, ItemStack output) {
        return input != null && output != null && input.getItem() == output.getItem()
                && input.isItemStackDamageable()
                && output.getItemDamage() < input.getItemDamage();
    }
}
