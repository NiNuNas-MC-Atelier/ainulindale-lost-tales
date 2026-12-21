package com.ninuna.losttales.gui.style;

public final class LostTalesUiAccentInk {
    private static final String[] PAINTED_RAMP =
            {"WINE", "CRIMSON", "CORAL", "APRICOT", "HONEY"};

    private LostTalesUiAccentInk() {}

    public static int repaint(int argb, String accent) {
        int alpha = argb >>> 24;
        String painted = LostTalesColors.nameOf(argb);
        if (alpha == 0 || painted == null) {
            return argb;
        }
        String[] darks = LostTalesColors.spriteDarks(accent);
        String taken = null;
        if ("DARK_MULBERRY".equals(painted)) {
            taken = darks[0];
        } else if (alpha < 255) {
            taken = "WINE".equals(painted) ? darks[1] : null;
        } else if ("IVORY".equals(painted)) {
            taken = highlight(accent);
        } else {
            int steps = PAINTED_RAMP.length - 1
                    - java.util.Arrays.asList(PAINTED_RAMP).indexOf(painted);
            if (steps < PAINTED_RAMP.length) {
                taken = stepsDown(accent, steps);
            }
        }
        return taken == null ? argb : (alpha << 24)
                | LostTalesColors.rgb(LostTalesColors.paletteColor(taken, argb));
    }

    static String highlight(String accent) {
        String lighter = LostTalesColors.lighterStep(accent);
        return lighter == null ? "IVORY" : lighter;
    }

    static String stepsDown(String accent, int steps) {
        String shade = accent;
        for (int step = 0; step < steps; step++) {
            String darker = LostTalesColors.darkerStep(shade);
            if (darker == null) {
                break;
            }
            shade = darker;
        }
        return shade;
    }

    public static void repaintSheet(int[] pixels, int width, String accent) {
        for (LostTalesUiSheet cell : LostTalesUiSheet.values()) {
            if (!cell.isAccentLit()) {
                continue;
            }
            for (int y = cell.getTextureV(); y < cell.getTextureV() + cell.getHeight(); y++) {
                for (int x = cell.getTextureU(); x < cell.getTextureU() + cell.getWidth(); x++) {
                    int at = y * width + x;
                    if (at >= 0 && at < pixels.length) {
                        pixels[at] = repaint(pixels[at], accent);
                    }
                }
            }
        }
    }
}
