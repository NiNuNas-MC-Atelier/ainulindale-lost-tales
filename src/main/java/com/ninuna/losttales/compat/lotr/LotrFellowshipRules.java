package com.ninuna.losttales.compat.lotr;

import com.ninuna.losttales.fellowship.model.Fellowship;
import com.ninuna.losttales.util.LostTalesLog;
import lotr.common.LOTRAchievement;
import lotr.common.LOTRConfig;
import lotr.common.LOTRDimension;
import lotr.common.LOTRLevelData;
import lotr.common.LOTRPlayerData;
import lotr.common.fac.LOTRFaction;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;

import java.util.List;
import java.util.UUID;

// Where LOTR can't be asked, players can still make fellowships with our max members, so a fault
// never locks them out.
public final class LotrFellowshipRules {
    public static final int LEAST_LEAD_LIMIT = 1;
    private static final int ACHIEVEMENTS_PER_LEAD = 20;
    private static final UUID SAVED_STATE_READER =
            UUID.fromString("5b8e0f43-2c1a-4d6e-9f70-3a1c2b4d5e6f");

    private LotrFellowshipRules() {}

    public static boolean creationEnabled() {
        try {
            return LOTRConfig.enableFellowshipCreation;
        } catch (LinkageError error) {
            LostTalesLog.warning("Could not read LOTR's fellowship creation setting: %s",
                    error.toString());
            return true;
        }
    }

    public static int memberLimit() {
        try {
            int size = LOTRConfig.fellowshipMaxSize;
            return size < 0 ? Fellowship.MAX_MEMBERS : Fellowship.clampMemberLimit(size);
        } catch (LinkageError error) {
            LostTalesLog.warning("Could not read LOTR's fellowship size setting: %s",
                    error.toString());
            return Fellowship.MAX_MEMBERS;
        }
    }

    // LOTR's rule: one fellowship, plus one for every 20 Middle-earth achievements.
    public static int leadLimitFor(int middleEarthAchievements) {
        return LEAST_LEAD_LIMIT + Math.max(0, middleEarthAchievements) / ACHIEVEMENTS_PER_LEAD;
    }

    public static int leadLimit(EntityPlayer player) {
        if (player == null) {
            return LEAST_LEAD_LIMIT;
        }
        try {
            return leadLimitFor(LOTRLevelData.getData(player)
                    .getEarnedAchievements(LOTRDimension.MIDDLE_EARTH).size());
        } catch (RuntimeException exception) {
            LostTalesLog.warning("Could not count LOTR's achievements for %s: %s",
                    player.getCommandSenderName(), exception.toString());
            return LEAST_LEAD_LIMIT;
        } catch (LinkageError error) {
            LostTalesLog.warning("Could not count LOTR's achievements: %s",
                    error.toString());
            return LEAST_LEAD_LIMIT;
        }
    }

    // For a character nobody plays, counted from its saved LOTR progression. Returns one when
    // nothing is saved or LOTR can't read it.
    public static int leadLimit(NBTTagCompound savedProgression) {
        if (savedProgression == null) {
            return LEAST_LEAD_LIMIT;
        }
        try {
            LOTRPlayerData saved = new LOTRPlayerData(SAVED_STATE_READER);
            NBTTagCompound full = new NBTTagCompound();
            saved.save(full);
            for (Object key : savedProgression.func_150296_c()) {
                String name = (String) key;
                full.setTag(name, savedProgression.getTag(name).copy());
            }
            saved.load(full);
            return leadLimitFor(earnedInMiddleEarth(saved));
        } catch (RuntimeException exception) {
            LostTalesLog.warning("Could not count a saved character's LOTR achievements: %s",
                    exception.toString());
            return LEAST_LEAD_LIMIT;
        } catch (LinkageError error) {
            LostTalesLog.warning("Could not count a saved character's LOTR achievements: %s",
                    error.toString());
            return LEAST_LEAD_LIMIT;
        }
    }

    // Counts like LOTR's getEarnedAchievements, for data no player holds.
    private static int earnedInMiddleEarth(LOTRPlayerData saved) {
        int earned = 0;
        for (LOTRAchievement achievement : saved.getAchievements()) {
            if (achievement.getDimension() == LOTRDimension.MIDDLE_EARTH
                    && meets(saved, achievement.enemyFactions, true)
                    && meets(saved, achievement.allyFactions, false)) {
                earned++;
            }
        }
        return earned;
    }

    private static boolean meets(LOTRPlayerData saved, List<LOTRFaction> factions,
                                 boolean enemies) {
        if (factions == null || factions.isEmpty()) {
            return true;
        }
        for (LOTRFaction faction : factions) {
            float alignment = saved.getAlignment(faction);
            if (enemies ? alignment <= 0.0F : alignment >= 0.0F) {
                return true;
            }
        }
        return false;
    }
}
