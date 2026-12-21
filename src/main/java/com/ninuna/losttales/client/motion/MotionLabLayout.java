package com.ninuna.losttales.client.motion;

import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;

final class MotionLabLayout {
    static final int GUTTER = 10;
    static final int LIST_MIN_WIDTH = 120;
    static final int LIST_MAX_WIDTH = 170;
    static final int CONTENT_MIN_WIDTH = 180;
    static final int MIN_SPLIT_WIDTH = LIST_MIN_WIDTH + 2 * GUTTER + 1
            + 2 * MenuWindow.PADDING_X + CONTENT_MIN_WIDTH;
    static final int ABOUT_LINE = 10;
    static final int MAX_ABOUT_LINES = 6;
    static final int MIN_ROWS = 4;
    static final int GAP = 4;
    static final int SAMPLE_MIN_HEIGHT = 32;
    static final int SAMPLE_MAX_HEIGHT = 64;
    static final int STEPPER_MIN_WIDTH = 72;
    static final int STEPPER_MAX_WIDTH = 110;

    private final int pageWidth;
    private final int pageHeight;
    private final int rowHeight;
    private final int listWidth;
    private final boolean listOut;
    private final int aboutLines;

    MotionLabLayout(int pageWidth, int pageHeight, int rowHeight,
                    boolean listOut, int aboutLines) {
        this.pageWidth = Math.max(0, pageWidth);
        this.pageHeight = Math.max(0, pageHeight);
        this.rowHeight = Math.max(1, rowHeight);
        this.listWidth = Math.max(LIST_MIN_WIDTH,
                Math.min(LIST_MAX_WIDTH, this.pageWidth / 3));
        this.listOut = listOut;
        this.aboutLines = Math.max(0, aboutLines);
    }

    int rowHeight() {
        return this.rowHeight;
    }

    boolean isWide() {
        return this.pageWidth >= MIN_SPLIT_WIDTH;
    }

    boolean isSplit() {
        return isWide() && this.listOut;
    }

    private LostTalesUiHitBox body() {
        return new LostTalesUiHitBox(0, MenuWindow.PADDING_Y, this.pageWidth,
                Math.max(0, this.pageHeight - 2 * MenuWindow.PADDING_Y));
    }

    private static LostTalesUiHitBox none() {
        return new LostTalesUiHitBox(0, 0, 0, 0);
    }

    LostTalesUiHitBox list() {
        if (!this.listOut) {
            return none();
        }
        LostTalesUiHitBox body = body();
        if (!isWide()) {
            return body;
        }
        return new LostTalesUiHitBox(0, body.top, this.listWidth,
                body.height);
    }

    LostTalesUiHitBox divider() {
        if (!isSplit()) {
            return none();
        }
        LostTalesUiHitBox list = list();
        return new LostTalesUiHitBox(list.right() + GUTTER, list.top, 1,
                list.height);
    }

    LostTalesUiHitBox content() {
        if (!isSplit()) {
            return this.listOut ? none() : body();
        }
        int left = (int)divider().right() + GUTTER;
        LostTalesUiHitBox body = body();
        return new LostTalesUiHitBox(left, body.top,
                Math.max(0, this.pageWidth - left), body.height);
    }

    LostTalesUiHitBox column() {
        LostTalesUiHitBox content = content();
        if (content.width <= 0) {
            return none();
        }
        return new LostTalesUiHitBox(content.left + MenuWindow.PADDING_X,
                content.top, Math.max(0.0D,
                        content.width - 2 * MenuWindow.PADDING_X),
                content.height);
    }

    LostTalesUiHitBox name() {
        LostTalesUiHitBox column = column();
        return new LostTalesUiHitBox(column.left, column.top, column.width,
                column.width <= 0 ? 0 : this.rowHeight);
    }

    int aboutLines() {
        LostTalesUiHitBox content = content();
        if (content.width <= 0) {
            return 0;
        }
        int room = (int)content.height - this.rowHeight - GAP - sampleHeight()
                - MenuWindow.PADDING_Y - MIN_ROWS * this.rowHeight;
        return Math.max(0, Math.min(Math.min(this.aboutLines, MAX_ABOUT_LINES),
                room / ABOUT_LINE));
    }

    LostTalesUiHitBox about() {
        LostTalesUiHitBox name = name();
        return new LostTalesUiHitBox(name.left, name.bottom(), name.width,
                aboutLines() * ABOUT_LINE);
    }

    private int sampleHeight() {
        return Math.max(SAMPLE_MIN_HEIGHT, Math.min(SAMPLE_MAX_HEIGHT,
                (int)content().height / 3));
    }

    LostTalesUiHitBox sample() {
        LostTalesUiHitBox column = column();
        if (column.width <= 0) {
            return none();
        }
        return new LostTalesUiHitBox(column.left, about().bottom() + GAP,
                column.width, sampleHeight());
    }

    LostTalesUiHitBox rows() {
        LostTalesUiHitBox content = content();
        if (content.width <= 0) {
            return none();
        }
        double top = sample().bottom() + MenuWindow.PADDING_Y;
        return new LostTalesUiHitBox(content.left, top, content.width,
                Math.max(0.0D, content.bottom() - top));
    }

    int rowLeft() {
        return (int)rows().left + MenuWindow.PADDING_X;
    }

    int rowRight() {
        return (int)rows().right() - MenuWindow.PADDING_X;
    }

    int stepperWidth() {
        return Math.max(STEPPER_MIN_WIDTH, Math.min(STEPPER_MAX_WIDTH,
                (rowRight() - rowLeft()) * 2 / 5));
    }

    int labelWidth() {
        return Math.max(0, rowRight() - rowLeft() - stepperWidth() - MenuWindow.VALUE_GAP);
    }

    LostTalesUiHitBox less(double top) {
        return new LostTalesUiHitBox(rowRight() - stepperWidth(), top,
                MenuWindow.STEPPER_CELL, this.rowHeight);
    }

    LostTalesUiHitBox value(double top) {
        LostTalesUiHitBox less = less(top);
        return new LostTalesUiHitBox(less.right(), top,
                Math.max(0, stepperWidth() - 2 * MenuWindow.STEPPER_CELL), this.rowHeight);
    }

    LostTalesUiHitBox more(double top) {
        return new LostTalesUiHitBox(rowRight() - MenuWindow.STEPPER_CELL, top,
                MenuWindow.STEPPER_CELL, this.rowHeight);
    }
}
