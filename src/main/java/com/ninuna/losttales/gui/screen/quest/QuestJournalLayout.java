package com.ninuna.losttales.gui.screen.quest;

import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.client.window.WindowLists;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;

public final class QuestJournalLayout {

    public static final int MARGIN_X = MenuWindow.PADDING_X;
    public static final int MARGIN_Y = MenuWindow.PADDING_Y;
    public static final int GUTTER = 10;
    public static final int LIST_MIN_WIDTH = 150;
    public static final int LIST_MAX_WIDTH = 220;
    public static final int MIN_SPLIT_WIDTH =
            LIST_MIN_WIDTH + 2 * GUTTER + 1 + 120 + MARGIN_X;

    private final int pageWidth;
    private final int pageHeight;
    private final int listWidth;
    private final boolean listOut;

    public QuestJournalLayout(int pageWidth, int pageHeight,
                              boolean listOut) {
        this.pageWidth = Math.max(0, pageWidth);
        this.pageHeight = Math.max(0, pageHeight);
        this.listWidth = Math.max(LIST_MIN_WIDTH,
                Math.min(LIST_MAX_WIDTH, this.pageWidth / 3));
        this.listOut = listOut;
    }

    public boolean isWide() {
        return this.pageWidth >= MIN_SPLIT_WIDTH;
    }

    public boolean isSplit() {
        return isWide() && this.listOut;
    }

    public int bodyTop() {
        return MARGIN_Y;
    }

    public int bodyBottom() {
        return Math.max(MARGIN_Y, this.pageHeight - MARGIN_Y);
    }

    private LostTalesUiHitBox body() {
        return new LostTalesUiHitBox(MARGIN_X, bodyTop(),
                Math.max(0, this.pageWidth - 2 * MARGIN_X),
                Math.max(0, bodyBottom() - bodyTop()));
    }

    private static LostTalesUiHitBox none() {
        return new LostTalesUiHitBox(0, 0, 0, 0);
    }

    public LostTalesUiHitBox list() {
        if (!this.listOut) {
            return none();
        }
        return new LostTalesUiHitBox(0, MenuWindow.PADDING_Y,
                isWide() ? this.listWidth : this.pageWidth,
                Math.max(0, this.pageHeight - 2 * MenuWindow.PADDING_Y));
    }

    public LostTalesUiHitBox listRows() {
        LostTalesUiHitBox list = list();
        return new LostTalesUiHitBox(list.left + MenuWindow.PADDING_X,
                list.top, Math.max(0, list.width - 2 * MenuWindow.PADDING_X),
                list.height);
    }

    public LostTalesUiHitBox divider() {
        if (!isSplit()) {
            return none();
        }
        return new LostTalesUiHitBox(list().right() + GUTTER, bodyTop(), 1,
                Math.max(0, bodyBottom() - bodyTop()));
    }

    public LostTalesUiHitBox detail() {
        if (!isSplit()) {
            return this.listOut ? none() : body();
        }
        int left = (int)divider().right() + GUTTER;
        return new LostTalesUiHitBox(left, bodyTop(),
                Math.max(0, this.pageWidth - MARGIN_X - left),
                Math.max(0, bodyBottom() - bodyTop()));
    }

    public LostTalesUiHitBox detailRows() {
        LostTalesUiHitBox detail = detail();
        return new LostTalesUiHitBox(detail.left, detail.top,
                Math.max(0, detail.width - WindowLists.SCROLLBAR_ROOM - 2),
                detail.height);
    }

}
