package com.ninuna.losttales.gui.hud.layout;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

// Each panel is placed by {across, down}, a share of the room its box can move in. A bundled
// layout's name and description are lang lines under its id.
public final class HudLayout {
    private final String id;
    private final String name;
    private final String description;
    private final Map<String, int[]> places;

    public HudLayout(String id, String name, String description,
                     Map<String, int[]> places) {
        this.id = id == null ? "" : id;
        this.name = name == null ? "" : name;
        this.description = description == null ? "" : description;
        Map<String, int[]> copied = new LinkedHashMap<String, int[]>();
        if (places != null) {
            for (Map.Entry<String, int[]> place : places.entrySet()) {
                copied.put(place.getKey(), place.getValue().clone());
            }
        }
        this.places = Collections.unmodifiableMap(copied);
    }

    public String getId() {
        return this.id;
    }

    public String getName() {
        return this.name;
    }

    public String getDescription() {
        return this.description;
    }

    public Map<String, int[]> getPlaces() {
        return this.places;
    }

    public int[] place(String panel) {
        int[] place = this.places.get(panel);
        return place == null ? null : place.clone();
    }
}
