package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import java.util.List;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.StatCollector;

// The dots only change brightness and never move, since slow movement on pixel art looks jumpy.
final class ChatTypingLine {
    private static final String DOT = ".";

    private ChatTypingLine() {}

    static String words(List<String> names) {
        if (names.size() == 1) {
            return StatCollector.translateToLocalFormatted(
                    "gui.losttales.chat.typing.one", names.get(0));
        }
        if (names.size() == 2) {
            return StatCollector.translateToLocalFormatted(
                    "gui.losttales.chat.typing.two", names.get(0),
                    names.get(1));
        }
        if (names.size() == 3) {
            return StatCollector.translateToLocalFormatted(
                    "gui.losttales.chat.typing.three", names.get(0),
                    names.get(1), names.get(2));
        }
        return StatCollector.translateToLocalFormatted(
                "gui.losttales.chat.typing.many",
                String.valueOf(names.size()));
    }

    static int width(FontRenderer font, String words) {
        return font.getStringWidth(words) + dotsWidth(font);
    }

    static int draw(FontRenderer font, String words, int x, int y, int room,
                    int alpha, long nowNanos) {
        int rgb = LostTalesChatVisualStyle.asideRgb();
        String text = "§o" + words;
        int wordsRoom = Math.max(0, room - dotsWidth(font));
        LostTalesUiCutName.drawText(font, text, x, y, wordsRoom, rgb, alpha);
        int dotX = x + (int)LostTalesUiCutName.shownWidth(
                font.getStringWidth(text), wordsRoom);
        for (int index = 0; index < ChatTypingDots.COUNT; index++) {
            LostTalesUiInk.drawText(font, "§o" + DOT, dotX, y,
                    rgb, Math.round(alpha
                            * ChatTypingDots.opacity(index, nowNanos)));
            dotX += font.getStringWidth(DOT);
        }
        return dotX - x;
    }

    private static int dotsWidth(FontRenderer font) {
        return ChatTypingDots.COUNT * font.getStringWidth(DOT);
    }
}
