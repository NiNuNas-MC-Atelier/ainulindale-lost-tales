package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.gui.tooltip.LostTalesTooltipSmoothing;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiTheme;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.FontRenderer;

public final class PointerTip {
    static final int BESIDE = 8;
    static final int ABOVE = 4;
    static final int BELOW = 12;
    static final int EDGE = 2;

    private final List<String> lines;
    private final boolean titled;
    private final String key;

    private PointerTip(List<String> lines, boolean titled, String key) {
        this.lines = lines;
        this.titled = titled;
        this.key = key;
    }

    public static PointerTip of(FontRenderer font, String text) {
        if (text == null || text.length() == 0) {
            return null;
        }
        return new PointerTip(WindowStyle.tipLines(font, text), false, text);
    }

    public static PointerTip titled(FontRenderer font, String title,
                                    String text) {
        if (title == null || title.length() == 0) {
            return null;
        }
        List<String> lines = new ArrayList<String>();
        lines.add(title);
        if (text != null && text.length() > 0) {
            lines.addAll(WindowStyle.tipLines(font, text));
        }
        return new PointerTip(Collections.unmodifiableList(lines), true,
                title + "|" + (text == null ? "" : text));
    }

    public String key() {
        return this.key;
    }

    List<String> lines() {
        return this.lines;
    }

    static int left(int width, int pointerX, int screenWidth) {
        return Math.max(EDGE, Math.min(screenWidth - width - EDGE,
                pointerX + BESIDE));
    }

    static int top(int height, int pointerY) {
        int above = pointerY - ABOVE - height;
        return above < EDGE ? pointerY + BELOW : above;
    }

    public void draw(FontRenderer font, int pointerX, int pointerY,
                     int screenWidth, float share) {
        if (font == null || share <= 0.0F) {
            return;
        }
        int width = 0;
        for (String line : this.lines) {
            width = Math.max(width, WindowStyle.popupLineWidth(font, line));
        }
        int height = WindowStyle.popupLinesHeight(this.lines.size());
        int x = left(width, pointerX, screenWidth);
        int y = top(height, pointerY);
        LostTalesTooltipSmoothing.begin(pointerX, pointerY,
                x == pointerX + BESIDE, true);
        try {
            WindowStyle.drawPopup(x, y, x + width, y + height, share);
            LostTalesUiInk.beginContent();
            int alpha = Math.round(255.0F * Math.max(0.0F,
                    Math.min(1.0F, share)));
            for (int index = 0; index < this.lines.size(); index++) {
                LostTalesUiInk.drawText(font, this.lines.get(index),
                        x + WindowStyle.POPUP_INSET,
                        y + WindowStyle.POPUP_INSET
                                + index * WindowStyle.LINE_HEIGHT,
                        this.titled && index == 0
                                ? LostTalesUiTheme.accentRgb()
                                : LostTalesUiInk.IVORY,
                        alpha);
            }
        } finally {
            LostTalesTooltipSmoothing.end();
        }
    }
}
