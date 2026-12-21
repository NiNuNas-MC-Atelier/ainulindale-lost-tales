package com.ninuna.losttales.world.map.waypoint;

import com.ninuna.losttales.mapmarker.LostTalesMapMarkerDefinition;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerIdResolver;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerRecord;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerStorage;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerVisibilityPolicy;
import com.ninuna.losttales.compat.lotr.LostTalesLotrWaystoneTravelAdapter;
import com.ninuna.losttales.quest.player.LostTalesQuestPlayerData;
import lotr.common.LOTRLevelData;
import lotr.common.LOTRPlayerData;
import lotr.common.world.map.LOTRAbstractWaypoint;
import lotr.common.world.map.LOTRCustomWaypoint;
import lotr.common.world.map.LOTRWaypoint;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentTranslation;

// Checks LOTR's fast travel to a marker: the player can see it, its region is unlocked, and it's
// discovered where it must be.
public final class LostTalesWaypointFastTravelPolicy {

    private static final String DENIAL_KEY =
            "chat.losttales.fast_travel.marker_undiscovered";

    private LostTalesWaypointFastTravelPolicy() {}

    // Coremod redirect for LOTRPlayerData.setTargetFTWaypoint in LOTR's fast travel packet handler.
    // A waystone's target moves to where its house says travellers arrive.
    public static void setTargetIfAllowed(
            LOTRPlayerData data, LOTRAbstractWaypoint waypoint,
            EntityPlayerMP player) {
        if (data == null || waypoint == null || player == null) {
            return;
        }
        LostTalesMapMarkerRecord record =
                getSavedMarker(player, waypoint);
        if (isAllowed(player, waypoint)) {
            if (record != null && record.isLinked()) {
                LOTRCustomWaypoint safe =
                        LostTalesLotrWaystoneTravelAdapter
                                .createSafeDestinationWaypoint(
                                        player, record);
                if (safe == null) {
                    player.closeScreen();
                    player.addChatMessage(new ChatComponentTranslation(
                            "chat.losttales.fast_travel.unsafe"));
                    return;
                }
                data.setTargetFTWaypoint(safe);
                LostTalesLotrWaystoneTravelAdapter
                        .trackNativeTravel(
                                player, safe, record);
                return;
            }
            data.setTargetFTWaypoint(waypoint);
            return;
        }
        player.closeScreen();
        player.addChatMessage(new ChatComponentTranslation(DENIAL_KEY));
    }

    public static void cancelUnauthorizedTarget(EntityPlayerMP player) {
        if (player == null || player.worldObj == null
                || player.worldObj.isRemote) {
            return;
        }
        LOTRPlayerData data = LOTRLevelData.getData(player);
        LostTalesLotrWaystoneTravelAdapter.revalidatePending(
                player, data);
        LOTRAbstractWaypoint target = data == null
                ? null : data.getTargetFTWaypoint();
        if (target != null && !isAllowed(player, target)) {
            data.setTargetFTWaypoint(null);
            data.setTicksUntilFT(0);
        }
    }

    // Sharing a place in the chat asks this too.
    public static boolean hasVisited(
            EntityPlayerMP player, LostTalesMapMarkerRecord record) {
        if (player == null || record == null || player.worldObj == null
                || !LostTalesMapMarkerVisibilityPolicy.canView(
                        record, player)) {
            return false;
        }
        if (record.requiresRegionUnlock()) {
            LOTRWaypoint.Region markerRegion =
                    LostTalesMapMarkerRegionResolver.resolve(
                            player.worldObj, record.toDefinition());
            LOTRPlayerData lotrData = LOTRLevelData.getData(player);
            if (markerRegion == null || lotrData == null
                    || !lotrData.isFTRegionUnlocked(markerRegion)) {
                return false;
            }
        }
        if (!record.isDiscoverable()) {
            return true;
        }
        LostTalesQuestPlayerData data =
                LostTalesQuestPlayerData.get(player);
        return data != null && data.isMarkerDiscovered(record.getId());
    }

    public static String resolveMarkerId(
            EntityPlayerMP player, LOTRAbstractWaypoint waypoint) {
        if (waypoint == null) {
            return "";
        }
        LostTalesMapMarkerRecord record = getSavedMarker(player, waypoint);
        if (record != null && record.getId() != null
                && record.getId().length() > 0) {
            return record.getId();
        }
        LostTalesMapMarkerDefinition marker =
                LostTalesMapMarkerWaypointRegistry
                        .getMarkerForWaypoint(waypoint);
        if (marker != null && marker.getId() != null
                && marker.getId().length() > 0) {
            return marker.getId();
        }
        if (waypoint instanceof LOTRWaypoint) {
            String code = waypoint.getCodeName();
            return code == null || code.length() == 0 ? ""
                    : LostTalesMapMarkerIdResolver.LOTR_WAYPOINT_PREFIX
                            + code.toLowerCase(java.util.Locale.ROOT);
        }
        return "";
    }

    public static boolean isAllowed(
            EntityPlayerMP player, LOTRAbstractWaypoint waypoint) {
        LostTalesMapMarkerRecord record =
                getSavedMarker(player, waypoint);
        if (record == null) {
            return LostTalesMapMarkerWaypointRegistry
                    .getMarkerForWaypoint(waypoint) == null;
        }
        return record.hasFastTravel()
                && record.getDimensionId() == player.dimension
                && hasVisited(player, record);
    }

    private static LostTalesMapMarkerRecord getSavedMarker(
            EntityPlayerMP player, LOTRAbstractWaypoint waypoint) {
        if (player == null || player.worldObj == null
                || waypoint == null) {
            return null;
        }
        com.ninuna.losttales.mapmarker.LostTalesMapMarkerWorldData data =
                LostTalesMapMarkerStorage.get(player.worldObj);
        if (waypoint instanceof LOTRCustomWaypoint) {
            LostTalesMapMarkerRecord byTravelId =
                    data.findByLotrTravelId(waypoint.getID());
            if (byTravelId != null) {
                return byTravelId;
            }
        }
        LostTalesMapMarkerDefinition marker =
                LostTalesMapMarkerWaypointRegistry
                        .getMarkerForWaypoint(waypoint);
        return marker == null ? null : data.getRecord(marker.getId());
    }
}
