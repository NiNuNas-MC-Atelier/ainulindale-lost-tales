package com.ninuna.losttales.world.map.waypoint;

import lotr.common.world.genlayer.LOTRGenLayerWorld;

public final class LostTalesMapCoordinateHelper {
    private static final double MAP_X_ORIGIN = 810.0D;
    private static final double MAP_Z_ORIGIN = 730.0D;
    private static final double BLOCK_CENTER_OFFSET = 0.5D;

    private LostTalesMapCoordinateHelper() {}

    // Skips the rounding in LOTRWaypoint.worldToMapX. LOTR's waypoint constructors take a double,
    // so keeping the fraction avoids 128 block grid snapping.
    public static double worldToMapImageX(double worldX) {
        return worldX / (double) LOTRGenLayerWorld.scale
                - BLOCK_CENTER_OFFSET + MAP_X_ORIGIN;
    }

    public static double worldToMapImageZ(double worldZ) {
        return worldZ / (double) LOTRGenLayerWorld.scale
                - BLOCK_CENTER_OFFSET + MAP_Z_ORIGIN;
    }

    // Half a map pixel off #worldToMapImageX on purpose. LOTR draws a waypoint in the middle of its
    // cell, 64 blocks from where it's defined. Anything aimed at what's on screen, like the map
    // camera, uses this.
    public static double worldToRenderedMapImageX(double worldX) {
        return worldX / (double) LOTRGenLayerWorld.scale + MAP_X_ORIGIN;
    }

    public static double worldToRenderedMapImageZ(double worldZ) {
        return worldZ / (double) LOTRGenLayerWorld.scale + MAP_Z_ORIGIN;
    }

    // Rounded to a block exactly as LOTR rounds the coordinate under the pointer, so both name the
    // same block.
    public static int renderedMapImageXToWorld(double mapImageX) {
        return Math.round((float)((mapImageX - MAP_X_ORIGIN)
                * (double) LOTRGenLayerWorld.scale));
    }

    public static int renderedMapImageZToWorld(double mapImageZ) {
        return Math.round((float)((mapImageZ - MAP_Z_ORIGIN)
                * (double) LOTRGenLayerWorld.scale));
    }
}
