package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesUiCornerCut;
import com.ninuna.losttales.gui.style.LostTalesUiCornerMark;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;

public final class TabMark {
    public static final int[] TILE_INK_LEFT = {1, 0, 0, 0, 0, 0, 1};
    private static final int TILE_HEIGHT = LostTalesUiSheet.COUNT_1.getHeight();
    public static final TabMark NONE = new TabMark(0, false);
    public static final TabMark UNREAD = new TabMark(0, true);

    private final int pings;
    private final boolean unread;

    private TabMark(int pings, boolean unread) {
        this.pings = pings;
        this.unread = unread;
    }

    public static TabMark pings(int count) {
        return count > 0 ? new TabMark(count, true) : NONE;
    }

    public static TabMark of(WindowPage tab) {
        return tab == null ? NONE : tab.mark();
    }

    public static TabMark combined(Iterable<? extends WindowPage> tabs) {
        int pings = 0;
        boolean unread = false;
        for (WindowPage tab : tabs) {
            TabMark mark = of(tab);
            pings += mark.pings;
            unread |= mark.unread;
        }
        return pings > 0 ? pings(pings) : unread ? UNREAD : NONE;
    }

    public boolean isNone() {
        return !this.unread;
    }

    public int count() {
        return this.pings;
    }

    public int width() {
        return this.pings > 0 ? LostTalesUiSheet.countTileWidth(this.pings)
                : LostTalesUiSheet.PRESENCE_SELECTED.getWidth();
    }

    public int height() {
        return this.pings > 0 ? TILE_HEIGHT
                : LostTalesUiSheet.PRESENCE_SELECTED.getHeight();
    }

    public int[] inkLeft() {
        return this.pings > 0 ? TILE_INK_LEFT : LostTalesUiCornerMark.SPHERE_INK_LEFT;
    }

    public float markX(float iconX, float iconSize) {
        return iconX + iconSize + LostTalesUiCornerMark.OVERHANG_X - width();
    }

    public float markY(float iconY, float iconSize) {
        return iconY + iconSize + LostTalesUiCornerMark.OVERHANG_Y - height();
    }

    public LostTalesUiCornerCut cut(float iconX, float iconY, float iconSize) {
        return isNone() ? LostTalesUiCornerCut.NONE
                : LostTalesUiCornerCut.around(markX(iconX, iconSize),
                        markY(iconY, iconSize), inkLeft());
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof TabMark)) {
            return false;
        }
        TabMark mark = (TabMark)other;
        return this.pings == mark.pings && this.unread == mark.unread;
    }

    @Override
    public int hashCode() {
        return this.pings * 2 + (this.unread ? 1 : 0);
    }

    public void draw(float iconX, float iconY, float iconSize, int alpha) {
        drawAt(markX(iconX, iconSize), markY(iconY, iconSize), alpha);
    }

    public void drawAt(float x, float y, int alpha) {
        if (isNone()) {
            return;
        }
        if (this.pings > 0) {
            LostTalesUiSheet.drawCountTile(this.pings, x, y, alpha);
        } else {
            LostTalesUiSheet.PRESENCE_SELECTED.drawWithShadow(x, y, alpha);
        }
    }
}
