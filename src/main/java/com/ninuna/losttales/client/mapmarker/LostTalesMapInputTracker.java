package com.ninuna.losttales.client.mapmarker;

final class LostTalesMapInputTracker {
    static final int DRAG_THRESHOLD_PIXELS = 3;

    private boolean pressActive;
    private int pressX;
    private int pressY;
    private boolean pressDragged;

    void press(int x, int y) {
        this.pressActive = true;
        this.pressX = x;
        this.pressY = y;
        this.pressDragged = false;
    }

    boolean moved(int x, int y) {
        if (this.pressActive && isDrag(this.pressX, this.pressY, x, y)) {
            this.pressDragged = true;
        }
        return this.pressDragged;
    }

    boolean releaseAsClick(int x, int y) {
        boolean click = this.pressActive && !this.pressDragged
                && !isDrag(this.pressX, this.pressY, x, y);
        this.pressActive = false;
        this.pressDragged = false;
        return click;
    }

    void cancelPress() {
        this.pressActive = false;
        this.pressDragged = false;
    }

    void clear() {
        cancelPress();
    }

    static boolean isDrag(int fromX, int fromY, int toX, int toY) {
        return Math.abs(toX - fromX) > DRAG_THRESHOLD_PIXELS
                || Math.abs(toY - fromY) > DRAG_THRESHOLD_PIXELS;
    }
}
