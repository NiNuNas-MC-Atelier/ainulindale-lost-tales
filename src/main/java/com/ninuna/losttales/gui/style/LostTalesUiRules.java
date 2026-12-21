package com.ninuna.losttales.gui.style;

import com.ninuna.losttales.client.gui.animation.LostTalesGuiEasing;
import net.minecraft.client.renderer.Tessellator;

public final class LostTalesUiRules {
    private LostTalesUiRules() {}

    public static final int EDGE_FADE_ALPHA = Math.round(255.0F / 3.0F);

    private static final int EDGE_FADE_ROWS = 32;

    private static final int BELL_FADE_COLUMNS = 8;

    public static void drawBellFade(float left, float right, float edge,
                             float limit, float height, int alpha, int rgb) {
        if (right <= left) {
            return;
        }
        float[] columnX = new float[BELL_FADE_COLUMNS + 1];
        float[] columnWeight = new float[columnX.length];
        for (int column = 0; column <= BELL_FADE_COLUMNS; column++) {
            float t = column / (float)BELL_FADE_COLUMNS;
            columnX[column] = left + (right - left) * t;
            columnWeight[column] = 1.0F - LostTalesGuiEasing.smoothStep(
                    Math.abs(t - 0.5F) * 2.0F);
        }
        drawEdgeFade(columnX, columnWeight, edge, limit, height, alpha, rgb);
    }

    public static void drawEdgeFade(float left, float right, float from, float to,
                             float edge, float limit, float height,
                             int alpha, int rgb, boolean ramped) {
        float drawLeft = Math.max(left, from);
        float drawRight = Math.min(right, to);
        if (right <= left || drawRight <= drawLeft) {
            return;
        }
        float[] columnX = {drawLeft, drawRight};
        float[] columnWeight = ramped
                ? new float[] {
                        1.0F - (drawLeft - left) / (right - left),
                        1.0F - (drawRight - left) / (right - left)}
                : new float[] {1.0F, 1.0F};
        drawEdgeFade(columnX, columnWeight, edge, limit, height, alpha, rgb);
    }

