package com.ninuna.losttales.client.window;

import org.lwjgl.input.Keyboard;

public final class SnapKeys {
    public enum Direction {
        LEFT,
        RIGHT,
        UP,
        DOWN
    }

    private SnapKeys() {}

    public static Direction direction(int keyCode) {
        switch (keyCode) {
            case Keyboard.KEY_LEFT:
                return Direction.LEFT;
            case Keyboard.KEY_RIGHT:
                return Direction.RIGHT;
            case Keyboard.KEY_UP:
                return Direction.UP;
            case Keyboard.KEY_DOWN:
                return Direction.DOWN;
            default:
                return null;
        }
    }

    public static Window.ScreenFill next(Window.ScreenFill from,
                                      Direction direction) {
        Window.ScreenFill fill = from == null
                ? Window.ScreenFill.NONE : from;
        if (direction == null) {
            return fill;
        }
        switch (direction) {
            case LEFT:
                return sideways(fill, true);
            case RIGHT:
                return sideways(fill, false);
            case UP:
                return up(fill);
            default:
                return down(fill);
        }
    }

    private static Window.ScreenFill sideways(Window.ScreenFill fill,
                                                  boolean left) {
        if (fill == Window.ScreenFill.LEFT) {
            return left ? Window.ScreenFill.LEFT_TWO_THIRDS
                    : Window.ScreenFill.NONE;
        }
        if (fill == Window.ScreenFill.LEFT_TWO_THIRDS) {
            return left ? Window.ScreenFill.LEFT_THIRD
                    : Window.ScreenFill.NONE;
        }
        if (fill == Window.ScreenFill.LEFT_THIRD) {
            return left ? Window.ScreenFill.LEFT
                    : Window.ScreenFill.NONE;
        }
        if (fill == Window.ScreenFill.RIGHT) {
            return left ? Window.ScreenFill.NONE
                    : Window.ScreenFill.RIGHT_TWO_THIRDS;
        }
        if (fill == Window.ScreenFill.RIGHT_TWO_THIRDS) {
            return left ? Window.ScreenFill.NONE
                    : Window.ScreenFill.RIGHT_THIRD;
        }
        if (fill == Window.ScreenFill.RIGHT_THIRD) {
            return left ? Window.ScreenFill.NONE
                    : Window.ScreenFill.RIGHT;
        }
        if (fill == Window.ScreenFill.TOP_LEFT
                || fill == Window.ScreenFill.TOP_RIGHT) {
            return left ? Window.ScreenFill.TOP_LEFT
                    : Window.ScreenFill.TOP_RIGHT;
        }
        if (fill == Window.ScreenFill.BOTTOM_LEFT
                || fill == Window.ScreenFill.BOTTOM_RIGHT) {
            return left ? Window.ScreenFill.BOTTOM_LEFT
                    : Window.ScreenFill.BOTTOM_RIGHT;
        }
        return left ? Window.ScreenFill.LEFT : Window.ScreenFill.RIGHT;
    }

    private static Window.ScreenFill up(Window.ScreenFill fill) {
        if (fill == Window.ScreenFill.LEFT) {
            return Window.ScreenFill.TOP_LEFT;
        }
        if (fill == Window.ScreenFill.RIGHT) {
            return Window.ScreenFill.TOP_RIGHT;
        }
        if (fill == Window.ScreenFill.BOTTOM_LEFT) {
            return Window.ScreenFill.LEFT;
        }
        if (fill == Window.ScreenFill.BOTTOM_RIGHT) {
            return Window.ScreenFill.RIGHT;
        }
        return Window.ScreenFill.FULL;
    }

    private static Window.ScreenFill down(Window.ScreenFill fill) {
        if (fill == Window.ScreenFill.LEFT) {
            return Window.ScreenFill.BOTTOM_LEFT;
        }
        if (fill == Window.ScreenFill.RIGHT) {
            return Window.ScreenFill.BOTTOM_RIGHT;
        }
        if (fill == Window.ScreenFill.TOP_LEFT) {
            return Window.ScreenFill.LEFT;
        }
        if (fill == Window.ScreenFill.TOP_RIGHT) {
            return Window.ScreenFill.RIGHT;
        }
        if (fill == Window.ScreenFill.BOTTOM_LEFT
                || fill == Window.ScreenFill.BOTTOM_RIGHT) {
            return fill;
        }
        return Window.ScreenFill.NONE;
    }
}
