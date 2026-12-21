package com.ninuna.losttales.compat.lotr;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.character.model.CharacterRoster;
import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.character.storage.CharacterStorage;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.FMLLog;
import lotr.common.world.map.LOTRCustomWaypoint;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;

import java.util.UUID;

// Names a shared waypoint's copies after the character the sharing account plays, not the account,
// since others see the character. Coremod hook at the end of LOTRCustomWaypoint.setSharingPlayerID.
// An account playing no character keeps its name.
public final class LostTalesLotrSharedWaypointNames {
    private static volatile boolean failureLogged;

    private LostTalesLotrSharedWaypointNames() {}

    public static void name(LOTRCustomWaypoint waypoint) {
        try {
            UUID sharer = waypoint == null ? null : waypoint.getSharingPlayerID();
            MinecraftServer server = MinecraftServer.getServer();
            if (sharer == null || server == null
                    || !FMLCommonHandler.instance().getEffectiveSide().isServer()) {
                return;
            }
            WorldServer overworld = server.worldServerForDimension(0);
            CharacterRoster roster = overworld == null ? null
                    : CharacterStorage.get(overworld).getRoster(sharer);
            RoleplayCharacter played = roster == null ? null : roster.getActiveCharacter();
            if (played != null && played.getName().trim().length() > 0) {
                waypoint.setSharingPlayerName(played.getName().trim());
            }
        } catch (RuntimeException failure) {
            logOnce(failure);
        } catch (LinkageError incompatible) {
            logOnce(incompatible);
        }
    }

    private static void logOnce(Throwable failure) {
        if (failureLogged) {
            return;
        }
        failureLogged = true;
        FMLLog.warning("[%s] Could not name a shared waypoint after its character, it keeps the"
                + " account's name: %s",
                LostTalesMetaData.MOD_ID, failure.toString());
    }
}
