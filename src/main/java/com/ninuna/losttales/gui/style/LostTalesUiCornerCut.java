package com.ninuna.losttales.gui.style;

// The cut is the mark's own shape grown by a pixel each way, not its box, so a round sphere keeps
// the pixels a box would take. Every mark reaches past the right edge, so each row is cut from one
// column rightward.
public final class LostTalesUiCornerCut {
    public static final LostTalesUiCornerCut NONE =
            new LostTalesUiCornerCut(new float[0], new float[0]);

    private final float[] rows;
    private final float[] columns;

    private LostTalesUiCornerCut(float[] rows, float[] columns) {
        this.rows = rows;
        this.columns = columns;
    }

    public static LostTalesUiCornerCut around(float markX, float markY,
                                              int[] inkLeft) {
        int height = inkLeft.length;
        if (height == 0) {
            return NONE;
        }
        float[] rows = new float[height + 3];
        float[] columns = new float[height + 3];
        for (int row = -1; row <= height; row++) {
            int left = Integer.MAX_VALUE;
            if (row >= 0 && row < height) {
                left = inkLeft[row] - 1;
            }
            if (row - 1 >= 0) {
                left = Math.min(left, inkLeft[row - 1]);
            }
            if (row + 1 < height) {
                left = Math.min(left, inkLeft[row + 1]);
            }
            rows[row + 1] = markY + row;
            columns[row + 1] = markX + left;
        }
        rows[height + 2] = markY + height + 1;
        columns[height + 2] = Float.POSITIVE_INFINITY;
        return new LostTalesUiCornerCut(rows, columns);
    }

    public LostTalesUiCornerCut moved(float dx, float dy) {
        float[] rows = new float[this.rows.length];
        float[] columns = new float[this.columns.length];
        for (int band = 0; band < rows.length; band++) {
            rows[band] = this.rows[band] + dy;
            columns[band] = this.columns[band] + dx;
        }
        return new LostTalesUiCornerCut(rows, columns);
    }

    public boolean isNone() {
        return this.rows.length == 0;
    }

    public int bands() {
        return this.rows.length;
    }

    public float bandTop(int band) {
        return this.rows[band];
    }

    public float bandColumn(int band) {
        return this.columns[band];
    }
}
