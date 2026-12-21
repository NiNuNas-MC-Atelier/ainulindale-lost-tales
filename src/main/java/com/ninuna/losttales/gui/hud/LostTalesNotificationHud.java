package com.ninuna.losttales.gui.hud;

import com.ninuna.losttales.config.LostTalesConfig;

public final class LostTalesNotificationHud {

    public static final int WIDTH = 272;
    public static final int HEIGHT = 72;
    public static final int GAP = 4;

    private static int claimed;

    private LostTalesNotificationHud() {}

    public static int getPlacementWidth() {
        return WIDTH;
    }

    public static int getPlacementHeight() {
        return HEIGHT;
    }

    public static void beginFrame() {
        claimed = 0;
    }

    public static HudPlacementLayout.Bounds placement(int screenWidth, int screenHeight) {
        return HudPlacementLayout.calculate(screenWidth, screenHeight,
                WIDTH, HEIGHT,
                LostTalesConfig.notificationHudOffsetX,
                LostTalesConfig.notificationHudOffsetY);
    }

    public static int centerX(int screenWidth, int screenHeight) {
        HudPlacementLayout.Bounds bounds = placement(screenWidth, screenHeight);
        return bounds.x + bounds.width / 2;
    }

    public static int claim(int screenWidth, int screenHeight, int height) {
        HudPlacementLayout.Bounds bounds = placement(screenWidth, screenHeight);
        int top = stripTop(bounds.y, claimed);
        claimed += Math.max(0, height) + GAP;
        return top;
    }

    static int stripTop(int slotTop, int claimedBefore) {
        return slotTop + claimedBefore;
    }
}
