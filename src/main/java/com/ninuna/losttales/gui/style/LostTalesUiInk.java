package com.ninuna.losttales.gui.style;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.opengl.GL11;

public final class LostTalesUiInk {

    public static final int IVORY =
            LostTalesColors.rgb(LostTalesColors.HUD_LABEL);
    public static final int SHADOW =
            LostTalesColors.rgb(LostTalesColors.HUD_SHADOW);
    public static final int SHADOW_OFFSET = 1;
    public static final float SHADOW_OPACITY = LostTalesColors.SHADOW_OPACITY;
    // FontRenderer treats alpha below 4 as opaque, so anything under this isn't drawn.
    public static final int MIN_VISIBLE_ALPHA = 4;
    public static final int UNTINTED = 0xFFFFFF;
    public static final int ICON_SIZE = 10;

    public static final int CAP_HEIGHT = 7;

    public static final int DIAMOND_HEIGHT = 7;
    public static final int DIAMOND_WIDTH = 5;
    private static final int[] DIAMOND_REACH = {0, 1, 2, 2, 2, 1, 0};

    private LostTalesUiInk() {}

    public static int argb(int rgb, int alpha) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
    }

    // Zero where it would fall under #MIN_VISIBLE_ALPHA, so it's skipped instead of drawn opaque.
    public static int shadowAlpha(int alpha) {
        int shadow = Math.round(
                Math.max(0, Math.min(255, alpha)) * SHADOW_OPACITY);
        return shadow < MIN_VISIBLE_ALPHA ? 0 : shadow;
    }

    public static int centredStart(int box, int ink) {
        return Math.floorDiv(box - ink, 2);
    }

    public static float centredStart(float box, float ink,
                                     float pixelsPerUnit) {
        return (float)LostTalesDisplayPixels.floor((box - ink) / 2.0F,
                Math.max(0.0001F, pixelsPerUnit));
    }

    public static int blend(int fromRgb, int toRgb, float progress) {
        if (progress <= 0.0F) {
            return fromRgb;
        }
        if (progress >= 1.0F) {
            return toRgb;
        }
        return (channel(fromRgb, toRgb, progress, 16) << 16)
                | (channel(fromRgb, toRgb, progress, 8) << 8)
                | channel(fromRgb, toRgb, progress, 0);
    }

    private static int channel(int fromRgb, int toRgb, float progress,
                               int shift) {
        int from = (fromRgb >> shift) & 0xFF;
        int to = (toRgb >> shift) & 0xFF;
        return Math.max(0, Math.min(255,
                Math.round(from + (to - from) * progress)));
    }

    public static void fillRect(float left, float top, float right,
                                float bottom, int argb) {
        int alpha = argb >>> 24;
        if (alpha <= 0 || right <= left || bottom <= top) {
            return;
        }
        Tessellator tessellator = beginQuads(false);
        tessellator.setColorRGBA_I(argb & 0xFFFFFF, alpha);
        tessellator.addVertex(left, bottom, 0.0D);
        tessellator.addVertex(right, bottom, 0.0D);
        tessellator.addVertex(right, top, 0.0D);
        tessellator.addVertex(left, top, 0.0D);
        endQuads(tessellator, false);
    }

    public static int diamondReach(int row) {
        return row < 0 || row >= DIAMOND_REACH.length ? -1
                : DIAMOND_REACH[row];
    }

    public static void fillDiamond(int centreX, int centreY, int argb) {
        int alpha = argb >>> 24;
        if (alpha <= 0) {
            return;
        }
        int top = centreY - DIAMOND_HEIGHT / 2;
        Tessellator tessellator = beginQuads(false);
        tessellator.setColorRGBA_I(argb & 0xFFFFFF, alpha);
        for (int row = 0; row < DIAMOND_HEIGHT; row++) {
            int reach = diamondReach(row);
            int y = top + row;
            tessellator.addVertex(centreX - reach, y + 1, 0.0D);
            tessellator.addVertex(centreX + reach + 1, y + 1, 0.0D);
            tessellator.addVertex(centreX + reach + 1, y, 0.0D);
            tessellator.addVertex(centreX - reach, y, 0.0D);
        }
        endQuads(tessellator, false);
    }

    // Gui#drawRect turns GL_BLEND off when it finishes, so text or sprites drawn after a panel
    // would be fully opaque. Call this first for each run of text, icons or sprites after a panel.
    public static void beginContent() {
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA,
                GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
    }

    // #endQuads puts back everything the run changed, including the colour, so a coloured quad
    // never tints what comes next.
    public static Tessellator beginQuads(boolean smooth) {
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA,
                GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        if (smooth) {
            GL11.glShadeModel(GL11.GL_SMOOTH);
        }
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        return tessellator;
    }

    public static void endQuads(Tessellator tessellator, boolean smooth) {
        if (tessellator != null) {
            tessellator.draw();
        }
        if (smooth) {
            GL11.glShadeModel(GL11.GL_FLAT);
        }
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    public static void drawText(FontRenderer font, String text,
                            int x, int y, int rgb, int alpha) {
        drawText(font, text, x, y, rgb, alpha, 1.0F);
    }

    public static void drawText(final FontRenderer font, final String text,
                            final int x, final int y, final int rgb,
                            final int alpha, float scale) {
        if (font == null || text == null || alpha < MIN_VISIBLE_ALPHA) {
            return;
        }
        beginContent();
        final int shadow = shadowAlpha(alpha);
        final int offset = scale <= 0.0F ? SHADOW_OFFSET
                : Math.max(1, Math.round(SHADOW_OFFSET / scale));
        if (alpha >= 255 || LostTalesUiFlatLayers.isActive()) {
            drawTextLayers(font, text, x, y, rgb, alpha, shadow, offset);
            return;
        }
        LostTalesUiFlatLayers.draw(alpha, x, y,
                x + font.getStringWidth(text) + offset,
                y + font.FONT_HEIGHT + offset,
                new LostTalesUiFlatLayers.Layers() {
                    @Override
                    public void draw() {
                        drawTextLayers(font, text, x, y, rgb, alpha,
                                shadow, offset);
                    }
                });
    }

    private static void drawTextLayers(FontRenderer font, String text,
                                          int x, int y, int rgb, int alpha,
                                          int shadow, int offset) {
        if (shadow > 0) {
            font.drawString(text, x + offset, y + offset,
                    argb(SHADOW, shadow));
            LostTalesUiFlatLayers.nextLayer();
        }
        font.drawString(text, x, y, argb(rgb, alpha));
    }
}
