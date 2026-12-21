package com.ninuna.losttales.compat.lotr;

import com.ninuna.losttales.LostTalesMetaData;
import cpw.mods.fml.common.FMLLog;
import lotr.common.LOTRLevelData;
import lotr.common.LOTRPlayerData;
import lotr.common.fac.LOTRFaction;
import lotr.common.fac.LOTRFactionRank;
import net.minecraft.entity.player.EntityPlayerMP;

import java.util.Locale;

// Whether a player's current identity has reached a LOTR faction rank, for config chat roles.
// Faction by code name (GONDOR), rank by code name (gondor.knight) or an alignment number. An
// unknown rank grants nothing and is logged once.
public final class LotrFactionRankAdapter {

    private static final java.util.Set<String> WARNED =
            java.util.Collections.synchronizedSet(new java.util.HashSet<String>());

    private LotrFactionRankAdapter() {}

    public static boolean hasRank(EntityPlayerMP player, String factionName, String rankName) {
        if (player == null || factionName == null || rankName == null) {
            return false;
        }
        try {
            LOTRFaction faction = LOTRFaction.forName(factionName.trim().toUpperCase(Locale.ROOT));
            if (faction == null) {
                warnOnce("faction " + factionName);
                return false;
            }
            LOTRPlayerData data = LOTRLevelData.getData(player);
            if (data == null) {
                return false;
            }
            float alignment = data.getAlignment(faction);
            String wanted = rankName.trim().toLowerCase(Locale.ROOT);
            try {
                return alignment >= Float.parseFloat(wanted);
            } catch (NumberFormatException notANumber) {
                // Not a number, so it names a rank.
            }
            LOTRFactionRank required = rankNamed(faction, wanted);
            if (required == null) {
                warnOnce("rank " + rankName + " of " + factionName);
                return false;
            }
            LOTRFactionRank held = faction.getRank(alignment);
            return held != null && held.compareTo(required) >= 0;
        } catch (LinkageError error) {
            warnOnce("LOTR rank API (" + error + ")");
            return false;
        } catch (RuntimeException exception) {
            warnOnce("LOTR rank lookup (" + exception + ")");
            return false;
        }
    }

    private static LOTRFactionRank rankNamed(LOTRFaction faction, String codeName) {
        LOTRFactionRank rank = faction.getRank(-1.0E9F);
        for (int step = 0; rank != null && step < 64; step++) {
            if (codeName.equals(rank.getCodeName().toLowerCase(Locale.ROOT))
                    || codeName.equals(rank.getCodeFullName().toLowerCase(Locale.ROOT))) {
                return rank;
            }
            LOTRFactionRank above = faction.getRankAbove(rank);
            if (above == null || above == rank) {
                break;
            }
            rank = above;
        }
        return null;
    }

    private static void warnOnce(String what) {
        if (WARNED.add(what)) {
            FMLLog.warning("[%s] A chat role names %s, which LOTR does not know. It grants"
                    + " nothing", LostTalesMetaData.MOD_ID, what);
        }
    }
}
