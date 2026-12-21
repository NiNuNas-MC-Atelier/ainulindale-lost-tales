package com.ninuna.losttales.gui.style;

public final class LostTalesUiHitBox {
    public final double left;
    public final double top;
    public final double width;
    public final double height;

    public LostTalesUiHitBox(double left, double top, double width, double height) {
        this.left = left;
        this.top = top;
        this.width = width;
        this.height = height;
    }

    public static boolean contains(double x, double y, double left, double top,
                            double width, double height) {
        return width > 0.0D && height > 0.0D
                && x >= left && x < left + width
                && y >= top && y < top + height;
    }

    public boolean contains(double x, double y) {
        return contains(x, y, this.left, this.top, this.width, this.height);
    }

    public LostTalesUiHitBox grown(double by) {
        return new LostTalesUiHitBox(this.left - by, this.top - by,
                this.width + 2.0D * by, this.height + 2.0D * by);
    }

    public double right() {
        return this.left + this.width;
    }

    public double bottom() {
        return this.top + this.height;
    }
}
