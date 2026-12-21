package com.ninuna.losttales.compat.lotr;

import com.ninuna.losttales.util.LostTalesLog;
import lotr.common.LOTRCreativeTabs;
import lotr.common.entity.npc.LOTREntityNPC;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;

// The spawn eggs sit in LOTR's spawn-egg tab. NPCs from them are marked like LOTR's egg-spawned
// NPCs, so they stay in the world.
public final class LotrSpawnEggs {
    private static volatile boolean tabMissingLogged;
    private static volatile boolean markFailedLogged;

    private LotrSpawnEggs() {}

    public static CreativeTabs tabOr(CreativeTabs fallback) {
        try {
            CreativeTabs tab = LOTRCreativeTabs.tabSpawn;
            if (tab != null) {
                return tab;
            }
            logTabMissing("it is not set up");
        } catch (RuntimeException failure) {
            logTabMissing(failure.toString());
        } catch (LinkageError incompatible) {
            logTabMissing(incompatible.toString());
        }
        return fallback;
    }

    // It never despawns, and a trader comes back.
    public static void markEggSpawned(Entity entity) {
        if (!(entity instanceof LOTREntityNPC)) {
            return;
        }
        LOTREntityNPC npc = (LOTREntityNPC)entity;
        try {
            npc.setPersistentAndTraderShouldRespawn();
            npc.onArtificalSpawn();
        } catch (RuntimeException failure) {
            logMarkFailed(failure);
        } catch (LinkageError incompatible) {
            logMarkFailed(incompatible);
        }
    }

    private static void logTabMissing(String reason) {
        if (tabMissingLogged) {
            return;
        }
        tabMissingLogged = true;
        LostTalesLog.warning("Could not find LOTR's spawn egg tab (%s), so the Lost Tales spawn"
                + " eggs are in the mod's Misc tab", reason);
    }

    private static void logMarkFailed(Throwable failure) {
        if (markFailedLogged) {
            return;
        }
        markFailedLogged = true;
        LostTalesLog.warning("Could not mark an NPC from a Lost Tales spawn egg the way LOTR"
                + " marks egg-spawned NPCs, so it may despawn: %s",
                failure.toString());
    }
}
