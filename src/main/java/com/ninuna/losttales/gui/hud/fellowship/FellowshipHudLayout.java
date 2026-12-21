package com.ninuna.losttales.gui.hud.fellowship;

import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.hud.HudPlacementLayout;

import java.util.Arrays;
import java.util.Comparator;

public final class FellowshipHudLayout {

    public static final int PANEL_WIDTH = 166;
    public static final int ROW_HEIGHT = 29;
    public static final int PANEL_PADDING = WindowStyle.POPUP_INSET;
    public static final int MAX_ROWS = 7;
    public static final int BOX_ROWS = 3;

    private FellowshipHudLayout() {}

    public static Bounds calculate(int screenWidth,
                                   int screenHeight,
                                   double across,
                                   double down,
                                   int rowCount,
                                   int boxRows) {
        int rows = Math.max(1, Math.min(MAX_ROWS, rowCount));
        HudPlacementLayout.Bounds box = HudPlacementLayout.calculate(
                screenWidth, screenHeight, PANEL_WIDTH,
                height(Math.max(1, Math.min(MAX_ROWS, boxRows))),
                across, down);
        HudPlacementLayout.Bounds bounds = HudPlacementLayout.drawn(box,
                PANEL_WIDTH, height(rows), screenWidth, screenHeight);
        return new Bounds(bounds.x, bounds.y,
                bounds.width, bounds.height, rows);
    }

    public static Integer[] nearestFirst(final double[] squaredDistances) {
        Integer[] order = new Integer[squaredDistances.length];
        for (int index = 0; index < order.length; index++) {
            order[index] = Integer.valueOf(index);
        }
        Arrays.sort(order, new Comparator<Integer>() {
            @Override
            public int compare(Integer left, Integer right) {
                double near = squaredDistances[left.intValue()];
                double far = squaredDistances[right.intValue()];
                boolean nearKnown = !Double.isNaN(near);
                boolean farKnown = !Double.isNaN(far);
                if (nearKnown != farKnown) {
                    return nearKnown ? -1 : 1;
                }
                int byDistance = nearKnown ? Double.compare(near, far) : 0;
                return byDistance != 0 ? byDistance : left.compareTo(right);
            }
        });
        return order;
    }

    public static int height(int rowCount) {
        return PANEL_PADDING * 2 + rowCount * ROW_HEIGHT;
    }

    public static final class Bounds {
        public final int x;
        public final int y;
        public final int width;
        public final int height;
        public final int rowCount;

        private Bounds(int x, int y, int width, int height, int rowCount) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.rowCount = rowCount;
        }
    }
}
