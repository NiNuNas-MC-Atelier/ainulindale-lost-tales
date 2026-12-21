package com.ninuna.losttales.client.progression;

import com.ninuna.losttales.compat.lotr.LostTalesLotrPerkPatchHooks;
import com.ninuna.losttales.progression.perk.PerkShares;
import com.ninuna.losttales.progression.perk.Perks;
import com.ninuna.losttales.progression.skill.PerkEffect;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Slot;

// Coremod hooks in LOTR's client, so the screen matches what the server does.
public final class ClientPerkHooks {
    private ClientPerkHooks() {}

    public static int attackTime(int ticks) {
        EntityPlayer player = Minecraft.getMinecraft().thePlayer;
        return player == null ? ticks : LostTalesLotrPerkPatchHooks.attackTime(ticks, player);
    }

    public static int shownTradeCost(int cost, Slot slot) {
        EntityPlayer player = Minecraft.getMinecraft().thePlayer;
        return LostTalesLotrPerkPatchHooks.tradeCost(cost, player, slot);
    }

    public static int shownSellValue(int value) {
        EntityPlayer player = Minecraft.getMinecraft().thePlayer;
        return PerkShares.raise(value, Perks.of(player).total(PerkEffect.FAIR_DEALER));
    }
}
