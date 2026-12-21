package com.ninuna.losttales.world.map.waypoint;

import com.ninuna.losttales.mapmarker.LostTalesMapMarkerCatalog;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerDefinition;
import com.ninuna.losttales.quest.LostTalesQuestMarkerHelper;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import lotr.common.LOTRLevelData;
import lotr.common.LOTRPlayerData;
import lotr.common.world.map.LOTRWaypoint;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;

public final class LostTalesMapMarkerWaypointUnlockHelper {
    private LostTalesMapMarkerWaypointUnlockHelper() {}

    public static boolean unlockWaypointForDiscoveredMarker(EntityPlayer player, LostTalesMapMarkerDefinition marker) {
        if (!(player instanceof EntityPlayerMP) || marker == null
                || !marker.hasFastTravel() || !marker.isDiscoverable()) {
            return false;
        }
        LOTRWaypoint.Region region =
                LostTalesMapMarkerWaypointRegistry.getRegionForMarker(
                        marker.getId());
        if (region == null) {
            return false;
        }

        LOTRPlayerData lotrData = LOTRLevelData.getData(player);
        if (lotrData == null || lotrData.isFTRegionUnlocked(region)) {
            return false;
        }
        lotrData.unlockFTRegion(region);
        return true;
    }

    public static BitSet unlockedRegions(EntityPlayer player) {
        BitSet unlocked = new BitSet();
        LOTRPlayerData lotrData = player == null ? null : LOTRLevelData.getData(player);
        if (lotrData == null) {
            return unlocked;
        }
        LOTRWaypoint.Region[] regions = LOTRWaypoint.Region.values();
        for (int index = 0; index < regions.length; index++) {
            if (lotrData.isFTRegionUnlocked(regions[index])) {
                unlocked.set(index);
            }
        }
        return unlocked;
    }

    // Native regions stay untouched.
    public static boolean reconcileBundledWaypointRegions(
            EntityPlayerMP player, Set<String> discoveredMarkerIds) {
        if (player == null || player.worldObj == null || player.worldObj.isRemote) {
            return false;
        }

        LOTRPlayerData lotrData = LOTRLevelData.getData(player);
        if (lotrData == null) {
            return false;
        }

        Map<LOTRWaypoint.Region, Boolean> desiredRegions =
                new LinkedHashMap<LOTRWaypoint.Region, Boolean>();
        for (LostTalesMapMarkerDefinition marker :
                LostTalesMapMarkerCatalog.getBundledMarkers()) {
            // Native regions belong to LOTR and are used as they are.
            if (!LostTalesMapMarkerWaypointRegistry
                    .usesPrivateRegion(marker)) {
                continue;
            }
            LOTRWaypoint.Region region =
                    LostTalesMapMarkerWaypointRegistry.getRegionForMarker(
                            marker.getId());
            if (region == null) {
                continue;
            }
            String markerId = LostTalesQuestMarkerHelper.normalizeMarkerId(marker.getId());
            boolean discovered = !marker.isDiscoverable()
                    || discoveredMarkerIds != null
                    && discoveredMarkerIds.contains(markerId);
            LOTRWaypoint.Region locationRegion =
                    LostTalesMapMarkerRegionResolver.resolve(
                            player.worldObj, marker);
            boolean locationRegionUnlocked = locationRegion != null
                    && lotrData.isFTRegionUnlocked(locationRegion);
            boolean shouldBeUnlocked = shouldUnlockPrivateRegion(
                    marker, discovered, locationRegionUnlocked);
            Boolean existing = desiredRegions.get(region);
            desiredRegions.put(region,
                    Boolean.valueOf(shouldBeUnlocked
                            || Boolean.TRUE.equals(existing)));
        }

        boolean changed = false;
        for (Map.Entry<LOTRWaypoint.Region, Boolean> entry :
                desiredRegions.entrySet()) {
            LOTRWaypoint.Region region = entry.getKey();
            boolean shouldBeUnlocked = entry.getValue().booleanValue();
            boolean isUnlocked = lotrData.isFTRegionUnlocked(region);
            if (shouldBeUnlocked && !isUnlocked) {
                lotrData.unlockFTRegion(region);
                changed |= lotrData.isFTRegionUnlocked(region);
            } else if (!shouldBeUnlocked && isUnlocked) {
                lotrData.lockFTRegion(region);
                changed |= !lotrData.isFTRegionUnlocked(region);
            }
        }
        if (changed) {
            LOTRLevelData.saveData(player.getUniqueID());
        }
        return changed;
    }

    static boolean shouldUnlockPrivateRegion(
            LostTalesMapMarkerDefinition marker, boolean discovered,
            boolean locationRegionUnlocked) {
        if (marker == null || !marker.hasFastTravel()) {
            return false;
        }
        boolean discoveryRequirementMet = !marker.isDiscoverable()
                || discovered;
        boolean regionRequirementMet = !marker.requiresRegionUnlock()
                || locationRegionUnlocked;
        return discoveryRequirementMet && regionRequirementMet;
    }

}
