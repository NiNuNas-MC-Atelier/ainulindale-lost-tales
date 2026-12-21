package com.ninuna.losttales.gui.screen.missive;

import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;

final class MissiveBoardLayout {
    public static final int MARGIN_X = MenuWindow.PADDING_X;
    public static final int MARGIN_Y = MenuWindow.PADDING_Y;
    static final int GUTTER = 10;
    static final int LIST_MIN_WIDTH = 120;
    static final int LIST_MAX_WIDTH = 170;
    static final int LETTER_MIN_WIDTH = 160;
    static final int MIN_SPLIT_WIDTH = MenuWindow.PADDING_X + LIST_MIN_WIDTH
            + 2 * GUTTER + 1 + LETTER_MIN_WIDTH + MARGIN_X;
    static final int ROW_LINES = 2;

    private final int pageWidth;
    private final int pageHeight;
    private final int listWidth;
    private final boolean listOut;
    private final int lineHeight;

    MissiveBoardLayout(int pageWidth, int pageHeight, boolean listOut,
                       int lineHeight) {
        this.pageWidth = Math.max(0, pageWidth);
        this.pageHeight = Math.max(0, pageHeight);
        this.listWidth = Math.max(LIST_MIN_WIDTH,
                Math.min(LIST_MAX_WIDTH, this.pageWidth / 3));
        this.listOut = listOut;
        this.lineHeight = Math.max(1, lineHeight);
    }

    boolean isWide() {
        return this.pageWidth >= MIN_SPLIT_WIDTH;
    }

    boolean isSplit() {
        return isWide() && this.listOut;
    }

    private LostTalesUiHitBox body() {
        return new LostTalesUiHitBox(MARGIN_X, MARGIN_Y,
                Math.max(0, this.pageWidth - 2 * MARGIN_X),
                Math.max(0, this.pageHeight - 2 * MARGIN_Y));
    }

    private static LostTalesUiHitBox none() {
        return new LostTalesUiHitBox(0, 0, 0, 0);
    }

    LostTalesUiHitBox list() {
        if (!this.listOut) {
            return none();
        }
        if (!isWide()) {
            return new LostTalesUiHitBox(0, 0, this.pageWidth,
                    this.pageHeight);
        }
        return new LostTalesUiHitBox(0, 0,
                this.listWidth + 2 * MenuWindow.PADDING_X, this.pageHeight);
    }

    LostTalesUiHitBox band() {
        LostTalesUiHitBox list = list();
        return new LostTalesUiHitBox(list.left,
                list.top + MenuWindow.PADDING_Y, list.width,
                Math.max(0.0D, list.height - 2 * MenuWindow.PADDING_Y));
    }

    int textLeft() {
        return (int)list().left + MenuWindow.PADDING_X;
    }

    int textRight() {
        return (int)list().right() - MenuWindow.PADDING_X;
    }

    int lineHeight() {
        return this.lineHeight;
    }

    int rowHeight() {
        return ROW_LINES * this.lineHeight;
    }

    LostTalesUiHitBox divider() {
        if (!isSplit()) {
            return none();
        }
        LostTalesUiHitBox body = body();
        return new LostTalesUiHitBox(textRight() + GUTTER, body.top, 1,
                body.height);
    }

    LostTalesUiHitBox letter() {
        if (!isSplit()) {
            return this.listOut ? none() : body();
        }
        int left = (int)divider().right() + GUTTER;
        return new LostTalesUiHitBox(left, MARGIN_Y,
                Math.max(0, this.pageWidth - MARGIN_X - left),
                Math.max(0, this.pageHeight - 2 * MARGIN_Y));
    }

    LostTalesUiHitBox row(int index, double scroll) {
        LostTalesUiHitBox list = list();
        return new LostTalesUiHitBox(list.left, band().top - scroll
                + index * rowHeight(), list.width, rowHeight());
    }

    int rowAt(double x, double y, double scroll, int rows) {
        LostTalesUiHitBox band = band();
        if (!band.contains(x, y)) {
            return -1;
        }
        int index = (int)Math.floor((y - band.top + scroll) / rowHeight());
        return index >= 0 && index < rows ? index : -1;
    }

    int maxListScroll(int rows) {
        return Math.max(0, rows * rowHeight() - (int)band().height);
    }
}