    private static void drawEdgeFade(float[] columnX, float[] columnWeight,
                                     float edge, float limit, float height,
                                     int alpha, int rgb) {
        int safeAlpha = Math.max(0, Math.min(255, alpha));
        if (safeAlpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        boolean downward = limit > edge;
        int backdropRgb = rgb;
        float far = downward
                ? Math.min(limit, edge + height)
                : Math.max(limit, edge - height);
        if (far == edge) {
            return;
        }
        Tessellator tessellator = LostTalesUiInk.beginQuads(true);
        for (int rowIndex = 0; rowIndex < EDGE_FADE_ROWS; rowIndex++) {
            float near = edge + (far - edge)
                    * (rowIndex / (float)EDGE_FADE_ROWS);
            float away = edge + (far - edge)
                    * ((rowIndex + 1) / (float)EDGE_FADE_ROWS);
            float nearWeight = 1.0F - LostTalesGuiEasing.smoothStep(
                    rowIndex / (float)EDGE_FADE_ROWS);
            float awayWeight = 1.0F - LostTalesGuiEasing.smoothStep(
                    (rowIndex + 1) / (float)EDGE_FADE_ROWS);
            float y0 = downward ? near : away;
            float y1 = downward ? away : near;
            float v0 = downward ? nearWeight : awayWeight;
            float v1 = downward ? awayWeight : nearWeight;
            for (int column = 0; column + 1 < columnX.length; column++) {
                float x0 = columnX[column];
                float x1 = columnX[column + 1];
                if (x1 <= x0) {
                    continue;
                }
                float h0 = columnWeight[column];
                float h1 = columnWeight[column + 1];
                tessellator.setColorRGBA_I(backdropRgb,
                        Math.round(safeAlpha * h1 * v1));
                tessellator.addVertex(x1, y1, 0.0D);
                tessellator.setColorRGBA_I(backdropRgb,
                        Math.round(safeAlpha * h1 * v0));
                tessellator.addVertex(x1, y0, 0.0D);
                tessellator.setColorRGBA_I(backdropRgb,
                        Math.round(safeAlpha * h0 * v0));
                tessellator.addVertex(x0, y0, 0.0D);
                tessellator.setColorRGBA_I(backdropRgb,
                        Math.round(safeAlpha * h0 * v1));
                tessellator.addVertex(x0, y1, 0.0D);
            }
        }
        LostTalesUiInk.endQuads(tessellator, true);
    }

    public static void drawRule(float left, float right, float top, float bottom,
                         int alpha) {
        drawRuleAround(left, right, top, bottom, alpha, 0.0F, 0.0F);
    }

    public static void drawStandingRule(float left, float right, float top,
                                        float bottom, int alpha) {
        int safeAlpha = Math.max(0, Math.min(255, alpha));
        if (safeAlpha < LostTalesUiInk.MIN_VISIBLE_ALPHA
                || right <= left || bottom <= top) {
            return;
        }
        float middle = (top + bottom) / 2.0F;
        Tessellator tessellator = LostTalesUiInk.beginQuads(true);
        drawStandingRamp(tessellator, left, right, top, middle, 0, safeAlpha);
        drawStandingRamp(tessellator, left, right, middle, bottom, safeAlpha, 0);
        LostTalesUiInk.endQuads(tessellator, true);
    }

    private static void drawStandingRamp(Tessellator tessellator, float left,
                                         float right, float top, float bottom,
                                         int topAlpha, int bottomAlpha) {
        tessellator.setColorRGBA_I(LostTalesUiInk.IVORY, bottomAlpha);
        tessellator.addVertex(right, bottom, 0.0D);
        tessellator.setColorRGBA_I(LostTalesUiInk.IVORY, topAlpha);
        tessellator.addVertex(right, top, 0.0D);
        tessellator.addVertex(left, top, 0.0D);
        tessellator.setColorRGBA_I(LostTalesUiInk.IVORY, bottomAlpha);
        tessellator.addVertex(left, bottom, 0.0D);
    }

    public static void drawRuleAround(float left, float right, float top,
                               float bottom, int alpha, float holeLeft,
                               float holeRight) {
        int safeAlpha = Math.max(0, Math.min(255, alpha));
        if (safeAlpha < LostTalesUiInk.MIN_VISIBLE_ALPHA
                || right <= left || bottom <= top) {
            return;
        }
        Tessellator tessellator = LostTalesUiInk.beginQuads(true);
        if (holeRight <= holeLeft || holeRight <= left || holeLeft >= right) {
            drawRuleSpan(tessellator, left, right, left, right, top, bottom,
                    safeAlpha);
        } else {
            drawRuleRamp(tessellator, left, Math.max(left, holeLeft), top,
                    bottom, safeAlpha);
            drawRuleRamp(tessellator, right, Math.min(right, holeRight), top,
                    bottom, safeAlpha);
        }
        LostTalesUiInk.endQuads(tessellator, true);
    }

    private static void drawRuleRamp(Tessellator tessellator, float faint,
                                     float full, float top, float bottom,
                                     int alpha) {
        if (faint == full) {
            return;
        }
        float leftX = Math.min(faint, full);
        float rightX = Math.max(faint, full);
        int leftAlpha = faint < full ? 0 : alpha;
        int rightAlpha = faint < full ? alpha : 0;
        tessellator.setColorRGBA_I(LostTalesUiInk.IVORY, rightAlpha);
        tessellator.addVertex(rightX, bottom, 0.0D);
        tessellator.addVertex(rightX, top, 0.0D);
        tessellator.setColorRGBA_I(LostTalesUiInk.IVORY, leftAlpha);
        tessellator.addVertex(leftX, top, 0.0D);
        tessellator.addVertex(leftX, bottom, 0.0D);
    }

    private static void drawRuleSpan(Tessellator tessellator, float left,
                                     float right, float from, float to,
                                     float top, float bottom, int alpha) {
        if (to <= from) {
            return;
        }
        float centre = (left + right) / 2.0F;
        if (from < centre && to > centre) {
            drawRuleSpan(tessellator, left, right, from, centre, top, bottom,
                    alpha);
            drawRuleSpan(tessellator, left, right, centre, to, top, bottom,
                    alpha);
            return;
        }
        int fromAlpha = ruleAlpha(left, right, from, alpha);
        int toAlpha = ruleAlpha(left, right, to, alpha);
        tessellator.setColorRGBA_I(LostTalesUiInk.IVORY, toAlpha);
        tessellator.addVertex(to, bottom, 0.0D);
        tessellator.addVertex(to, top, 0.0D);
        tessellator.setColorRGBA_I(LostTalesUiInk.IVORY, fromAlpha);
        tessellator.addVertex(from, top, 0.0D);
        tessellator.addVertex(from, bottom, 0.0D);
    }

    private static int ruleAlpha(float left, float right, float x, int alpha) {
        float half = (right - left) / 2.0F;
        float centre = (left + right) / 2.0F;
        return half <= 0.0F ? alpha : Math.round(alpha
                * Math.max(0.0F, 1.0F - Math.abs(x - centre) / half));
    }

    public static void drawVerticalRule(float left, float right, float top,
                                 float bottom, int alpha) {
        int safeAlpha = Math.max(0, Math.min(255, alpha));
        if (safeAlpha < LostTalesUiInk.MIN_VISIBLE_ALPHA
                || right <= left || bottom <= top) {
            return;
        }
        float centre = (top + bottom) / 2.0F;
        Tessellator tessellator = LostTalesUiInk.beginQuads(true);
        tessellator.setColorRGBA_I(LostTalesUiInk.IVORY, safeAlpha);
        tessellator.addVertex(left, centre, 0.0D);
        tessellator.addVertex(right, centre, 0.0D);
        tessellator.setColorRGBA_I(LostTalesUiInk.IVORY, 0);
        tessellator.addVertex(right, top, 0.0D);
        tessellator.addVertex(left, top, 0.0D);
        tessellator.setColorRGBA_I(LostTalesUiInk.IVORY, 0);
        tessellator.addVertex(left, bottom, 0.0D);
        tessellator.addVertex(right, bottom, 0.0D);
        tessellator.setColorRGBA_I(LostTalesUiInk.IVORY, safeAlpha);
        tessellator.addVertex(right, centre, 0.0D);
        tessellator.addVertex(left, centre, 0.0D);
        LostTalesUiInk.endQuads(tessellator, true);
    }
}
