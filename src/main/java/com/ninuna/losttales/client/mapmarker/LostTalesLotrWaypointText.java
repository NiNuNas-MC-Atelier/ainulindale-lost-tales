package com.ninuna.losttales.client.mapmarker;

import lotr.common.world.map.LOTRWaypoint;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.StatCollector;

// One place decides this, so a hidden name can't show in one pass and print in another.
public final class LostTalesLotrWaypointText {
    public static final String UNDISCOVERED_MAP_LABEL = "?";
    private static final String UNDISCOVERED_TITLE_KEY =
            "map.losttales.marker.undiscovered";
    private static final String UNDISCOVERED_HINT_KEY =
            "map.losttales.marker.undiscovered.hint";

    private LostTalesLotrWaypointText() {}

    public static boolean isUndiscovered(LostTalesMapMarkerData marker) {
        return LostTalesClientMapMarkerVisibility
                .isUndiscoveredRegionVisible(marker);
    }

    public static String resolveMapLabel(
            LostTalesMapMarkerData marker, String discoveredName) {
        return isUndiscovered(marker)
                ? UNDISCOVERED_MAP_LABEL : trim(discoveredName);
    }

    public static String resolveTitle(
            LostTalesMapMarkerData marker, String discoveredName) {
        return isUndiscovered(marker)
                ? translate(UNDISCOVERED_TITLE_KEY)
                : trim(discoveredName);
    }

    public static String resolveTooltipBody(
            LostTalesMapMarkerData marker, EntityPlayer player) {
        return isUndiscovered(marker)
                ? translate(UNDISCOVERED_HINT_KEY)
                : resolveDescription(marker, player);
    }

    public static String resolveDescription(
            LostTalesMapMarkerData marker, EntityPlayer player) {
        if (marker == null) {
            return "";
        }
        return resolveDescription(
                marker.getDescription(), marker.getLotrWaypointId(), player);
    }

    public static String resolveDescription(
            String configuredDescription, String lotrWaypointId,
            EntityPlayer player) {
        String configured = trim(configuredDescription);
        if (configured.length() > 0) {
            return configured;
        }
        String waypointId = trim(lotrWaypointId);
        if (waypointId.length() == 0) {
            return configured;
        }
        try {
            LOTRWaypoint waypoint = LOTRWaypoint.waypointForName(
                    waypointId);
            String nativeLore = waypoint == null
                    ? "" : trim(waypoint.getLoreText(player));
            return nativeLore.length() == 0 ? configured : nativeLore;
        } catch (RuntimeException ignored) {
            return configured;
        }
    }

    private static String translate(String key) {
        String translated = StatCollector.translateToLocal(key);
        return translated == null || translated.equals(key)
                ? "" : translated;
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
