package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.MotionTransition;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import net.minecraft.client.gui.FontRenderer;
import org.lwjgl.opengl.GL11;

final class WindowNotice {
    private static final int GAP = 4;
    private static final int MARGIN = 2;

    private final MotionTransition fade =
            new MotionTransition(MotionIds.WINDOW_NOTICE);
    private String text = "";
    private long shownNanos;
    private double centreX;
    private double barTop;

    void show(String text, double centreX, double barTop) {
        this.text = text == null ? "" : text;
        this.centreX = centreX;
        this.barTop = barTop;
        this.shownNanos = System.nanoTime();
        this.fade.settle(false);
    }

    void draw(FontRenderer font, int screenWidth, long now) {
        if (this.text.length() == 0) {
            return;
        }
        long holdNanos = (long)(Motions.param(MotionIds.WINDOW_NOTICE,
                "hold", 1600.0F) * 1000000L);
        boolean standing = now - this.shownNanos < holdNanos;
        float shown = this.fade.advance(now, standing);
        if (!standing && this.fade.isSettled() && shown <= 0.0F) {
            this.text = "";
            return;
        }
        float opacity = this.fade.clamped();
        if (opacity <= 0.0F) {
            return;
        }
        drawLine(font, this.text, LostTalesUiInk.IVORY, this.centreX,
                this.barTop, 0.0F, screenWidth, opacity, standing
                        ? (1.0F - opacity) * Motions.param(
                                MotionIds.WINDOW_NOTICE, "rise", 3.0F)
                        : 0.0F);
    }

    static void drawLine(FontRenderer font, String text, int rgb,
                         double centreX, double barTop, float barOffset,
                         int screenWidth, float opacity, float rise) {
        if (text == null || text.length() == 0 || opacity <= 0.0F) {
            return;
        }
        int width = WindowStyle.popupLineWidth(font, text);
        int left = (int)Math.floor(centreX) - width / 2;
        left = Math.max(MARGIN, Math.min(screenWidth - width - MARGIN, left));
        int top = (int)Math.floor(barTop) - GAP
                - WindowStyle.POPUP_LINE_HEIGHT;
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef((float)(centreX - Math.floor(centreX)),
                    (float)(barTop - Math.floor(barTop)) + barOffset + rise,
                    0.0F);
            LostTalesUiInk.beginContent();
            WindowStyle.drawPopupLine(font, text, rgb, left, top, opacity);
        } finally {
            GL11.glPopMatrix();
        }
    }
}
