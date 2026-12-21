package com.ninuna.losttales.gui.style;

public final class LostTalesUiWindowFrame {
    public static final int EDGE_WIDTH = 1;
    public static final int WIDTH = EDGE_WIDTH + 1;

    static final int CORNER_ARM = LostTalesUiFramedButton.CORNER - WIDTH;

    static final int EDGE_LINE = WIDTH - EDGE_WIDTH;

    private LostTalesUiWindowFrame() {}

    public static void drawSurface(float left, float top, float right,
                                   float bottom, int surface) {
        int ring = WIDTH;
        LostTalesUiInk.fillRect(left - ring + 1, top - ring, right + ring - 1,
                top - ring + 1, surface);
        LostTalesUiInk.fillRect(left - ring, top - ring + 1, right + ring, top,
                surface);
        LostTalesUiInk.fillRect(left - ring, top, left, bottom, surface);
        LostTalesUiInk.fillRect(right, top, right + ring, bottom, surface);
        LostTalesUiInk.fillRect(left - ring, bottom, right + ring,
                bottom + ring - 1, surface);
        LostTalesUiInk.fillRect(left - ring + 1, bottom + ring - 1,
                right + ring - 1, bottom + ring, surface);
    }

    public static void drawEdges(float left, float top, float right,
                                 float bottom, int alpha) {
        float split = bottom - CORNER_ARM;
        drawEdgesAbove(left, top, right, bottom, split, alpha);
        drawEdgesBelow(left, top, right, bottom, split, alpha);
    }

    public static void drawEdgesAbove(float left, float top, float right,
                                      float bottom, float split, int alpha) {
        if (alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA
                || right <= left || bottom <= top) {
            return;
        }
        int edge = EDGE_WIDTH;
        int ring = WIDTH;
        int cell = LostTalesUiFramedButton.CORNER;
        int arm = CORNER_ARM;
        float span = bottom - top + edge;
        float edgeTop = top - edge;
        float between = right - left - 2 * arm;
        drawEdge(false, false, left + arm, edgeTop, between,
                edgeAlphaAt(alpha, right, left, left + arm),
                edgeAlphaAt(alpha, right, left, right - arm));
        drawEdge(true, false, left - edge, top + arm, split - top - arm,
                rampAlpha(alpha, bottom, span, top + arm),
                rampAlpha(alpha, bottom, span, split));
        drawEdge(true, true, right, top + arm, split - top - arm,
                rampDownAlpha(alpha, edgeTop, span, top + arm),
                rampDownAlpha(alpha, edgeTop, span, split));
        drawCorner(LostTalesUiSheet.FRAME_LIT_TOP_LEFT, left - ring,
                top - ring, false, false,
                rampAlpha(alpha, bottom, span, top),
                rampAlpha(alpha, bottom, span, top + arm),
                edgeAlphaAt(alpha, right, left, left),
                edgeAlphaAt(alpha, right, left, left + arm));
        drawCorner(LostTalesUiSheet.FRAME_LIT_TOP_RIGHT,
                right + ring - cell, top - ring, true, false,
                rampDownAlpha(alpha, edgeTop, span, top),
                rampDownAlpha(alpha, edgeTop, span, top + arm),
                edgeAlphaAt(alpha, right, left, right),
                edgeAlphaAt(alpha, right, left, right - arm));
    }

    public static void drawEdgesBelow(float left, float top, float right,
                                      float bottom, float split, int alpha) {
        if (alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA
                || right <= left || bottom <= top) {
            return;
        }
        int edge = EDGE_WIDTH;
        int ring = WIDTH;
        int cell = LostTalesUiFramedButton.CORNER;
        int arm = CORNER_ARM;
        float span = bottom - top + edge;
        float edgeTop = top - edge;
        drawEdge(true, false, left - edge, split, bottom - arm - split,
                rampAlpha(alpha, bottom, span, split),
                rampAlpha(alpha, bottom, span, bottom - arm));
        drawEdge(true, true, right, split, bottom - arm - split,
                rampDownAlpha(alpha, edgeTop, span, split),
                rampDownAlpha(alpha, edgeTop, span, bottom - arm));
        drawEdge(false, true, left + arm, bottom, right - left - 2 * arm,
                edgeAlphaAt(alpha, left, right, left + arm),
                edgeAlphaAt(alpha, left, right, right - arm));
        drawCorner(LostTalesUiSheet.FRAME_LIT_BOTTOM_LEFT, left - ring,
                bottom + ring - cell, false, true,
                rampAlpha(alpha, bottom, span, bottom),
                rampAlpha(alpha, bottom, span, bottom - arm),
                edgeAlphaAt(alpha, left, right, left),
                edgeAlphaAt(alpha, left, right, left + arm));
        drawCorner(LostTalesUiSheet.FRAME_LIT_BOTTOM_RIGHT,
                right + ring - cell, bottom + ring - cell, true, true,
                rampDownAlpha(alpha, edgeTop, span, bottom),
                rampDownAlpha(alpha, edgeTop, span, bottom - arm),
                edgeAlphaAt(alpha, left, right, right),
                edgeAlphaAt(alpha, left, right, right - arm));
    }

