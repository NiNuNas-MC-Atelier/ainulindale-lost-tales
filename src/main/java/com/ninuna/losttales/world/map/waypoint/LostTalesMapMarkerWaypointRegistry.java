package com.ninuna.losttales.world.map.waypoint;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerCatalog;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerDefinition;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerNames;
import com.ninuna.losttales.quest.LostTalesQuestMarkerHelper;
import com.ninuna.losttales.util.LostTalesUtil;
import cpw.mods.fml.common.FMLLog;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lotr.common.LOTRDimension;
import lotr.common.fac.LOTRFaction;
import lotr.common.world.map.LOTRAbstractWaypoint;
import lotr.common.world.map.LOTRWaypoint;

// Registered as normal public LOTRWaypoint entries, not LOTRCustomWaypoint. Only new discoverable
// waypoints need a private region.
// Only bundled markers register, on every side, since a client wouldn't have a waypoint a server's
// own file made.
public final class LostTalesMapMarkerWaypointRegistry {
    private static final String LOTR_WAYPOINT_MARKER_PREFIX = "lotr:waypoint:";
    private static final Map<String, LOTRWaypoint.Region> REGIONS_BY_MARKER_ID = new LinkedHashMap<String, LOTRWaypoint.Region>();
    private static final Map<String, LOTRWaypoint> WAYPOINTS_BY_MARKER_ID = new LinkedHashMap<String, LOTRWaypoint>();
    private static final Set<String> PRIVATE_REGION_MARKER_IDS =
            new LinkedHashSet<String>();
    private static boolean registered;

    private LostTalesMapMarkerWaypointRegistry() {}

    public static synchronized void initAndRegisterWaypoints() {
        if (registered) {
            return;
        }

        LostTalesMapMarkerCatalog.ensureLoaded();
        for (LostTalesMapMarkerDefinition marker : LostTalesMapMarkerCatalog.getBundledMarkers()) {
            registerMarkerWaypoint(marker);
        }
        registered = true;
    }

    public static synchronized LOTRWaypoint.Region getRegionForMarker(String markerId) {
        initAndRegisterWaypoints();
        return REGIONS_BY_MARKER_ID.get(LostTalesQuestMarkerHelper.normalizeMarkerId(markerId));
    }

    public static synchronized LostTalesMapMarkerDefinition getMarkerForWaypoint(
            LOTRAbstractWaypoint waypoint) {
        if (waypoint == null) {
            return null;
        }
        initAndRegisterWaypoints();
        for (Map.Entry<String, LOTRWaypoint> entry
                : WAYPOINTS_BY_MARKER_ID.entrySet()) {
            if (entry.getValue() == waypoint) {
                return LostTalesMapMarkerCatalog.getBundledMarker(entry.getKey());
            }
        }

        String code = normalizeWaypointKey(waypoint.getCodeName());
        for (LostTalesMapMarkerDefinition marker
                : LostTalesMapMarkerCatalog.getBundledMarkers()) {
            if (matchesWaypoint(marker, waypoint, code)) {
                return marker;
            }
        }
        return null;
    }

    static boolean matchesWaypoint(
            LostTalesMapMarkerDefinition marker,
            LOTRAbstractWaypoint waypoint) {
        return matchesWaypoint(
                marker, waypoint,
                waypoint == null ? ""
                        : normalizeWaypointKey(
                                waypoint.getCodeName()));
    }

    private static boolean matchesWaypoint(
            LostTalesMapMarkerDefinition marker,
            LOTRAbstractWaypoint waypoint, String waypointCode) {
        if (marker == null || waypoint == null) {
            return false;
        }
        String markerCode = normalizeWaypointKey(
                marker.getLotrWaypointId());
        return markerCode.length() > 0
                ? markerCode.equals(waypointCode)
                : Math.abs(marker.getX()
                        - waypoint.getXCoord()) <= 0.5D
                    && Math.abs(marker.getZ()
                        - waypoint.getZCoord()) <= 0.5D;
    }

    public static boolean isExistingLotrWaypointMarker(LostTalesMapMarkerDefinition marker) {
        if (marker == null) {
            return false;
        }
        String code = marker.getLotrWaypointId();
        if (code != null && code.length() > 0) {
            return true;
        }
        String id = marker.getId();
        return id != null && id.startsWith(LOTR_WAYPOINT_MARKER_PREFIX);
    }

