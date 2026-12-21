package com.ninuna.losttales.client.window;

import java.util.Arrays;

// The regions come from the draw itself, so what's on top and what takes the click can't disagree.
// Reused arrays, no allocation per frame.
public final class PointerRegions {
    private static final int INITIAL_CAPACITY = 8;

    private int[] bounds = new int[INITIAL_CAPACITY * 4];
    private boolean[] window = new boolean[INITIAL_CAPACITY];
    private int count;
    private int frameOffsetY;

    public void reset() {
        reset(0);
    }

    public void reset(int frameOffsetY) {
        this.count = 0;
        this.frameOffsetY = frameOffsetY;
    }

    public void add(int left, int top, int right, int bottom) {
        addScreen(left, top + this.frameOffsetY, right,
                bottom + this.frameOffsetY);
    }

    public void addScreen(int left, int top, int right, int bottom) {
        addScreen(left, top, right, bottom, false);
    }

    public void addWindow(int left, int top, int right, int bottom) {
        addScreen(left, top, right, bottom, true);
    }

    private void addScreen(int left, int top, int right, int bottom,
                           boolean windowFurniture) {
        if (right <= left || bottom <= top) {
            return;
        }
        if (this.count * 4 == this.bounds.length) {
            this.bounds = Arrays.copyOf(this.bounds, this.bounds.length * 2);
            this.window = Arrays.copyOf(this.window, this.window.length * 2);
        }
        int offset = this.count * 4;
        this.bounds[offset] = left;
        this.bounds[offset + 1] = top;
        this.bounds[offset + 2] = right;
        this.bounds[offset + 3] = bottom;
        this.window[this.count] = windowFurniture;
        this.count++;
    }

    public boolean contains(double x, double y) {
        return contains(x, y, false);
    }

    boolean containsOverlay(double x, double y) {
        return contains(x, y, true);
    }

    private boolean contains(double x, double y, boolean overlaysOnly) {
        for (int index = 0; index < this.count; index++) {
            if (overlaysOnly && this.window[index]) {
                continue;
            }
            int offset = index * 4;
            if (x >= this.bounds[offset] && x < this.bounds[offset + 2]
                    && y >= this.bounds[offset + 1]
                    && y < this.bounds[offset + 3]) {
                return true;
            }
        }
        return false;
    }
}
