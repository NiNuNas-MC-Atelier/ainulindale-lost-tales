package com.ninuna.losttales.gui.style;

import org.lwjgl.opengl.GL11;

public final class LostTalesUiFramedButton {
    public static final int CORNER = LostTalesUiSheet.FRAME_TOP_LEFT.getWidth();
    public static final int MIN_SIZE = CORNER * 2;
    public static final int EDGE = 2;
    public static final int PADDING = 2;
    public static final int INSET = EDGE + PADDING;
    public static final int WIDE_PADDING = 3;
    public static final int WIDE_INSET = EDGE + WIDE_PADDING;
    public static final int HEIGHT = LostTalesUiInk.ICON_SIZE + 2 * INSET;

    private LostTalesUiFramedButton() {}

    public static int surfaceRgb(float lit) {
        return LostTalesUiInk.blend(
                LostTalesUiTheme.primaryRgb(),
                LostTalesUiTheme.secondaryRgb(), lit);
    }

    public static void drawSurface(float left, float top, float width,
                            float height, float lit, int alpha) {
        if (width < MIN_SIZE || height < MIN_SIZE
                || alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        int argb = LostTalesUiInk.argb(surfaceRgb(lit), alpha);
        float right = left + width;
        float bottom = top + height;
        LostTalesUiInk.fillRect(left + 1, top, right - 1,
                top + 1, argb);
        LostTalesUiInk.fillRect(left, top + 1, right,
                bottom - 1, argb);
        LostTalesUiInk.fillRect(left + 1, bottom - 1,
                right - 1, bottom, argb);
    }

    public static void fillCorners(float left, float top, float width, float height,
                            int argb) {
        float right = left + width;
        float bottom = top + height;
        LostTalesUiInk.fillRect(left, top, left + 1, top + 1,
                argb);
        LostTalesUiInk.fillRect(right - 1, top, right,
                top + 1, argb);
        LostTalesUiInk.fillRect(left, bottom - 1, left + 1,
                bottom, argb);
        LostTalesUiInk.fillRect(right - 1, bottom - 1, right,
                bottom, argb);
    }

    public static void drawInk(float left, float top, int width, int height,
                        float lit, int alpha) {
        if (width < MIN_SIZE || height < MIN_SIZE
                || alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        try {
            GL11.glAlphaFunc(GL11.GL_GREATER,
                    LostTalesUiSheet.INK_THRESHOLD * alpha / 255.0F);
            drawFrame(false, left, top, width, height, alpha);
            int over = Math.round(alpha * Math.max(0.0F,
                    Math.min(1.0F, lit)));
            if (over >= LostTalesUiInk.MIN_VISIBLE_ALPHA) {
                GL11.glAlphaFunc(GL11.GL_GREATER,
                        LostTalesUiSheet.INK_THRESHOLD * over / 255.0F);
                drawFrame(true, left, top, width, height, over);
            }
        } finally {
            // Vanilla's GUI alpha threshold.
            GL11.glAlphaFunc(GL11.GL_GREATER, 0.1F);
        }
    }

    private static void drawFrame(boolean lit, float left, float top,
                                  int width, int height, int alpha) {
        LostTalesUiSheet topLeft = lit ? LostTalesUiSheet.FRAME_LIT_TOP_LEFT
                : LostTalesUiSheet.FRAME_TOP_LEFT;
        LostTalesUiSheet topRight = lit ? LostTalesUiSheet.FRAME_LIT_TOP_RIGHT
                : LostTalesUiSheet.FRAME_TOP_RIGHT;
        LostTalesUiSheet bottomLeft = lit ? LostTalesUiSheet.FRAME_LIT_BOTTOM_LEFT
                : LostTalesUiSheet.FRAME_BOTTOM_LEFT;
        LostTalesUiSheet bottomRight = lit ? LostTalesUiSheet.FRAME_LIT_BOTTOM_RIGHT
                : LostTalesUiSheet.FRAME_BOTTOM_RIGHT;
        float right = left + width;
        float bottom = top + height;
        topLeft.draw(left, top, alpha);
        topRight.draw(right - CORNER, top, alpha);
        bottomLeft.draw(left, bottom - CORNER, alpha);
        bottomRight.draw(right - CORNER, bottom - CORNER, alpha);
        int span = width - MIN_SIZE;
        if (span > 0) {
            LostTalesUiSheet.drawStretched(topLeft.getTextureU() + CORNER - 1,
                    topLeft.getTextureV(), 1, CORNER, left + CORNER, top,
                    span, CORNER, alpha);
            LostTalesUiSheet.drawStretched(
                    bottomLeft.getTextureU() + CORNER - 1,
                    bottomLeft.getTextureV(), 1, CORNER, left + CORNER,
                    bottom - CORNER, span, CORNER, alpha);
        }
        int rise = height - MIN_SIZE;
        if (rise > 0) {
            LostTalesUiSheet.drawStretched(topLeft.getTextureU(),
                    topLeft.getTextureV() + CORNER - 1, CORNER, 1, left,
                    top + CORNER, CORNER, rise, alpha);
            LostTalesUiSheet.drawStretched(topRight.getTextureU(),
                    topRight.getTextureV() + CORNER - 1, CORNER, 1,
                    right - CORNER, top + CORNER, CORNER, rise, alpha);
        }
    }
}
