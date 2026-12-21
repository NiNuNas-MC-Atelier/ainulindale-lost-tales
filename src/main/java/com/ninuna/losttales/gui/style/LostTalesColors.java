package com.ninuna.losttales.gui.style;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

// One palette, Nanner Pancakes (32 colours, from the swatch in the assets repo). Every colour drawn
// must be one of these, with optional alpha. No client-only dependencies, so the server can use it
// too.
public final class LostTalesColors {

    public static final int SEAFOAM = 0xFFA0DDD3;
    public static final int TEAL = 0xFF6FB0B7;
    public static final int STEEL_BLUE = 0xFF577F9D;
    public static final int SLATE_BLUE = 0xFF4A5786;
    public static final int INDIGO = 0xFF3E3B66;
    public static final int DUSK_VIOLET = 0xFF392945;
    public static final int PLUM_BLACK = 0xFF2D1E2F;
    public static final int PLUM_DARK = 0xFF452E3F;
    public static final int PLUM_GRAY = 0xFF5D4550;
    public static final int MAUVE = 0xFF7B6268;
    public static final int ROSE_GRAY = 0xFF9C807E;
    public static final int ROSE_BEIGE = 0xFFC3A79C;
    public static final int SAND = 0xFFDBC9B4;
    public static final int IVORY = 0xFFFCECD1;
    public static final int MEADOW_GREEN = 0xFFAAD795;
    public static final int FERN_GREEN = 0xFF64B082;
    public static final int SEA_GREEN = 0xFF488885;
    public static final int HARBOR_BLUE = 0xFF3F5B74;
    public static final int PARCHMENT = 0xFFEBC8A7;
    public static final int TAN = 0xFFD3A084;
    public static final int CLAY = 0xFFB87E6C;
    public static final int RUST = 0xFF8F5252;
    public static final int MAROON = 0xFF6A3948;
    public static final int SALMON = 0xFFC57F79;
    public static final int ORCHID = 0xFFAB597D;
    public static final int MULBERRY = 0xFF7C3D64;
    public static final int DARK_MULBERRY = 0xFF4E2B45;
    public static final int WINE = 0xFF7A3B4F;
    public static final int CRIMSON = 0xFFA94B54;
    public static final int CORAL = 0xFFD8725E;
    public static final int APRICOT = 0xFFF09F71;
    public static final int HONEY = 0xFFF7CF91;

    public static final int TEXT = SAND;
    public static final int TEXT_BRIGHT = IVORY;
    public static final int TEXT_MUTED = ROSE_GRAY;
    public static final int TEXT_DIM = MAUVE;
    public static final int GOLD = HONEY;
    public static final int GOLD_DARK = CLAY;
    public static final int BLUE = SEAFOAM;
    public static final int GREEN = MEADOW_GREEN;
    public static final int RED = SALMON;
    public static final int PURPLE = ORCHID;
    public static final int MOTION_LAB_TONE = SLATE_BLUE;
    public static final int CONSOLE_TONE = ROSE_GRAY;

    public static final int HUD_LABEL = IVORY;
    public static final int HUD_SHADOW = PLUM_BLACK;
    public static final float SHADOW_OPACITY = 2.0F / 3.0F;
    public static final int SHADOW_ALPHA = Math.round(255.0F * SHADOW_OPACITY);

    public static final int BLACK_SHADOW = withAlpha(PLUM_BLACK, SHADOW_ALPHA);

    private static final String[] PALETTE_NAMES = {
            "SEAFOAM", "TEAL", "STEEL_BLUE", "SLATE_BLUE", "INDIGO",
            "DUSK_VIOLET", "PLUM_BLACK", "PLUM_DARK", "PLUM_GRAY", "MAUVE",
            "ROSE_GRAY", "ROSE_BEIGE", "SAND", "IVORY", "MEADOW_GREEN",
            "FERN_GREEN", "SEA_GREEN", "HARBOR_BLUE", "PARCHMENT", "TAN",
            "CLAY", "RUST", "MAROON", "SALMON", "ORCHID", "MULBERRY",
            "DARK_MULBERRY", "WINE", "CRIMSON", "CORAL", "APRICOT", "HONEY"};
    private static final int[] PALETTE_VALUES = {
            SEAFOAM, TEAL, STEEL_BLUE, SLATE_BLUE, INDIGO,
            DUSK_VIOLET, PLUM_BLACK, PLUM_DARK, PLUM_GRAY, MAUVE,
            ROSE_GRAY, ROSE_BEIGE, SAND, IVORY, MEADOW_GREEN,
            FERN_GREEN, SEA_GREEN, HARBOR_BLUE, PARCHMENT, TAN,
            CLAY, RUST, MAROON, SALMON, ORCHID, MULBERRY,
            DARK_MULBERRY, WINE, CRIMSON, CORAL, APRICOT, HONEY};
    private static final Map<String, Integer> PALETTE_BY_NAME = paletteByName();
    private static final String[][] RAMPS = {
            {"DUSK_VIOLET", "INDIGO", "SLATE_BLUE", "STEEL_BLUE", "TEAL",
                    "SEAFOAM"},
            {"PLUM_BLACK", "PLUM_DARK", "PLUM_GRAY", "MAUVE", "ROSE_GRAY",
                    "ROSE_BEIGE", "SAND", "IVORY"},
            {"HARBOR_BLUE", "SEA_GREEN", "FERN_GREEN", "MEADOW_GREEN"},
            {"MAROON", "RUST", "CLAY", "TAN", "PARCHMENT"},
            {"DARK_MULBERRY", "MULBERRY", "ORCHID", "SALMON"},
            {"WINE", "CRIMSON", "CORAL", "APRICOT", "HONEY"}};
    private static final String[][] RAMP_DARKS = {
            {"DUSK_VIOLET", "INDIGO"},
            {"PLUM_DARK", "PLUM_GRAY"},
            {"DUSK_VIOLET", "INDIGO"},
            {"DARK_MULBERRY", "MAROON"},
            {"DARK_MULBERRY", "MULBERRY"},
            {"DARK_MULBERRY", "WINE"}};

