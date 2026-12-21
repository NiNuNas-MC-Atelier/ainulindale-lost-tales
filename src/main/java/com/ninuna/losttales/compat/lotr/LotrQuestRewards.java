package com.ninuna.losttales.compat.lotr;

import com.ninuna.losttales.LostTalesMetaData;
import cpw.mods.fml.common.FMLLog;
import java.util.Locale;
import lotr.common.LOTRLevelData;
import lotr.common.LOTRMod;
import lotr.common.LOTRPlayerData;
import lotr.common.fac.LOTRAlignmentValues;
import lotr.common.fac.LOTRFaction;
import lotr.common.item.LOTRItemCoin;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;

// Pays alignment the way LOTR's own mini-quests do, and LOTR coins as items, so what doesn't fit
// waits. Factions are named like everywhere else, lotr:gondor.
public final class LotrQuestRewards {
    private LotrQuestRewards() {}

    // Only LOTR's playable factions, not Hostile or Unaligned.
    public static boolean isAlignmentFaction(String factionId) {
        LOTRFaction faction = faction(factionId);
        return faction != null && faction.isPlayableAlignmentFaction();
    }

    // Adds it like a finished LOTR mini-quest, with LOTR's bonus, popup and rank notices.
    public static boolean addAlignment(EntityPlayerMP player, String factionId,
                                       int amount) {
        LOTRFaction faction = faction(factionId);
        if (player == null || faction == null || amount <= 0
                || !faction.isPlayableAlignmentFaction()) {
            return false;
        }
        try {
            LOTRPlayerData data = LOTRLevelData.getData(player);
            if (data == null) {
                return false;
            }
            data.addAlignment(player, LOTRAlignmentValues.createMiniquestBonus(
                    (float)amount), faction, player);
            return true;
        } catch (RuntimeException unpaid) {
            FMLLog.warning("[%s] Could not pay %s alignment with %s to %s: %s",
                    LostTalesMetaData.MOD_ID, Integer.valueOf(amount), factionId,
                    player.getCommandSenderName(), unpaid.toString());
            return false;
        }
    }

    // lotr:item.silverCoin, or empty where LOTR's coin can't be read.
    public static String coinItemId() {
        try {
            Object name = Item.itemRegistry.getNameForObject(LOTRMod.silverCoin);
            return name == null ? "" : String.valueOf(name);
        } catch (RuntimeException unreadable) {
            return "";
        } catch (LinkageError incompatible) {
            return "";
        }
    }

    // Counted like LOTR's giveCoins, largest coin first, by the coin's meta. Null where LOTR's coin
    // values can't be read, or for no value.
    public static int[] coinCounts(int value) {
        int[] values;
        try {
            values = LOTRItemCoin.values;
        } catch (LinkageError incompatible) {
            return null;
        }
        return countOut(values, value);
    }

    static int[] countOut(int[] values, int value) {
        if (values == null || values.length == 0 || value <= 0) {
            return null;
        }
        int[] counts = new int[values.length];
        int left = value;
        for (int meta = values.length - 1; meta >= 0; meta--) {
            if (values[meta] <= 0) {
                return null;
            }
            counts[meta] = left / values[meta];
            left -= counts[meta] * values[meta];
        }
        return left == 0 ? counts : null;
    }

    // What doesn't fit drops.
    public static boolean giveCoins(EntityPlayerMP player, int value) {
        if (player == null || value <= 0) {
            return false;
        }
        try {
            LOTRItemCoin.giveCoins(value, player);
            return true;
        } catch (RuntimeException unpaid) {
            FMLLog.warning("[%s] Could not give %s coins to %s: %s",
                    LostTalesMetaData.MOD_ID, Integer.valueOf(value),
                    player.getCommandSenderName(), unpaid.toString());
            return false;
        }
    }

    public static String factionName(String factionId) {
        LOTRFaction faction = faction(factionId);
        if (faction == null) {
            return "";
        }
        try {
            String name = faction.factionName();
            return name == null ? "" : name;
        } catch (RuntimeException unnamed) {
            return "";
        }
    }

    private static LOTRFaction faction(String factionId) {
        String id = factionId == null ? "" : factionId.trim().toLowerCase(Locale.ROOT);
        if (!id.startsWith(LotrCharacterAdapter.ID_PREFIX)) {
            return null;
        }
        String code = id.substring(LotrCharacterAdapter.ID_PREFIX.length());
        try {
            for (LOTRFaction faction : LOTRFaction.values()) {
                String name = faction == null ? null : faction.codeName();
                if (name != null && name.toLowerCase(Locale.ROOT).equals(code)) {
                    return faction;
                }
            }
        } catch (LinkageError incompatible) {
            return null;
        }
        return null;
    }
}
