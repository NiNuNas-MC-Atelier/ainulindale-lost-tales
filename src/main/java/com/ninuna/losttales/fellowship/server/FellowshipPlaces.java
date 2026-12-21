package com.ninuna.losttales.fellowship.server;

// Only while the fellowship shows members on the map, and never for a member who is hidden or hides
// on LOTR's map.
public final class FellowshipPlaces {

    private FellowshipPlaces() {}

    public static boolean shared(boolean ruleOn, boolean concealed, boolean hidden) {
        return ruleOn && !concealed && !hidden;
    }
}
