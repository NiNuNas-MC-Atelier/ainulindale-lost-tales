package com.ninuna.losttales.world.biome.gen;

// Each line drops by a column's rock depth, so the bands follow LOTR's stone noise instead of lying
// level.
public final class MoonElfMountainBands {

    public enum Band {
        SOIL,
        ROCK,
        ICE_CAP
    }

    public static final int ROCK_LINE = 88;
    public static final int ICE_LINE = 118;

    private MoonElfMountainBands() {
    }

    public static Band bandAt(int y, int rockDepth) {
        if (y >= ICE_LINE - rockDepth) {
            return Band.ICE_CAP;
        }
        if (y >= ROCK_LINE - rockDepth) {
            return Band.ROCK;
        }
        return Band.SOIL;
    }

    public static int lowestBare(int rockDepth) {
        return Math.max(0, ROCK_LINE - rockDepth);
    }
}
