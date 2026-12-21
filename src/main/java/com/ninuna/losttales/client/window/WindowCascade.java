package com.ninuna.losttales.client.window;

final class WindowCascade {
    static final int STEP = 10;

    private WindowCascade() {}

    static final class Corner {
        final double x;
        final double y;

        Corner(double x, double y) {
            this.x = x;
            this.y = y;
        }
    }

    static Corner place(double referenceX, double referenceY, int width,
                        double height, int screenWidth, int screenHeight,
                        int margin, int step) {
        double x = referenceX + step;
        double y = referenceY + step;
        if (y + height > screenHeight - margin) {
            y = margin;
        }
        if (x + width > screenWidth - margin) {
            x = margin;
        }
        double maxX = Math.max(margin, screenWidth - margin - width);
        double maxY = Math.max(margin, screenHeight - margin - height);
        return new Corner(Math.max(margin, Math.min(maxX, x)),
                Math.max(margin, Math.min(maxY, y)));
    }
}
