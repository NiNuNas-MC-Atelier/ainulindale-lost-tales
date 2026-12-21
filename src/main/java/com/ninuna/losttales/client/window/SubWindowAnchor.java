package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiWindowFrame;

public final class SubWindowAnchor {
    public static final int GAP = 2;
    public static final int REACH = GAP + LostTalesUiWindowFrame.WIDTH;
    public final int left;
    public final int top;
    public final int right;
    public final int bottom;
    public final boolean below;
    public final boolean fromRight;
    public final String windowId;

    public SubWindowAnchor(int left, int top, int right, int bottom,
                           boolean below, boolean fromRight,
                           String windowId) {
        this.left = left;
        this.top = top;
        this.right = Math.max(left, right);
        this.bottom = Math.max(top, bottom);
        this.below = below;
        this.fromRight = fromRight;
        this.windowId = windowId;
    }

    public static SubWindowAnchor inward(int left, int top, int right, int bottom,
                         double spaceLeft, double spaceTop,
                         double spaceRight, double spaceBottom,
                         String windowId) {
        double middleX = (spaceLeft + spaceRight) / 2.0D;
        double middleY = (spaceTop + spaceBottom) / 2.0D;
        return new SubWindowAnchor(left, top, right, bottom,
                (top + bottom) / 2.0D < middleY,
                (left + right) / 2.0D > middleX, windowId);
    }

    public static SubWindowAnchor onRow(WindowFrame frame, TabRow.Row row,
                                        int x, int screenWidth,
                                        int screenHeight) {
        return inward(x - 4, TabRow.rowTop(row.rowBottom), x + 4,
                row.rowBottom, frame, screenWidth, screenHeight);
    }

    public static SubWindowAnchor onToolStrip(WindowFrame frame,
                                              TabRow.Row row, int x,
                                              int screenWidth,
                                              int screenHeight) {
        return inward(x - 4, row.rowBottom, x + 4,
                row.rowBottom + WindowPlacement.TOOL_STRIP_HEIGHT, frame,
                screenWidth, screenHeight);
    }

    public LostTalesUiHitBox contentBoxFor(int width, int height,
                                           LostTalesUiHitBox room) {
        int whole = height + SubWindow.STRIP_HEIGHT;
        double roomRight = room.left + room.width;
        double roomBottom = room.top + room.height;
        double belowTop = this.bottom + REACH;
        double aboveTop = this.top - REACH - whole;
        boolean fitsBelow = belowTop + whole <= roomBottom;
        boolean fitsAbove = aboveTop >= room.top;
        boolean opensBelow = this.below ? fitsBelow || !fitsAbove
                : !fitsAbove && fitsBelow;
        double left = Math.max(room.left, Math.min(roomRight - width,
                this.fromRight ? this.right - width : this.left));
        double top = Math.max(room.top, Math.min(roomBottom - whole,
                opensBelow ? belowTop : aboveTop));
        return new LostTalesUiHitBox(Math.floor(left),
                Math.floor(top) + SubWindow.STRIP_HEIGHT, width, height);
    }

    public static LostTalesUiHitBox contentBoxBeside(LostTalesUiHitBox sibling,
                                                     int width, int height,
                                                     LostTalesUiHitBox room) {
        int whole = height + SubWindow.STRIP_HEIGHT;
        int gap = WindowPlacement.WINDOW_GAP;
        double roomRight = room.left + room.width;
        double right = sibling.left + sibling.width + gap;
        double left = right + width <= roomRight ? right
                : sibling.left - gap - width;
        left = Math.max(room.left, Math.min(roomRight - width, left));
        double top = Math.max(room.top, Math.min(room.top + room.height
                - whole, sibling.top));
        return new LostTalesUiHitBox(Math.floor(left),
                Math.floor(top) + SubWindow.STRIP_HEIGHT, width, height);
    }

    public static SubWindowAnchor inward(int left, int top, int right, int bottom,
                         WindowFrame frame, int screenWidth,
                         int screenHeight) {
        if (frame == null || !frame.drawn) {
            return inward(left, top, right, bottom, 0.0D, 0.0D,
                    screenWidth, screenHeight, null);
        }
        double windowLeft = frame.drawnLeft();
        return inward(left, top, right, bottom, windowLeft,
                frame.boxTop + frame.motionY,
                windowLeft + (frame.boxRight - frame.boxLeft),
                frame.boxBottom + frame.motionY, frame.windowId);
    }
}
