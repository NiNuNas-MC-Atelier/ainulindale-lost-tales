package com.ninuna.losttales.compat.lotr;

import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesFastTravelArrivalPacket;
import com.ninuna.losttales.world.map.waypoint.LostTalesWaypointFastTravelPolicy;
import cpw.mods.fml.common.FMLLog;
import lotr.common.LOTRPlayerData;
import lotr.common.world.map.LOTRAbstractWaypoint;
import net.minecraft.entity.player.EntityPlayerMP;
import com.ninuna.losttales.util.LostTalesServerPlayers;

// Coremod hook right after LOTRPlayerData.fastTravelTo in receiveFTBouncePacket. Assumes LOTR
// v36.15. Any failure is logged once and leaves the teleport alone.
public final class LostTalesLotrFastTravelArrivalHook {
    private static volatile boolean failureLogged;

    private LostTalesLotrFastTravelArrivalHook() {}

    public static void onArrived(LOTRPlayerData data,
                                 LOTRAbstractWaypoint waypoint) {
        try {
            if (data == null || waypoint == null) {
                return;
            }
            EntityPlayerMP player = LostTalesServerPlayers.findOnline(data.getPlayerUUID());
            if (player == null || player.worldObj == null
                    || player.worldObj.isRemote) {
                return;
            }
            String markerId = LostTalesWaypointFastTravelPolicy
                    .resolveMarkerId(player, waypoint);
            if (markerId.length() == 0 || markerId.length()
                    > LostTalesFastTravelArrivalPacket.MAX_MARKER_ID_BYTES) {
                return;
            }
            LostTalesNetworkHandler.CHANNEL.sendTo(
                    new LostTalesFastTravelArrivalPacket(markerId), player);
        } catch (Throwable throwable) {
            if (!failureLogged) {
                failureLogged = true;
                FMLLog.warning("[losttales] Could not report a fast-travel "
                        + "arrival: %s", throwable);
            }
        }
    }

}
