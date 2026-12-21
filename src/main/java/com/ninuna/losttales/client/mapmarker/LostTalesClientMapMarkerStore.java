package com.ninuna.losttales.client.mapmarker;

import com.ninuna.losttales.mapmarker.LostTalesMapMarkerDefinition;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerNames;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerSnapshotAssembly;
import com.ninuna.losttales.util.LostTalesLog;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.resources.IResourceManager;

public final class LostTalesClientMapMarkerStore {
    private static volatile List<LostTalesMapMarkerData> decorativeMarkers =
            Collections.emptyList();
    private static volatile LostTalesClientMapMarkerIndex.Snapshot
            decorativeSnapshot =
                    LostTalesClientMapMarkerIndex
                            .createDecorativeSnapshot(decorativeMarkers);
    private static final LostTalesClientMapMarkerIndex INDEX =
            new LostTalesClientMapMarkerIndex();
    private static final LostTalesMapMarkerSnapshotAssembly SERVER_PARTS =
            new LostTalesMapMarkerSnapshotAssembly();

    static {
        INDEX.replaceWorldMarkers(decorativeMarkers);
    }

    private LostTalesClientMapMarkerStore() {}

    public static List<LostTalesMapMarkerData> getSharedMarkers() {
        return getAllMarkers();
    }

    public static List<LostTalesMapMarkerData> getAllMarkers() {
        return INDEX.getPersistentSnapshot().getAllMarkers();
    }

    public static List<LostTalesMapMarkerData> getMapMarkers(
            Collection<LostTalesMapMarkerData> fellowshipMarkers) {
        return INDEX.getMapSnapshot(fellowshipMarkers).getAllMarkers();
    }

    public static List<LostTalesMapMarkerData> getDecorativeMarkers() {
        return decorativeMarkers;
    }

    public static LostTalesMapMarkerData getSharedMarker(String markerId) {
        if (markerId == null || markerId.length() == 0) {
            return null;
        }
        return INDEX.getPersistentSnapshot().findById(markerId);
    }

    static Object getSnapshotIdentity() {
        return INDEX.getPersistentSnapshot();
    }

    static LostTalesMapMarkerData findMappedWaypointMarker(
            String waypointCode, String waypointDisplay,
            int worldX, int worldZ) {
        return findMappedWaypointMarker(
                INDEX.getPersistentSnapshot(),
                waypointCode, waypointDisplay,
                worldX, worldZ);
    }

    static boolean hasDecorativeWaypointMapping(
            String waypointCode, String waypointDisplay,
            int worldX, int worldZ) {
        return findMappedWaypointMarker(
                decorativeSnapshot, waypointCode, waypointDisplay,
                worldX, worldZ) != null;
    }

    private static LostTalesMapMarkerData findMappedWaypointMarker(
            LostTalesClientMapMarkerIndex.Snapshot snapshot,
            String waypointCode, String waypointDisplay,
            int worldX, int worldZ) {
        return snapshot == null ? null
                : snapshot.findMappedWaypointMarker(
                        waypointCode, waypointDisplay,
                        worldX, worldZ);
    }

    public static boolean hasSharedMarker(String markerId) {
        return getSharedMarker(markerId) != null;
    }

    public static synchronized void reloadFromResources(IResourceManager resourceManager) {
        List<LostTalesMapMarkerData> loaded = LostTalesMapMarkerResourceLoader.loadSharedMarkers(resourceManager);
        if (loaded.isEmpty()) {
            LostTalesLog.warning("Could not read any map markers from the map_markers files."
                    + " The map and compass show none of the bundled places.");
        }
        decorativeMarkers = Collections.unmodifiableList(
                new ArrayList<LostTalesMapMarkerData>(loaded));
        decorativeSnapshot = LostTalesClientMapMarkerIndex
                .createDecorativeSnapshot(decorativeMarkers);
        INDEX.replaceWorldMarkers(decorativeMarkers);
    }

    public static synchronized void setGiverMarkers(Collection<LostTalesMapMarkerDefinition> markers) {
        Map<String, LostTalesMapMarkerData> byId = new LinkedHashMap<String, LostTalesMapMarkerData>();
        if (markers != null) {
            for (LostTalesMapMarkerDefinition marker : markers) {
                LostTalesMapMarkerData data = toClientMarker(marker);
                if (data != null) {
                    byId.put(data.getId(), data);
                }
            }
        }
        INDEX.replaceQuestMarkers(byId.values());
    }

    public static synchronized void acceptServerPart(int sequence,
            int index, int total,
            Collection<LostTalesMapMarkerDefinition> markers) {
        List<LostTalesMapMarkerDefinition> whole =
                SERVER_PARTS.accept(sequence, index, total, markers);
        if (whole != null) {
            setServerMarkers(whole);
        }
    }

    public static synchronized void forgetServerParts() {
        SERVER_PARTS.clear();
    }

    public static synchronized void setServerMarkers(
            Collection<LostTalesMapMarkerDefinition> markers) {
        Map<String, LostTalesMapMarkerData> byId =
                new LinkedHashMap<String, LostTalesMapMarkerData>();
        if (markers != null) {
            for (LostTalesMapMarkerDefinition marker : markers) {
                LostTalesMapMarkerData data = toClientMarker(marker);
                if (data != null) {
                    byId.put(data.getId(), data);
                }
            }
        }
        INDEX.replaceWorldMarkers(byId.values());
    }

    public static synchronized void clearGiverMarkers() {
        INDEX.replacePersistentMarkers(
                decorativeMarkers,
                Collections.<LostTalesMapMarkerData>emptyList());
    }

    private static LostTalesMapMarkerData toClientMarker(LostTalesMapMarkerDefinition marker) {
        if (marker == null || marker.getId() == null || marker.getId().length() == 0) {
            return null;
        }
        String name = marker.getName() == null || marker.getName().length() == 0
                ? (marker.getNamedAfter().length() > 0 ? "" : marker.getId())
                : marker.getName();
        String nameKey = LostTalesMapMarkerNames.isBundledName(
                marker.getId(), marker.getName())
                ? LostTalesMapMarkerNames.nameKey(marker.getId()) : "";
        String descriptionKey = LostTalesMapMarkerNames.isBundledDescription(
                marker.getId(), marker.getDescription())
                ? LostTalesMapMarkerNames.descriptionKey(marker.getId()) : "";
        String icon = marker.getIconName() == null || marker.getIconName().length() == 0 ? "quest" : marker.getIconName();
        String color = marker.getColorName() == null || marker.getColorName().length() == 0 ? "white" : marker.getColorName();
        return new LostTalesMapMarkerData(
                marker.getId(),
                name,
                icon,
                color,
                marker.getCategoryName(),
                marker.getDescription(),
                marker.hasFastTravel(),
                marker.getDimensionId(),
                marker.getX(),
                marker.getY(),
                marker.getZ(),
                marker.getCompassFadeInRadius(),
                marker.getDiscoveryRadius(),
                marker.isHiddenUntilDiscovered(),
                marker.isDiscoverable(),
                marker.requiresRegionUnlock(),
                marker.hasWaystone(),
                marker.getPriority(),
                marker.getSource(),
                nameKey,
                descriptionKey,
                marker.getNamedAfter()
        );
    }
}
