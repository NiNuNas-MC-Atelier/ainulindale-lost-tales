package com.ninuna.losttales.gui.hud;

public final class HudPlacementLayout {
    public static final int SCREEN_MARGIN = 0;

    private HudPlacementLayout() {}

    public static Bounds calculate(
            int screenWidth,
            int screenHeight,
            int boxWidth,
            int boxHeight,
            double across,
            double down) {
        int safeWidth = Math.max(1, screenWidth);
        int safeHeight = Math.max(1, screenHeight);
        int width = fitted(boxWidth, safeWidth);
        int height = fitted(boxHeight, safeHeight);
        return new Bounds(place(across, safeWidth, width),
                place(down, safeHeight, height), width, height);
    }

    public static int place(double share, int screenSize, int boxSize) {
        return SCREEN_MARGIN + (int)Math.round(
                room(screenSize, boxSize) * clampShare(share) / 100.0D);
    }

    public static double share(double place, int screenSize, int boxSize) {
        int room = room(screenSize, boxSize);
        if (room == 0 || Double.isNaN(place) || Double.isInfinite(place)) {
            return 0.0D;
        }
        return clampShare((place - SCREEN_MARGIN) * 100.0D / room);
    }

    public static Bounds drawn(Bounds box, int width, int height,
                               int screenWidth, int screenHeight) {
        int safeWidth = Math.max(1, screenWidth);
        int safeHeight = Math.max(1, screenHeight);
        int drawnWidth = fitted(width, safeWidth);
        int drawnHeight = fitted(height, safeHeight);
        return new Bounds(
                clamp(box.x, SCREEN_MARGIN,
                        SCREEN_MARGIN + room(safeWidth, drawnWidth)),
                clamp(box.y, SCREEN_MARGIN,
                        SCREEN_MARGIN + room(safeHeight, drawnHeight)),
                drawnWidth, drawnHeight);
    }

    public static PreciseDragResult constrainDrag(
            double requestedX,
            double requestedY,
            int width,
            int height,
            int screenWidth,
            int screenHeight,
            int snapThreshold) {
        double x = requestedX;
        double y = requestedY;
        boolean snappedX = Math.abs(
                requestedX + width / 2.0D - screenWidth / 2.0D)
                <= Math.max(0, snapThreshold);
        boolean snappedY = Math.abs(
                requestedY + height / 2.0D - screenHeight / 2.0D)
                <= Math.max(0, snapThreshold);
        // Centred on the page's centre guides (screenWidth / 2). Halving the leftover space would
        // put an odd-sized panel's centre one column left of its guide.
        if (snappedX) {
            x = screenWidth / 2 - width / 2;
        }
        if (snappedY) {
            y = screenHeight / 2 - height / 2;
        }
        x = Math.max(SCREEN_MARGIN, Math.min(
                Math.max(SCREEN_MARGIN, screenWidth - width - SCREEN_MARGIN),
                x));
        y = Math.max(SCREEN_MARGIN, Math.min(
                Math.max(SCREEN_MARGIN, screenHeight - height - SCREEN_MARGIN),
                y));
        return new PreciseDragResult(x, y, snappedX, snappedY);
    }

    private static int room(int screenSize, int boxSize) {
        return Math.max(0, screenSize - boxSize - SCREEN_MARGIN * 2);
    }

    private static int fitted(int size, int screenSize) {
        return Math.max(1, Math.min(size,
                Math.max(1, screenSize - SCREEN_MARGIN * 2)));
    }

    private static double clampShare(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return 0.0D;
        }
        return Math.max(0.0D, Math.min(100.0D, value));
    }

    private static int clamp(int value, int minimum, int maximum) {
        if (value < minimum) {
            return minimum;
        }
        if (value > maximum) {
            return maximum;
        }
        return value;
    }

    public static final class Bounds {
        public final int x;
        public final int y;
        public final int width;
        public final int height;

        private Bounds(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }
    }

    public static final class PreciseDragResult {
        public final double x;
        public final double y;
        public final boolean snappedX;
        public final boolean snappedY;

        private PreciseDragResult(double x, double y,
                                  boolean snappedX, boolean snappedY) {
            this.x = x;
            this.y = y;
            this.snappedX = snappedX;
            this.snappedY = snappedY;
        }
    }
}
