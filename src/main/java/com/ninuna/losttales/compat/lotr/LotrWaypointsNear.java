package com.ninuna.losttales.compat.lotr;

import com.ninuna.losttales.mapmarker.LostTalesMapMarkerDefinition;
import com.ninuna.losttales.util.LostTalesLog;
import com.ninuna.losttales.world.map.waypoint.LostTalesMapMarkerWaypointRegistry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lotr.common.LOTRDimension;
import lotr.common.world.map.LOTRWaypoint;
import net.minecraft.entity.player.EntityPlayer;

// Named as deed files name them (lotr:BREE). LOTR's waypoints don't move, so they're filed once in
// a grid and a look only reads the cells around the player. Waypoints LOTR holds for the mod's map
// markers are left out.
public final class LotrWaypointsNear {
    static final int CELL = 256;
    static final double MAX_RADIUS = 1024.0D;

    private LotrWaypointsNear() {}

    public static List<String> near(EntityPlayer player, double radius) {
        if (player == null || player.dimension != LOTRDimension.MIDDLE_EARTH.dimensionID) {
            return Collections.<String>emptyList();
        }
        return Filed.GRID.near(player.posX, player.posZ, radius);
    }

    private static final class Filed {
        static final Grid GRID = Grid.of(lotrWaypoints());
    }

    // A waypoint that can't be told apart is left out, and the log says how many.
    static List<LOTRWaypoint> lotrWaypoints() {
        List<LOTRWaypoint> waypoints = new ArrayList<LOTRWaypoint>();
        int unread = 0;
        RuntimeException last = null;
        for (LOTRWaypoint waypoint : LOTRWaypoint.values()) {
            try {
                if (waypoint != null && !standsForMarker(waypoint)) {
                    waypoints.add(waypoint);
                }
            } catch (RuntimeException failed) {
                unread++;
                last = failed;
            }
        }
        if (unread > 0) {
            LostTalesLog.warning("%d LOTR waypoints could not be told apart from the mod's map"
                    + " markers and give no Lore (%s)", Integer.valueOf(unread), last);
        }
        return waypoints;
    }

    private static boolean standsForMarker(LOTRWaypoint waypoint) {
        LostTalesMapMarkerDefinition marker =
                LostTalesMapMarkerWaypointRegistry.getMarkerForWaypoint(waypoint);
        return marker != null
                && !LostTalesMapMarkerWaypointRegistry.isExistingLotrWaypointMarker(marker);
    }

    static final class Grid {
        private final Map<Long, List<Spot>> cells = new HashMap<Long, List<Spot>>();

        static Grid of(List<LOTRWaypoint> waypoints) {
            Grid grid = new Grid();
            for (LOTRWaypoint waypoint : waypoints) {
                grid.file(LotrDeedPlaces.PREFIX + waypoint.name(),
                        waypoint.getXCoord() + 0.5D, waypoint.getZCoord() + 0.5D);
            }
            return grid;
        }

        private void file(String id, double x, double z) {
            Long key = Long.valueOf(key(cell(x), cell(z)));
            List<Spot> spots = this.cells.get(key);
            if (spots == null) {
                spots = new ArrayList<Spot>(2);
                this.cells.put(key, spots);
            }
            spots.add(new Spot(id, x, z));
        }

        List<String> near(double x, double z, double radius) {
            List<String> near = new ArrayList<String>();
            if (!(radius > 0.0D)) {
                return near;
            }
            double reach = Math.min(radius, MAX_RADIUS);
            double reachSquared = reach * reach;
            int fromX = cell(x - reach);
            int toX = cell(x + reach);
            int fromZ = cell(z - reach);
            int toZ = cell(z + reach);
            for (int cellX = fromX; cellX <= toX; cellX++) {
                for (int cellZ = fromZ; cellZ <= toZ; cellZ++) {
                    List<Spot> spots = this.cells.get(Long.valueOf(key(cellX, cellZ)));
                    if (spots == null) {
                        continue;
                    }
                    for (Spot spot : spots) {
                        double dx = x - spot.x;
                        double dz = z - spot.z;
                        if (dx * dx + dz * dz <= reachSquared) {
                            near.add(spot.id);
                        }
                    }
                }
            }
            return near;
        }

        private static int cell(double coordinate) {
            return (int) Math.floor(coordinate / CELL);
        }

        private static long key(int cellX, int cellZ) {
            return ((long) cellX << 32) | (cellZ & 0xFFFFFFFFL);
        }
    }

    private static final class Spot {
        final String id;
        final double x;
        final double z;

        Spot(String id, double x, double z) {
            this.id = id;
            this.x = x;
            this.z = z;
        }
    }
}
