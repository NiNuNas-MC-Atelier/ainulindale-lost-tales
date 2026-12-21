package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.PointerRegions;
import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.FontRenderer;

final class ChatCommandSuggestionBox extends ChatSuggestionBox {

    private List<String> candidates = Collections.emptyList();
    private int selectedIndex = -1;
    private String hinted = "";
    private String hint = "";
    private static final int HINT_GAP = 6;

    void setHint(String candidate, String hint) {
        this.hinted = candidate == null ? "" : candidate;
        this.hint = hint == null ? "" : hint;
    }

    void show(List<String> shown) {
        this.candidates = shown == null || shown.isEmpty()
                ? Collections.<String>emptyList()
                : Collections.unmodifiableList(new ArrayList<String>(shown));
        this.selectedIndex = -1;
    }

    void setSelected(int index) {
        this.selectedIndex = index;
    }

    void clear() {
        this.candidates = Collections.emptyList();
        this.selectedIndex = -1;
        this.hinted = "";
        this.hint = "";
    }

    private String hintOf(String candidate) {
        return this.hint.length() > 0 && this.hinted.equals(candidate)
                ? this.hint : "";
    }

    @Override
    boolean isActive() {
        return !this.candidates.isEmpty();
    }

    @Override
    int shownRows() {
        int shown = Math.min(this.candidates.size(), MAX_ROWS);
        return shown + (this.candidates.size() > MAX_ROWS ? 1 : 0);
    }

    @Override
    int pickableRows() {
        return Math.min(this.candidates.size(), MAX_ROWS);
    }

    void draw(FontRenderer font, PointerRegions regions,
              int screenHeight, int inputX, double mouseX, double mouseY) {
        if (!isActive()) {
            return;
        }
        int hoveredRow = rowAt(font, mouseX, mouseY, screenHeight, inputX);
        int shown = Math.min(this.candidates.size(), MAX_ROWS);
        int top = drawFrame(font, regions, screenHeight, inputX,
                litRow(hoveredRow, shown));
        for (int row = 0; row < shown; row++) {
            int rowTop = top + PADDING + row * ROW_HEIGHT;
            String candidate = this.candidates.get(row);
            LostTalesUiInk.drawText(font,
                    candidate, inputX + PADDING, rowTop + 2,
                    LostTalesUiInk.IVORY, 255);
            String note = hintOf(candidate);
            if (note.length() > 0) {
                LostTalesUiInk.drawText(font, "§o" + note,
                        inputX + PADDING + font.getStringWidth(candidate)
                                + HINT_GAP, rowTop + 2,
                        WindowStyle.asideRgb(), 255);
            }
        }
        if (this.candidates.size() > MAX_ROWS) {
            LostTalesUiInk.drawText(font,
                    "+" + (this.candidates.size() - MAX_ROWS),
                    inputX + PADDING, top + PADDING + shown * ROW_HEIGHT + 2,
                    LostTalesUiInk.IVORY, 160);
        }
    }

    private int litRow(int hoveredRow, int shown) {
        if (hoveredRow >= 0) {
            return hoveredRow;
        }
        return this.selectedIndex >= MAX_ROWS ? shown : this.selectedIndex;
    }

    @Override
    int boxWidth(FontRenderer font) {
        int width = 0;
        int shown = Math.min(this.candidates.size(), MAX_ROWS);
        for (int index = 0; index < shown; index++) {
            String candidate = this.candidates.get(index);
            String note = hintOf(candidate);
            width = Math.max(width, font.getStringWidth(candidate)
                    + (note.length() == 0 ? 0
                            : HINT_GAP + font.getStringWidth("§o" + note)));
        }
        if (this.candidates.size() > MAX_ROWS) {
            width = Math.max(width, font.getStringWidth(
                    "+" + (this.candidates.size() - MAX_ROWS)));
        }
        return width + PADDING * 2;
    }
}
