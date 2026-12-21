package com.ninuna.losttales.client.gui;

// Only the startup size. Launcher sizes and resizing stay vanilla.
public final class LostTalesWindowDefaults {
    public static final int WIDTH = 1024;
    public static final int HEIGHT = 768;

    private LostTalesWindowDefaults() {}

    public static int width(int width, int height) {
        return isLegacyDefault(width, height) ? WIDTH : width;
    }

    public static int height(int width, int height) {
        return isLegacyDefault(width, height) ? HEIGHT : height;
    }

    private static boolean isLegacyDefault(int width, int height) {
        return width == 854 && height == 480;
    }
}
