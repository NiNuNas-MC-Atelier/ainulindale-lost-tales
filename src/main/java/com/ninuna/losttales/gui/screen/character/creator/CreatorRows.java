package com.ninuna.losttales.gui.screen.character.creator;

import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.client.window.WindowLists;
import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.style.LostTalesUiCaret;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiTextField;
import net.minecraft.client.gui.FontRenderer;

import java.util.List;

public final class CreatorRows {

    static final int FIELD_LINE = 12;

    private CreatorRows() {}

    public static int height() {
        return MenuWindow.rowHeight();
    }

    public static int fieldHeight() {
        return WindowLists.fieldHeight();
    }

    public static int noteHeight(int lines) {
        return 2 * MenuWindow.NOTE_PADDING + lines * MenuWindow.NOTE_LINE;
    }

    public static int textTop(int rowY) {
        return rowY + LostTalesUiInk.centredStart(height(),
                LostTalesUiInk.CAP_HEIGHT);
    }

    public static void light(CreatorContext context, int top, int bottom) {
        light(context, context.rowLeft(), top, context.rowRight(), bottom);
    }

    public static void light(CreatorContext context, int left, int top,
                             int right, int bottom) {
        if (right > left && bottom > top) {
            WindowLists.drawLitRow(context.rowLeft(), context.rowRight(),
                    left, top, right, bottom, context.surfaceAlpha());
        }
    }

    static void drawLabel(CreatorContext context, String label, int x,
                          int rowY, int right) {
        drawLabel(context, label, x, rowY, right, null, null, false);
    }

    static void drawLabel(CreatorContext context, String label, int x,
                          int rowY, int right, Object owner, Object key,
                          boolean rested) {
        LostTalesUiCutName.drawText(context.getFont(),
                label == null ? "" : label, x, textTop(rowY), right - x,
                LostTalesUiInk.IVORY, context.alpha(), owner, key, rested);
    }

    static int drawValue(CreatorContext context, String value, int left,
                         int right, int rowY, boolean lit) {
        FontRenderer font = context.getFont();
        String text = value == null ? "" : value;
        int x = right - (int)LostTalesUiCutName.shownWidth(
                font.getStringWidth(text), right - left);
        LostTalesUiCutName.drawText(font, text, x, textTop(rowY), right - x,
                lit ? LostTalesUiInk.IVORY : WindowStyle.asideRgb(),
                context.alpha());
        return x;
    }

    static void drawHairline(CreatorContext context, int left, int right,
                             int y) {
        WindowLists.drawFieldRule(left, y, right, context.alpha());
    }

    static void placeField(LostTalesUiTextField field, FontRenderer font,
                           int left, int right, int rowY) {
        int room = Math.max(1, right - left);
        int wanted = font.getStringWidth(field.getText())
                + LostTalesUiCaret.WIDTH;
        field.width = Math.max(1, Math.min(room, wanted));
        field.xPosition = right - field.width;
        field.yPosition = textTop(rowY);
    }

    public static void drawNote(CreatorContext context, List<String> lines,
                                int x, int top, int rgb) {
        int lineTop = top + MenuWindow.NOTE_PADDING;
        for (String line : lines) {
            LostTalesUiInk.drawText(context.getFont(), line, x,
                    lineTop + LostTalesUiInk.centredStart(MenuWindow.NOTE_LINE,
                            LostTalesUiInk.CAP_HEIGHT), rgb, context.alpha());
            lineTop += MenuWindow.NOTE_LINE;
        }
    }

    public static void drawNoteLine(CreatorContext context, String text, int x,
                                    int top, int room, int rgb) {
        LostTalesUiCutName.drawText(context.getFont(),
                text == null ? "" : text, x, top + MenuWindow.NOTE_PADDING
                        + LostTalesUiInk.centredStart(MenuWindow.NOTE_LINE,
                                LostTalesUiInk.CAP_HEIGHT), room, rgb,
                context.alpha());
    }

    static void drawLine(CreatorContext context, String text, int x, int rowY,
                         int right, int rgb) {
        LostTalesUiCutName.drawText(context.getFont(),
                text == null ? "" : text, x, textTop(rowY), right - x, rgb,
                context.alpha());
    }
}
