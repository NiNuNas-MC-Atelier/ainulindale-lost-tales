package com.ninuna.losttales.client.camera;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public final class StageLayout {
    public static final int MARGIN = 8;
    public static final int MIN_WIDTH = 48;
    private static final float FIGURE_FIT = 0.78F;
    private static final float BASELINE_FRACTION = 0.88F;

    private final int left;
    private final int top;
    private final int width;
    private final int height;

    private StageLayout(int left, int top, int width, int height) {
        this.left = left;
        this.top = top;
        this.width = width;
        this.height = height;
    }

    public static StageLayout of(int screenWidth, int screenHeight,
                                 List<int[]> covered) {
        int screenW = Math.max(1, screenWidth);
        int screenH = Math.max(1, screenHeight);
        List<int[]> spans = new ArrayList<int[]>();
        if (covered != null) {
            for (int[] span : covered) {
                if (span != null && span.length == 2 && span[1] > span[0]) {
                    spans.add(new int[] {Math.max(0, span[0]),
                            Math.min(screenW, span[1])});
                }
            }
        }
        Collections.sort(spans, new Comparator<int[]>() {
            @Override
            public int compare(int[] a, int[] b) {
                return a[0] < b[0] ? -1 : a[0] > b[0] ? 1 : 0;
            }
        });
        int bestLeft = 0;
        int bestRight = 0;
        int from = 0;
        for (int[] span : spans) {
            if (span[0] - from > bestRight - bestLeft) {
                bestLeft = from;
                bestRight = span[0];
            }
            from = Math.max(from, span[1]);
        }
        if (screenW - from > bestRight - bestLeft) {
            bestLeft = from;
            bestRight = screenW;
        }
        int innerLeft = bestLeft + MARGIN;
        int innerWidth = bestRight - bestLeft - 2 * MARGIN;
        if (innerWidth < MIN_WIDTH) {
            innerLeft = MARGIN;
            innerWidth = Math.max(1, screenW - 2 * MARGIN);
        }
        return new StageLayout(innerLeft, MARGIN, innerWidth,
                Math.max(1, screenH - 2 * MARGIN));
    }

    public int getLeft() { return this.left; }
    public int getTop() { return this.top; }
    public int getWidth() { return this.width; }
    public int getHeight() { return this.height; }
    public int getRight() { return this.left + this.width; }
    public int getBottom() { return this.top + this.height; }

    public boolean contains(double x, double y) {
        return x >= this.left && x < getRight() && y >= this.top
                && y < getBottom();
    }

    public float getFigureCenterX() {
        return this.left + this.width / 2.0F;
    }

    public float getFigureBaselineY() {
        return this.top + this.height * BASELINE_FRACTION;
    }

    public int getFigureFitHeight() {
        return Math.max(16, Math.round(this.height * FIGURE_FIT));
    }

    public float getFigureMiddleY() {
        return getFigureBaselineY() - getFigureFitHeight() / 2.0F;
    }
}
