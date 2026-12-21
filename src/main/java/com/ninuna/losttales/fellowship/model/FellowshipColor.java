package com.ninuna.losttales.fellowship.model;

import com.ninuna.losttales.gui.style.LostTalesColors;

public enum FellowshipColor {
    GREEN(0, "green", LostTalesColors.MEADOW_GREEN),
    YELLOW(1, "yellow", LostTalesColors.HONEY),
    PURPLE(2, "purple", LostTalesColors.ORCHID),
    BLUE(3, "blue", LostTalesColors.SEAFOAM),
    ORANGE(4, "orange", LostTalesColors.APRICOT),
    RED(5, "red", LostTalesColors.SALMON),
    TEAL(6, "teal", LostTalesColors.TEAL),
    ROSE(7, "rose", LostTalesColors.ROSE_BEIGE);

    private final int networkId;
    private final String id;
    private final int rgb;

    FellowshipColor(int networkId, String id, int paletteEntry) {
        this.networkId = networkId;
        this.id = id;
        this.rgb = LostTalesColors.rgb(paletteEntry);
    }

    public int getRgb() {
        return this.rgb;
    }

    public String getTint() {
        return String.format("#%06X", Integer.valueOf(this.rgb));
    }

    public int getNetworkId() {
        return this.networkId;
    }

    public String getId() {
        return this.id;
    }

    public static FellowshipColor fromNetworkId(int networkId) {
        for (FellowshipColor color : values()) {
            if (color.networkId == networkId) {
                return color;
            }
        }
        return null;
    }

    public static FellowshipColor fromId(String id) {
        if (id != null) {
            for (FellowshipColor color : values()) {
                if (color.id.equalsIgnoreCase(id.trim())) {
                    return color;
                }
            }
        }
        return null;
    }
}
