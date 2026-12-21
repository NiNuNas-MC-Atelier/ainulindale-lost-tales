package com.ninuna.losttales.client.mapmarker;

import com.ninuna.losttales.gui.hud.compass.marker.LostTalesCompassMarkerIcon;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class LostTalesMapCustomWaypoint {
    static final String PERSONAL_KEY = "map.losttales.marker.personal_waypoint";
    static final String SHARED_KEY = "map.losttales.marker.shared_waypoint";

    private final int id;
    private final String name;
    private final boolean shared;
    private final boolean hidden;
    private final int dimension;
    private final int x;
    private final int y;
    private final int z;

    public LostTalesMapCustomWaypoint(int id, String name, boolean shared,
                                      boolean hidden, int dimension,
                                      int x, int y, int z) {
        this.id = id;
        this.name = name == null ? "" : name.trim();
        this.shared = shared;
        this.hidden = shared && hidden;
        this.dimension = dimension;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    String getName() {
        return this.name;
    }

    boolean isShared() {
        return this.shared;
    }

    boolean isListed(boolean hiddenShown) {
        return this.name.length() > 0 && (!this.hidden || hiddenShown);
    }

    String kindKey() {
        return this.shared ? SHARED_KEY : PERSONAL_KEY;
    }

    LostTalesMapMarkerData marker() {
        return new LostTalesMapMarkerData(
                (this.shared
                        ? LostTalesLotrMapMarkerIconOverlay.SHARED_WAYPOINT_ID_PREFIX
                        : LostTalesLotrMapMarkerIconOverlay.PERSONAL_WAYPOINT_ID_PREFIX)
                        + this.id,
                this.name,
                LostTalesCompassMarkerIcon.PERSONAL.name(),
                LostTalesCustomWaypointStyle.getColor(this.name, this.shared),
                "",
                LostTalesCustomWaypointStyle.getNote(this.name),
                true,
                this.dimension,
                this.x, this.y, this.z,
                0.0D, 0.0D, false, false);
    }
}
