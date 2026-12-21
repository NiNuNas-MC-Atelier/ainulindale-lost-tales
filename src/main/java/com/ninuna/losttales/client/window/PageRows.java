package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.input.LostTalesKeyPress;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;

public final class PageRows {
    public interface Taker {
        void take(MenuWindow.Entry entry, String part, boolean back,
                  LostTalesUiHitBox row);
    }

    private final MenuWindow menu;
    private final Taker taker;
    private LostTalesUiHitBox pressBox;
    private double pressX;
    private double pressY;

    public PageRows(Taker taker) {
        this.taker = taker;
        this.menu = new MenuWindow(new MenuWindow.Owner() {
            @Override
            public void take(MenuWindow menu, MenuWindow.Entry entry,
                             String part, boolean back) {
                if (entry != null && entry.isTakeable()
                        && PageRows.this.pressBox != null) {
                    PageRows.this.taker.take(entry, part, back,
                            menu.rowBoxAt(PageRows.this.pressBox,
                                    PageRows.this.pressX,
                                    PageRows.this.pressY));
                }
            }

            @Override
            public void keyTyped(MenuWindow menu, LostTalesKeyPress press) {}
        });
    }

    public void setRows(List<MenuWindow.Entry> rows) {
        this.menu.setRows(rows);
    }

    private static final int MAX_COLUMN_WIDTH = 320;

    public static LostTalesUiHitBox column(LostTalesUiHitBox box) {
        int boxWidth = (int)Math.floor(box.width);
        int width = Math.max(0, Math.min(boxWidth, MAX_COLUMN_WIDTH));
        return new LostTalesUiHitBox(Math.floor(box.left)
                + LostTalesUiInk.centredStart(boxWidth, width),
                Math.floor(box.top), width,
                Math.max(0.0D, Math.floor(box.height)));
    }

    public int naturalWidth() {
        return this.menu.naturalWidth();
    }

    public int naturalHeight(int width) {
        return this.menu.naturalHeight(width);
    }

    public void setVisibleRows(int rows) {
        this.menu.setVisibleRows(rows);
    }

    public MenuWindow.Entry rowAt(LostTalesUiHitBox box, double x, double y) {
        return this.menu.rowAt(box, x, y);
    }

    public void toTop() {
        this.menu.restart();
    }

    public void draw(Minecraft minecraft, LostTalesUiHitBox box,
                     double clipX, double clipY, double pointerX,
                     double pointerY, int alpha) {
        this.menu.draw(minecraft, box, clipX, clipY, pointerX, pointerY,
                alpha, WindowLists.pageSurfaceAlpha(minecraft, alpha));
    }

    public boolean acts(LostTalesUiHitBox box, double x, double y) {
        WindowHover hover = this.menu.hoverAt(box, x, y);
        return hover != null && hover.acts;
    }

    public String tipAt(LostTalesUiHitBox box, double x, double y) {
        WindowHover hover = this.menu.hoverAt(box, x, y);
        return hover == null || hover.tip == null ? "" : hover.tip;
    }

    public boolean press(LostTalesUiHitBox box, double x, double y,
                         int button) {
        WindowHover hover = this.menu.hoverAt(box, x, y);
        if (hover != null && button == 0 && hover.greyedWhy.length() > 0) {
            WindowScreen screen = WindowScreen.current();
            if (screen != null) {
                screen.sayWhyGreyedHere(hover.greyedWhy);
            }
            return true;
        }
        if (hover == null || hover.menuEntry == null
                || (button != 0 && button != 1)) {
            return false;
        }
        this.pressBox = box;
        this.pressX = x;
        this.pressY = y;
        try {
            this.menu.pressed(hover, x, y, button);
        } finally {
            this.pressBox = null;
        }
        return true;
    }

    public void revealChosen() {
        this.menu.revealChosen();
    }

    public void scroll(int lines) {
        this.menu.scrollBy(lines);
    }

    public static void addSection(List<MenuWindow.Entry> rows, String title,
                                  List<MenuWindow.Entry> members,
                                  String words) {
        Settings.section(rows, title, members, words == null ? ""
                : words.trim().toLowerCase(Locale.ROOT));
    }

    public static int found(List<MenuWindow.Entry> rows) {
        int found = 0;
        for (MenuWindow.Entry row : rows) {
            if (!row.header && !row.group) {
                found++;
            }
        }
        return found;
    }
}
