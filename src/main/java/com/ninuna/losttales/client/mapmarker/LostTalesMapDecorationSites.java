package com.ninuna.losttales.client.mapmarker;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
final class LostTalesMapDecorationSites {
    private static final int CELLS_PER_FRAME = 4500;
    private static final int INITIAL_CAPACITY = 2048;

    private float[] positions = new float[INITIAL_CAPACITY * 2];
    private int[] cells = new int[INITIAL_CAPACITY * 2];
    private int count;

    private int cursorX;
    private int cursorY;
    private boolean complete;
    private int builtForWidth;
    private int builtForHeight;
    private final float[] positionScratch = new float[2];

    interface SiteRule {
        boolean hasSite(int cellX, int cellY);

        void position(int cellX, int cellY, float[] result);

        boolean isGround(float mapX, float mapY);
    }

    int getCount() {
        return this.count;
    }

    float getX(int index) {
        return this.positions[index * 2];
    }

    float getY(int index) {
        return this.positions[index * 2 + 1];
    }

    int getCellX(int index) {
        return this.cells[index * 2];
    }

    int getCellY(int index) {
        return this.cells[index * 2 + 1];
    }

    boolean isComplete() {
        return this.complete;
    }

    void advance(SiteRule rule, float cell, int imageWidth, int imageHeight) {
        if (rule == null || !(cell > 0.0F)
                || imageWidth <= 0 || imageHeight <= 0) {
            return;
        }
        if (imageWidth != this.builtForWidth
                || imageHeight != this.builtForHeight) {
            reset(imageWidth, imageHeight);
        }
        if (this.complete) {
            return;
        }
        int lastX = (int)Math.ceil(imageWidth / cell);
        int lastY = (int)Math.ceil(imageHeight / cell);
        for (int visited = 0; visited < CELLS_PER_FRAME; visited++) {
            if (this.cursorY > lastY) {
                this.complete = true;
                return;
            }
            resolve(rule, this.cursorX, this.cursorY, this.positionScratch);
            this.cursorX++;
            if (this.cursorX > lastX) {
                this.cursorX = 0;
                this.cursorY++;
            }
        }
    }

    private void resolve(
            SiteRule rule, int cellX, int cellY, float[] position) {
        if (!rule.hasSite(cellX, cellY)) {
            return;
        }
        rule.position(cellX, cellY, position);
        if (!rule.isGround(position[0], position[1])) {
            return;
        }
        if (this.count * 2 >= this.cells.length) {
            grow();
        }
        this.positions[this.count * 2] = position[0];
        this.positions[this.count * 2 + 1] = position[1];
        this.cells[this.count * 2] = cellX;
        this.cells[this.count * 2 + 1] = cellY;
        this.count++;
    }

    private void grow() {
        int capacity = this.cells.length;
        float[] grownPositions = new float[capacity * 2];
        System.arraycopy(this.positions, 0, grownPositions, 0, capacity);
        this.positions = grownPositions;
        int[] grownCells = new int[capacity * 2];
        System.arraycopy(this.cells, 0, grownCells, 0, capacity);
        this.cells = grownCells;
    }

    private void reset(int imageWidth, int imageHeight) {
        this.count = 0;
        this.cursorX = 0;
        this.cursorY = 0;
        this.complete = false;
        this.builtForWidth = imageWidth;
        this.builtForHeight = imageHeight;
    }

    void clear() {
        this.positions = new float[INITIAL_CAPACITY * 2];
        this.cells = new int[INITIAL_CAPACITY * 2];
        reset(0, 0);
    }
}
