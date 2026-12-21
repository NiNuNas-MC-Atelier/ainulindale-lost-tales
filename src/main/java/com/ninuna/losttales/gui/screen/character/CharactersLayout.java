package com.ninuna.losttales.gui.screen.character;

import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;

public final class CharactersLayout {
    public static final int MARGIN_X = MenuWindow.PADDING_X;
    public static final int MARGIN_Y = MenuWindow.PADDING_Y;
    public static final int GUTTER = 10;
    public static final int ROSTER_MIN_WIDTH = 120;
    public static final int ROSTER_MAX_WIDTH = 170;
    public static final int PROFILE_MIN_WIDTH = 150;
    public static final int MIN_SPLIT_WIDTH =
            2 * MARGIN_X + ROSTER_MIN_WIDTH + 2 * GUTTER + 1 + PROFILE_MIN_WIDTH;

    private final int pageWidth;
    private final int pageHeight;
    private final int rosterWidth;
    private final boolean rosterOut;

    public CharactersLayout(int pageWidth, int pageHeight, boolean rosterOut) {
        this.pageWidth = Math.max(0, pageWidth);
        this.pageHeight = Math.max(0, pageHeight);
        this.rosterWidth = Math.max(ROSTER_MIN_WIDTH,
                Math.min(ROSTER_MAX_WIDTH, this.pageWidth / 3));
        this.rosterOut = rosterOut;
    }

    public boolean isWide() {
        return this.pageWidth >= MIN_SPLIT_WIDTH;
    }

    public boolean isSplit() {
        return isWide() && this.rosterOut;
    }

    private LostTalesUiHitBox body() {
        return new LostTalesUiHitBox(MARGIN_X, MARGIN_Y,
                Math.max(0, this.pageWidth - 2 * MARGIN_X),
                Math.max(0, this.pageHeight - 2 * MARGIN_Y));
    }

    private static LostTalesUiHitBox none() {
        return new LostTalesUiHitBox(0, 0, 0, 0);
    }

    public LostTalesUiHitBox roster() {
        if (!this.rosterOut) {
            return none();
        }
        if (!isWide()) {
            return body();
        }
        LostTalesUiHitBox body = body();
        return new LostTalesUiHitBox(MARGIN_X, MARGIN_Y, this.rosterWidth,
                body.height);
    }

    public LostTalesUiHitBox divider() {
        if (!isSplit()) {
            return none();
        }
        LostTalesUiHitBox roster = roster();
        return new LostTalesUiHitBox(roster.right() + GUTTER, roster.top, 1,
                roster.height);
    }

    public LostTalesUiHitBox profile() {
        if (!isSplit()) {
            return this.rosterOut ? none() : body();
        }
        int left = (int)divider().right() + GUTTER;
        return new LostTalesUiHitBox(left, MARGIN_Y,
                Math.max(0, this.pageWidth - MARGIN_X - left),
                Math.max(0, this.pageHeight - 2 * MARGIN_Y));
    }
}
