package com.ninuna.losttales.client.window;

public final class WheelStep {
    // Short, since the view glides to the new offset. A long step would arrive before the eye could
    // follow.
    static final int LINES = 2;

    private WheelStep() {}

    public static int lines(int wheel, boolean shift) {
        if (wheel == 0) {
            return 0;
        }
        return (wheel > 0 ? 1 : -1) * (shift ? 1 : LINES);
    }

    public static int pixels(int lines, int lineHeight) {
        return lines * lineHeight;
    }

    public static int menuRows(int lines) {
        return lines;
    }
}
