package com.ninuna.losttales.client.chat;

import java.util.Arrays;

public final class ChatLineBands {
    private static final int INITIAL_CAPACITY = 24;

    private int[] viewIndex = new int[INITIAL_CAPACITY];
    private float[] left = new float[INITIAL_CAPACITY];
    private float[] reach = new float[INITIAL_CAPACITY];
    private float[] right = new float[INITIAL_CAPACITY];
    private float[] top = new float[INITIAL_CAPACITY];
    private float[] bottom = new float[INITIAL_CAPACITY];
    private float[] pivot = new float[INITIAL_CAPACITY];
    private float[] rowScale = new float[INITIAL_CAPACITY];
    private int count;
    private float scale = 1.0F;
    private Object source;
    private int sourceSize;

    public void reset(Object source, int sourceSize, float scale) {
        this.count = 0;
        this.source = source;
        this.sourceSize = sourceSize;
        this.scale = scale <= 0.0F ? 1.0F : scale;
    }

    void add(int lineViewIndex, float bandLeft, float bandRight,
             float bandTop, float bandBottom, float rowPivot,
             float rowScale, float reachLeft) {
        if (this.count == this.viewIndex.length) {
            int capacity = this.viewIndex.length * 2;
            this.viewIndex = Arrays.copyOf(this.viewIndex, capacity);
            this.left = Arrays.copyOf(this.left, capacity);
            this.reach = Arrays.copyOf(this.reach, capacity);
            this.right = Arrays.copyOf(this.right, capacity);
            this.top = Arrays.copyOf(this.top, capacity);
            this.bottom = Arrays.copyOf(this.bottom, capacity);
            this.pivot = Arrays.copyOf(this.pivot, capacity);
            this.rowScale = Arrays.copyOf(this.rowScale, capacity);
        }
        this.viewIndex[this.count] = lineViewIndex;
        this.left[this.count] = bandLeft;
        this.reach[this.count] = Math.min(bandLeft, reachLeft);
        this.right[this.count] = bandRight;
        this.top[this.count] = Math.min(bandTop, bandBottom);
        this.bottom[this.count] = Math.max(bandTop, bandBottom);
        this.pivot[this.count] = rowPivot;
        this.rowScale[this.count] = rowScale > 0.0F ? rowScale : 1.0F;
        this.count++;
    }

    boolean describes(Object lines, int size) {
        return this.source == lines && this.sourceSize == size;
    }

    int find(float x, float y) {
        for (int index = 0; index < this.count; index++) {
            if (y >= this.top[index] && y < this.bottom[index]
                    && x >= this.reach[index] && x < this.right[index]) {
                return index;
            }
        }
        return -1;
    }

    int viewIndexOf(int band) {
        return this.viewIndex[band];
    }

    float leftOf(int band) {
        return this.left[band];
    }

    float localX(int band, float screenX) {
        float x = (screenX - this.left[band]) / this.scale;
        return this.pivot[band] + (x - this.pivot[band]) / this.rowScale[band];
    }
}
