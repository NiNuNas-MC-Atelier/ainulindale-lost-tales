package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesUiHitBox;

final class SplitDrop {
    static final int LEFT = 0;
    static final int RIGHT = 1;
    static final int TOP = 2;
    static final int BOTTOM = 3;
    static final double REACH = 0.25D;

    private SplitDrop() {}

    static int edgeAt(LostTalesUiHitBox room, double x, double y) {
        if (room == null || room.width <= 0.0D || room.height <= 0.0D
                || !room.contains(x, y)) {
            return -1;
        }
        double[] distances = {
                (x - room.left) / room.width,
                (room.left + room.width - x) / room.width,
                (y - room.top) / room.height,
                (room.top + room.height - y) / room.height};
        int nearest = -1;
        for (int edge = LEFT; edge <= BOTTOM; edge++) {
            if (distances[edge] < REACH
                    && (nearest < 0 || distances[edge] < distances[nearest])) {
                nearest = edge;
            }
        }
        return nearest;
    }

    static boolean takes(WindowPage front, WindowPage carried) {
        return front != null && carried != null && !front.equals(carried);
    }

    static double[] half(LostTalesUiHitBox room, int edge) {
        return WindowSplit.box(edge == TOP || edge == BOTTOM, 0.5D,
                edge == LEFT || edge == TOP, room.left, room.top,
                room.left + room.width, room.top + room.height);
    }
}
