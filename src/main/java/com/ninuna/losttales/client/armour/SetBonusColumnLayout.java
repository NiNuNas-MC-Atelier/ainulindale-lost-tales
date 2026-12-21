package com.ninuna.losttales.client.armour;

import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SetBonusColumnLayout {
    // Vanilla's potion box layout.
    static final int POTION_OFFSET = 124;
    static final int POTION_WIDTH = 120;
    static final int POTION_HEIGHT = 32;
    static final int POTION_STEP = 33;
    static final int POTIONS_UNSQUEEZED = 5;
    static final int POTION_ROOM = 132;
    static final int GAP = POTION_OFFSET - POTION_WIDTH;
    public static final int WIDTH = POTION_WIDTH;
    public static final int ICON = 16;
    public static final int SPACING = WindowStyle.BUTTON_GAP;
    static final int MIN_WORDS = 20;
    static final int MIN_WIDTH = WindowStyle.POPUP_INSET * 2 + ICON + SPACING + MIN_WORDS;

    private SetBonusColumnLayout() {}

    public static final class Box {
        public final int left;
        public final int top;
        public final int width;
        public final int height;
        public final int effectLines;

        Box(int left, int top, int width, int height, int effectLines) {
            this.left = left;
            this.top = top;
            this.width = width;
            this.height = height;
            this.effectLines = effectLines;
        }

        public int right() {
            return this.left + this.width;
        }

        public int bottom() {
            return this.top + this.height;
        }

        public int iconLeft() {
            return this.left + WindowStyle.POPUP_INSET;
        }

        public int iconTop() {
            return this.top + WindowStyle.POPUP_INSET + LostTalesUiInk.centredStart(content(), ICON);
        }

        public int textLeft() {
            return iconLeft() + ICON + SPACING;
        }

        public int textRoom() {
            return right() - WindowStyle.POPUP_INSET - textLeft();
        }

        public int textTop() {
            int ink = this.effectLines * WindowStyle.LINE_HEIGHT + LostTalesUiInk.CAP_HEIGHT;
            return this.top + WindowStyle.POPUP_INSET + LostTalesUiInk.centredStart(content(), ink);
        }

        private int content() {
            return this.height - WindowStyle.POPUP_INSET * 2;
        }
    }

    public static List<Box> place(int guiLeft, int guiTop, int screenHeight, int potionsShown,
                                  int[] effectLines) {
        if (effectLines == null || effectLines.length == 0) {
            return Collections.<Box>emptyList();
        }
        int right = guiLeft - GAP;
        int width = Math.min(WIDTH, right - GAP);
        if (width < MIN_WIDTH) {
            return Collections.<Box>emptyList();
        }
        int top = firstTop(guiTop, potionsShown);
        int foot = screenHeight - GAP;
        boolean folded = stackHeight(effectLines) > foot - top;
        List<Box> boxes = new ArrayList<Box>();
        int y = top;
        for (int lines : effectLines) {
            int shown = folded ? 0 : Math.max(0, lines);
            int height = height(shown);
            if (y + height > foot) {
                break;
            }
            boxes.add(new Box(right - width, y, width, height, shown));
            y += height + SPACING;
        }
        return boxes;
    }

    static int firstTop(int guiTop, int potionsShown) {
        if (potionsShown <= 0) {
            return guiTop;
        }
        int step = potionsShown > POTIONS_UNSQUEEZED
                ? POTION_ROOM / (potionsShown - 1) : POTION_STEP;
        return guiTop + (potionsShown - 1) * step + POTION_HEIGHT + SPACING;
    }

    static int height(int effectLines) {
        return Math.max(WindowStyle.POPUP_INSET * 2 + ICON,
                WindowStyle.POPUP_LINE_HEIGHT + Math.max(0, effectLines) * WindowStyle.LINE_HEIGHT);
    }

    private static int stackHeight(int[] effectLines) {
        int total = 0;
        for (int index = 0; index < effectLines.length; index++) {
            total += height(effectLines[index]) + (index > 0 ? SPACING : 0);
        }
        return total;
    }
}
