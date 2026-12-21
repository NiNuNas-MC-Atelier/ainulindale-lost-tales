package com.ninuna.losttales.client.gui;

import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import java.util.regex.Pattern;

public final class LostTalesMainMenuTextStyle {
    private static final Pattern COLOR_CODES = Pattern.compile("(?i)\u00a7[0-9a-fr]");
    private static final int VANILLA_SPLASH_YELLOW = 0xFFFF00;

    private LostTalesMainMenuTextStyle() {}

    public static void drawString(Gui gui, FontRenderer font, String text,
                                  int x, int y, int color) {
        if (font == null || text == null) {
            return;
        }
        drawPlain(font, COLOR_CODES.matcher(text).replaceAll(""), x, y, color);
    }

    public static void drawCenteredString(Gui gui, FontRenderer font, String text,
                                          int x, int y, int color) {
        if (font == null || text == null) {
            return;
        }
        String label = COLOR_CODES.matcher(text).replaceAll("");
        drawPlain(font, label, x - font.getStringWidth(label) / 2, y, color);
    }

    private static void drawPlain(FontRenderer font, String label,
                                  int x, int y, int color) {
        int alpha = (color & 0xFC000000) == 0 ? 255 : color >>> 24;
        int shadowAlpha = Math.round(alpha * LostTalesColors.SHADOW_OPACITY);
        if (shadowAlpha >= 4) {
            LostTalesUiInk.beginContent();
            font.drawString(label, x + 1, y + 1,
                    LostTalesColors.withAlpha(LostTalesColors.HUD_SHADOW, shadowAlpha));
        }
        LostTalesUiInk.beginContent();
        font.drawString(label, x, y,
                LostTalesColors.withAlpha(textColor(color), alpha));
    }

    private static int textColor(int color) {
        return (color & 0xFFFFFF) == VANILLA_SPLASH_YELLOW
                ? LostTalesColors.HONEY : LostTalesColors.IVORY;
    }
}
