package com.ninuna.losttales.client.mapmarker;

import com.ninuna.losttales.client.motion.Motions;

// The travel screen's pan is the journey, not idle motion, so it stays LOTR's.
final class LostTalesMapBackgroundStill {
    static final float RESTING_ZOOM_EXP = -0.1F;
    static final float SWAY_DEGREES = 3.0F;
    private static final double SWAY_SECONDS = 24.0D;

    private boolean holding;
    private double heldX;
    private double heldY;

    static boolean stills() {
        return !Motions.flourishes();
    }

    static float swayDegrees(double seconds, boolean still) {
        return still ? 0.0F
                : (float)Math.sin(seconds / SWAY_SECONDS) * SWAY_DEGREES;
    }

    double[] place(boolean still, double flyoverX, double flyoverY) {
        if (!still) {
            this.holding = false;
            return new double[] {flyoverX, flyoverY};
        }
        if (!this.holding) {
            this.holding = true;
            this.heldX = flyoverX;
            this.heldY = flyoverY;
        }
        return new double[] {this.heldX, this.heldY};
    }
}
