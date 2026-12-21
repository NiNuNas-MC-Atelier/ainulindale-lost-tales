package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.MotionTransition;

public final class IconFlipbook {
    private final LostTalesUiSheet[] frames;
    private final LostTalesUiSheet[] hoverFrames;
    private final MotionTransition flip =
            new MotionTransition(MotionIds.WINDOW_ICON_FLIP);
    private float hoverFade;
    private long hoverNanos;

    public IconFlipbook(LostTalesUiSheet[] frames, LostTalesUiSheet[] hoverFrames) {
        this.frames = frames;
        this.hoverFrames = hoverFrames;
    }

    public void advance(boolean on, boolean lit) {
        long now = System.nanoTime();
        this.flip.advance(now, on);
        double elapsed = this.hoverNanos == 0L ? 0.0D
                : (now - this.hoverNanos) / 1.0E9D;
        this.hoverNanos = now;
        this.hoverFade = WindowStyle.hoverFade(this.hoverFade,
                lit, elapsed);
    }

    private int frameIndex() {
        return Math.round(this.flip.clamped() * (this.frames.length - 1));
    }

    public void draw(int boxLeft, int boxTop, int boxWidth, int boxHeight,
              int alpha) {
        drawFrame(frameIndex(), this.hoverFade, boxLeft, boxTop, boxWidth,
                boxHeight, alpha);
    }

    public void drawSettled(boolean on, int boxLeft, int boxTop, int boxWidth,
                     int boxHeight, int alpha) {
        drawFrame(on ? this.frames.length - 1 : 0, 0.0F, boxLeft, boxTop,
                boxWidth, boxHeight, alpha);
    }

    private void drawFrame(int index, float lit, int boxLeft, int boxTop,
                           int boxWidth, int boxHeight, int alpha) {
        LostTalesUiSheet icon = this.frames[index];
        LostTalesUiSheet.drawPairWithShadow(icon, this.hoverFrames[index], lit,
                boxLeft + (boxWidth - icon.getWidth()) / 2,
                boxTop + (boxHeight - icon.getHeight()) / 2, alpha);
    }
}
