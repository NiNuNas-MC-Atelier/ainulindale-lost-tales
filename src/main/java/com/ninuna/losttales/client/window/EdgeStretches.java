package com.ninuna.losttales.client.window;

public final class EdgeStretches {
    private static final int MAX = 4;

    private final float[] starts = new float[MAX];
    private final int[] argbs = new int[MAX];
    private final float[] curveLefts = new float[MAX];
    private final float[] curveRights = new float[MAX];
    private final float[][] weights = new float[MAX][];
    private int count;

    public void clear() {
        this.count = 0;
    }

    public void first(int argb) {
        first(argb, 0.0F, 0.0F, null);
    }

    public void first(int argb, float curveLeft, float curveRight,
                      float[] weights) {
        this.count = 0;
        from(Float.NEGATIVE_INFINITY, argb, curveLeft, curveRight, weights);
    }

    public void from(float fromX, int argb) {
        from(fromX, argb, 0.0F, 0.0F, null);
    }

    public void from(float fromX, int argb, float curveLeft, float curveRight,
                     float[] weights) {
        if (this.count >= MAX) {
            return;
        }
        int index = this.count++;
        this.starts[index] = fromX;
        this.argbs[index] = argb;
        this.curveLefts[index] = curveLeft;
        this.curveRights[index] = curveRight;
        this.weights[index] = weights;
    }

    boolean isEmpty() {
        return this.count == 0;
    }

    void fill(float left, float right, float top, float bottom) {
        for (int index = 0; index < this.count; index++) {
            float from = index == 0 ? left
                    : Math.max(left, this.starts[index]);
            float to = index == this.count - 1 ? right
                    : Math.min(right, this.starts[index + 1]);
            if (to > from) {
                WindowStyle.fillProfiled(from, top, to, bottom,
                        this.argbs[index], this.curveLefts[index],
                        this.curveRights[index], this.weights[index]);
            }
        }
    }
}