    static int cornerTexel(boolean far, int depth) {
        return far ? LostTalesUiFramedButton.CORNER - 1 - depth : depth;
    }

    static int bendAlpha(int sideNear, int sideFar, int crossNear,
                         int crossFar) {
        float first = 0.5F / CORNER_ARM;
        return Math.round((sideNear + (sideFar - sideNear) * first
                + crossNear + (crossFar - crossNear) * first) / 2.0F);
    }

    static void drawCorner(LostTalesUiSheet corner, float cellX, float cellY,
                           boolean right, boolean bottom, int sideNear,
                           int sideFar, int crossNear, int crossFar) {
        int ring = WIDTH;
        int u = corner.getTextureU();
        int v = corner.getTextureV();
        int column = cornerTexel(right, EDGE_LINE);
        int row = cornerTexel(bottom, EDGE_LINE);
        int sideFirst = bottom ? 0 : ring;
        int crossFirst = right ? 0 : ring;
        LostTalesUiSheet.drawFading(u + column, v + sideFirst, CORNER_ARM,
                true, cellX + column, cellY + sideFirst, CORNER_ARM,
                bottom ? sideFar : sideNear, bottom ? sideNear : sideFar);
        LostTalesUiSheet.drawFading(u + crossFirst, v + row, CORNER_ARM,
                false, cellX + crossFirst, cellY + row, CORNER_ARM,
                right ? crossFar : crossNear, right ? crossNear : crossFar);
        int bendColumn = cornerTexel(right, ring);
        int bendRow = cornerTexel(bottom, ring);
        int bend = bendAlpha(sideNear, sideFar, crossNear, crossFar);
        LostTalesUiSheet.drawFading(u + bendColumn, v + bendRow, 1, true,
                cellX + bendColumn, cellY + bendRow, 1.0F, bend, bend);
    }

    static LostTalesUiSheet edgeCorner(boolean side, boolean far) {
        if (side) {
            return far ? LostTalesUiSheet.FRAME_LIT_TOP_RIGHT
                    : LostTalesUiSheet.FRAME_LIT_TOP_LEFT;
        }
        return far ? LostTalesUiSheet.FRAME_LIT_BOTTOM_LEFT
                : LostTalesUiSheet.FRAME_LIT_TOP_LEFT;
    }

    static void drawEdge(boolean side, boolean far, float x, float y,
                         float length, int startAlpha, int endAlpha) {
        LostTalesUiSheet corner = edgeCorner(side, far);
        int innermost = LostTalesUiFramedButton.CORNER - 1;
        int line = cornerTexel(far, EDGE_LINE);
        LostTalesUiSheet.drawFading(
                corner.getTextureU() + (side ? line : innermost),
                corner.getTextureV() + (side ? innermost : line), 1, side,
                x, y, length, startAlpha, endAlpha);
    }

    static int edgeAlphaAt(int alpha, float full, float gone, float x) {
        float span = Math.abs(gone - full);
        if (span <= 0.0F) {
            return 0;
        }
        return Math.round(alpha * Math.max(0.0F,
                Math.min(1.0F, 1.0F - Math.abs(x - full) / span)));
    }

    private static int rampAlpha(int alpha, float rampBottom, float rampSpan,
                                 float y) {
        float share = 1.0F - (rampBottom - y) / rampSpan;
        return Math.round(alpha * Math.max(0.0F, Math.min(1.0F, share)));
    }

    private static int rampDownAlpha(int alpha, float rampTop, float rampSpan,
                                     float y) {
        float share = 1.0F - (y - rampTop) / rampSpan;
        return Math.round(alpha * Math.max(0.0F, Math.min(1.0F, share)));
    }
}
