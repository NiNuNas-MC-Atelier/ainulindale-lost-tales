package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.client.window.PointerRegions;
import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import net.minecraft.client.gui.FontRenderer;

abstract class ChatSuggestionBox {
    static final int MAX_ROWS = 8;
    static final int ROW_HEIGHT = MenuWindow.ROW_HEIGHT;
    static final int PADDING = WindowStyle.POPUP_INSET;
    static final int BOTTOM_MARGIN = 15;

    static int anchorEndingAt(int bottom) {
        return bottom + BOTTOM_MARGIN;
    }

    abstract boolean isActive();

    abstract int shownRows();

    int pickableRows() {
        return shownRows();
    }

    abstract int boxWidth(FontRenderer font);

    final int boxTop(int screenHeight) {
        return screenHeight - BOTTOM_MARGIN - shownRows() * ROW_HEIGHT
                - PADDING * 2;
    }

    final boolean contains(FontRenderer font, double mouseX, double mouseY,
                           int screenHeight, int inputX) {
        if (!isActive()) {
            return false;
        }
        int top = boxTop(screenHeight);
        return LostTalesUiHitBox.contains(mouseX, mouseY, inputX, top,
                boxWidth(font), screenHeight - BOTTOM_MARGIN - top);
    }

    final int rowAt(FontRenderer font, double mouseX, double mouseY,
                    int screenHeight, int inputX) {
        if (!contains(font, mouseX, mouseY, screenHeight, inputX)
                || mouseY < boxTop(screenHeight) + PADDING) {
            return -1;
        }
        int row = (int)Math.floor((mouseY - boxTop(screenHeight) - PADDING)
                / (double)ROW_HEIGHT);
        return row >= 0 && row < pickableRows() ? row : -1;
    }

    final int drawFrame(FontRenderer font, PointerRegions regions,
                        int screenHeight, int inputX, int litRow) {
        int width = boxWidth(font);
        int top = boxTop(screenHeight);
        int bottom = screenHeight - BOTTOM_MARGIN;
        regions.add(inputX, top, inputX + width, bottom);
        WindowStyle.drawPopupList(inputX, top, inputX + width,
                bottom, top + PADDING, ROW_HEIGHT, litRow);
        return top;
    }
}
