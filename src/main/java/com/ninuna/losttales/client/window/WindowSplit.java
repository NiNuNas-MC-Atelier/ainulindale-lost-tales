package com.ninuna.losttales.client.window;

import java.util.Locale;

public final class WindowSplit {
    public static final double LEAST_SHARE = 0.25D;
    public static final int DIVIDER = 3;

    private final WindowPage first;
    private final WindowPage second;
    private final boolean stacked;
    private final double share;

    public WindowSplit(WindowPage first, WindowPage second, boolean stacked,
                       double share) {
        if (first == null || second == null || first.equals(second)) {
            throw new IllegalArgumentException("a split needs two different pages");
        }
        this.first = first;
        this.second = second;
        this.stacked = stacked;
        this.share = clampShare(share);
    }

    public WindowPage first() { return this.first; }

    public WindowPage second() { return this.second; }

    public boolean isStacked() { return this.stacked; }

    public double share() { return this.share; }

    public boolean holds(WindowPage tab) {
        return this.first.equals(tab) || this.second.equals(tab);
    }

    public WindowPage other(WindowPage tab) {
        return this.first.equals(tab) ? this.second
                : this.second.equals(tab) ? this.first : null;
    }

    public WindowSplit swapped() {
        return new WindowSplit(this.second, this.first, this.stacked, 1.0D - this.share);
    }

    public WindowSplit turned(boolean stackedNow) {
        return new WindowSplit(this.first, this.second, stackedNow, this.share);
    }

    public WindowSplit replacing(WindowPage old, WindowPage page) {
        return new WindowSplit(old.equals(this.first) ? page : this.first,
                old.equals(this.second) ? page : this.second, this.stacked,
                this.share);
    }

    public WindowSplit sharedAt(double share) {
        return new WindowSplit(this.first, this.second, this.stacked, share);
    }

    public static double clampShare(double share) {
        if (Double.isNaN(share)) {
            return 0.5D;
        }
        return Math.max(LEAST_SHARE, Math.min(1.0D - LEAST_SHARE, share));
    }

    public double dividerAt(double start, double end) {
        return dividerAt(this.share, start, end);
    }

    private static double dividerAt(double share, double start, double end) {
        return Math.floor(start + (end - start - DIVIDER) * share);
    }

    public static double shareAt(double at, double start, double end) {
        double room = end - start - DIVIDER;
        return room <= 0.0D ? 0.5D : clampShare((at - start) / room);
    }

    public double[] box(boolean firstSide, double left, double top, double right,
                        double bottom) {
        return box(this.stacked, this.share, firstSide, left, top, right, bottom);
    }

    static double[] box(boolean stacked, double share, boolean firstSide,
                        double left, double top, double right, double bottom) {
        if (stacked) {
            double divider = dividerAt(share, top, bottom);
            return firstSide ? new double[] {left, top, right, divider}
                    : new double[] {left, divider + DIVIDER, right, bottom};
        }
        double divider = dividerAt(share, left, right);
        return firstSide ? new double[] {left, top, divider, bottom}
                : new double[] {divider + DIVIDER, top, right, bottom};
    }

    public String wayId() {
        return this.stacked ? "down" : "across";
    }

    public static boolean isStackedWay(String way) {
        return way != null && "down".equals(way.trim().toLowerCase(Locale.ROOT));
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof WindowSplit)) {
            return false;
        }
        WindowSplit split = (WindowSplit)other;
        return this.first.equals(split.first) && this.second.equals(split.second)
                && this.stacked == split.stacked && this.share == split.share;
    }

    @Override
    public int hashCode() {
        return this.first.hashCode() * 31 + this.second.hashCode();
    }
}