    private static Map<String, Integer> paletteByName() {
        Map<String, Integer> byName = new HashMap<String, Integer>();
        for (int index = 0; index < PALETTE_NAMES.length; index++) {
            byName.put(PALETTE_NAMES[index], Integer.valueOf(PALETTE_VALUES[index]));
        }
        return byName;
    }

    private LostTalesColors() {}

    public static String[] paletteNames() {
        return PALETTE_NAMES.clone();
    }

    public static boolean isPaletteName(String name) {
        return name != null && PALETTE_BY_NAME.containsKey(name.trim().toUpperCase(Locale.ROOT));
    }

    public static int paletteColor(String name, int fallback) {
        if (name == null) {
            return fallback;
        }
        Integer value = PALETTE_BY_NAME.get(name.trim().toUpperCase(Locale.ROOT));
        return value == null ? fallback : value.intValue();
    }

    // One shade lighter on its own ramp, like orchid for mulberry. Null for a ramp's lightest and
    // for names not in the palette.
    public static String lighterStep(String name) {
        return step(name, 1);
    }

    public static String darkerStep(String name) {
        return step(name, -1);
    }

    private static String step(String name, int by) {
        int ramp = rampOf(name);
        if (ramp < 0) {
            return null;
        }
        int index = java.util.Arrays.asList(RAMPS[ramp]).indexOf(normalise(name)) + by;
        return index >= 0 && index < RAMPS[ramp].length ? RAMPS[ramp][index] : null;
    }

    public static String[] spriteDarks(String name) {
        int ramp = rampOf(name);
        return RAMP_DARKS[ramp < 0 ? 1 : ramp].clone();
    }

    private static int rampOf(String name) {
        if (!isPaletteName(name)) {
            return -1;
        }
        String key = normalise(name);
        for (int ramp = 0; ramp < RAMPS.length; ramp++) {
            if (java.util.Arrays.asList(RAMPS[ramp]).contains(key)) {
                return ramp;
            }
        }
        return -1;
    }

    private static String normalise(String name) {
        return name.trim().toUpperCase(Locale.ROOT);
    }

    public static String nameOf(int rgb) {
        int wanted = rgb & 0xFFFFFF;
        for (int index = 0; index < PALETTE_VALUES.length; index++) {
            if ((PALETTE_VALUES[index] & 0xFFFFFF) == wanted) {
                return PALETTE_NAMES[index];
            }
        }
        return null;
    }

    public static String nearestName(int rgb) {
        int red = (rgb >> 16) & 0xFF;
        int green = (rgb >> 8) & 0xFF;
        int blue = rgb & 0xFF;
        String nearest = PALETTE_NAMES[0];
        long best = Long.MAX_VALUE;
        for (int index = 0; index < PALETTE_NAMES.length; index++) {
            int value = PALETTE_VALUES[index];
            long dr = ((value >> 16) & 0xFF) - red;
            long dg = ((value >> 8) & 0xFF) - green;
            long db = (value & 0xFF) - blue;
            long distance = dr * dr + dg * dg + db * db;
            if (distance < best) {
                best = distance;
                nearest = PALETTE_NAMES[index];
            }
        }
        return nearest;
    }

    public static int darkestShade(int rgb, int surfaceRgb) {
        String name = nearestName(rgb);
        int own = rgb & 0xFFFFFF;
        int surface = surfaceRgb & 0xFFFFFF;
        for (String[] ramp : RAMPS) {
            if (!java.util.Arrays.asList(ramp).contains(name)) {
                continue;
            }
            for (String shade : ramp) {
                int value = rgb(paletteColor(shade, 0));
                if (value != own && value != surface) {
                    return value;
                }
            }
        }
        return rgb(PLUM_DARK);
    }

    public static int rgb(int argb) {
        return argb & 0xFFFFFF;
    }

    public static int withAlpha(int color, int alpha) {
        int clamped = Math.max(0, Math.min(255, alpha));
        return (clamped << 24) | (color & 0xFFFFFF);
    }

    public static float redF(int color) {
        return ((color >> 16) & 0xFF) / 255.0F;
    }

    public static float greenF(int color) {
        return ((color >> 8) & 0xFF) / 255.0F;
    }

    public static float blueF(int color) {
        return (color & 0xFF) / 255.0F;
    }
}