    private static void registerMarkerWaypoint(LostTalesMapMarkerDefinition marker) {
        if (marker == null || !marker.hasFastTravel()) {
            return;
        }
        if (marker.getDimensionId() != LOTRDimension.MIDDLE_EARTH.dimensionID) {
            return;
        }
        String markerId = LostTalesQuestMarkerHelper.normalizeMarkerId(marker.getId());
        if (markerId.length() == 0 || WAYPOINTS_BY_MARKER_ID.containsKey(markerId)) {
            return;
        }

        if (isExistingLotrWaypointMarker(marker)) {
            bindExistingWaypoint(markerId, marker);
            return;
        }

        String enumBase = LostTalesMapMarkerNames.waypointCode(markerId);
        try {
            // Discoverable markers get a private region that unlocks on discovery. Others use their
            // normal biome or faction region, so LOTR's visited-region rule handles them.
            LOTRWaypoint.Region region =
                    resolveInheritedRegion(marker);
            if (region == null) {
                region = LostTalesUtil.addWaypointRegion(
                        enumBase + "_REGION");
                PRIVATE_REGION_MARKER_IDS.add(markerId);
                if (!marker.isDiscoverable()
                        && marker.requiresRegionUnlock()) {
                    FMLLog.warning("[%s] Non-discoverable marker %s has no LOTR biome or"
                            + " faction region, so it stays locked",
                            LostTalesMetaData.MOD_ID, markerId);
                }
            }
            LOTRWaypoint waypoint = LostTalesUtil.addWaypoint(
                    enumBase,
                    region,
                    LOTRFaction.UNALIGNED,
                    LostTalesMapCoordinateHelper
                            .worldToMapImageX(marker.getX()),
                    LostTalesMapCoordinateHelper
                            .worldToMapImageZ(marker.getZ()),
                    shouldHideGeneratedWaypoint(marker)
            );
            REGIONS_BY_MARKER_ID.put(markerId, region);
            WAYPOINTS_BY_MARKER_ID.put(markerId, waypoint);
        } catch (RuntimeException e) {
            FMLLog.warning("[%s] Could not register the LOTR waypoint of map marker %s: %s",
                    LostTalesMetaData.MOD_ID, markerId, e.getMessage());
        }
    }

    private static void bindExistingWaypoint(
            String markerId, LostTalesMapMarkerDefinition marker) {
        String code = marker.getLotrWaypointId();
        LOTRWaypoint waypoint = resolveExistingWaypoint(marker);
        if (waypoint == null) {
            FMLLog.warning("[%s] Map marker %s names a missing LOTR waypoint %s",
                    LostTalesMetaData.MOD_ID, markerId, code);
            return;
        }
        WAYPOINTS_BY_MARKER_ID.put(markerId, waypoint);
        LOTRWaypoint.Region region = LostTalesMapMarkerRegionResolver
                .resolveWaypointRegion(waypoint);
        if (region != null) {
            REGIONS_BY_MARKER_ID.put(markerId, region);
        } else {
            FMLLog.warning("[%s] LOTR waypoint %s for map marker %s has no region",
                    LostTalesMetaData.MOD_ID, code, markerId);
        }
    }

    static LOTRWaypoint resolveExistingWaypoint(
            LostTalesMapMarkerDefinition marker) {
        if (marker == null) {
            return null;
        }
        String code = marker.getLotrWaypointId();
        return code == null || code.length() == 0
                ? null : LOTRWaypoint.waypointForName(code);
    }

    static LOTRWaypoint.Region resolveInheritedRegion(
            LostTalesMapMarkerDefinition marker) {
        return marker != null && !marker.isDiscoverable()
                && marker.requiresRegionUnlock()
                ? LostTalesMapMarkerRegionResolver.resolve(marker) : null;
    }

    static boolean usesPrivateRegion(LostTalesMapMarkerDefinition marker) {
        if (marker == null || !marker.hasFastTravel()) {
            return false;
        }
        if (isExistingLotrWaypointMarker(marker)) {
            return !marker.requiresRegionUnlock();
        }
        initAndRegisterWaypoints();
        String markerId = LostTalesQuestMarkerHelper.normalizeMarkerId(
                marker.getId());
        if (REGIONS_BY_MARKER_ID.containsKey(markerId)) {
            return PRIVATE_REGION_MARKER_IDS.contains(markerId);
        }
        // Markers made in game aren't in the bundled registry, so their private-region rule is kept
        // here.
        return marker.isDiscoverable()
                || !marker.requiresRegionUnlock();
    }

    static boolean shouldHideGeneratedWaypoint(
            LostTalesMapMarkerDefinition marker) {
        return marker != null && marker.isDiscoverable();
    }

    private static String normalizeWaypointKey(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }
}
