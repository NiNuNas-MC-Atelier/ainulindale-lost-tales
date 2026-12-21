package com.ninuna.losttales.gui.screen.character;

import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;

public final class CharacterEditorLayout {
    public static final int MARGIN_X = MenuWindow.PADDING_X;
    public static final int MARGIN_Y = MenuWindow.PADDING_Y;
    public static final int GUTTER = 6;
    public static final int LIST_MIN_WIDTH = 64;
    public static final int LIST_MAX_WIDTH = 110;
    public static final int SECTION_MIN_WIDTH = 150;
    public static final int MIN_SPLIT_WIDTH =
            LIST_MIN_WIDTH + 2 * GUTTER + 1 + SECTION_MIN_WIDTH + MARGIN_X;

    private final int pageWidth;
    private final int pageHeight;
    private final int listWidth;
    private final boolean listOut;

    public CharacterEditorLayout(int pageWidth, int pageHeight,
                                 boolean listOut) {
        this.pageWidth = Math.max(0, pageWidth);
        this.pageHeight = Math.max(0, pageHeight);
        this.listWidth = Math.max(LIST_MIN_WIDTH,
                Math.min(LIST_MAX_WIDTH, this.pageWidth / 4));
        this.listOut = listOut;
    }

    public boolean isWide() {
        return this.pageWidth >= MIN_SPLIT_WIDTH;
    }

    public boolean isSplit() {
        return isWide() && this.listOut;
    }

    public LostTalesUiHitBox list() {
        if (!this.listOut) {
            return none();
        }
        return new LostTalesUiHitBox(0, MARGIN_Y,
                isWide() ? this.listWidth : this.pageWidth,
                Math.max(0, this.pageHeight - 2 * MARGIN_Y));
    }

    public LostTalesUiHitBox divider() {
        if (!isSplit()) {
            return none();
        }
        return new LostTalesUiHitBox(list().right() + GUTTER, MARGIN_Y, 1,
                Math.max(0, this.pageHeight - 2 * MARGIN_Y));
    }

    public LostTalesUiHitBox section() {
        if (!isSplit()) {
            return this.listOut ? none()
                    : new LostTalesUiHitBox(MARGIN_X, MARGIN_Y,
                            Math.max(0, this.pageWidth - 2 * MARGIN_X),
                            Math.max(0, this.pageHeight - 2 * MARGIN_Y));
        }
        int left = (int)divider().right() + GUTTER;
        return new LostTalesUiHitBox(left, MARGIN_Y,
                Math.max(0, this.pageWidth - MARGIN_X - left),
                Math.max(0, this.pageHeight - 2 * MARGIN_Y));
    }

    private static LostTalesUiHitBox none() {
        return new LostTalesUiHitBox(0, 0, 0, 0);
    }
}
