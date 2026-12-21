package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.gui.style.LostTalesUiInk;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;

final class ChatWorldMark {
    static final int SIZE = 5;
    static final int GAP = 3;
    static final int RUN_WIDTH = GAP + SIZE;
    private static final String PAYLOAD = "losttales-chat-world";

    private static final String[] SQUARE = {
            "#####",
            "#...#",
            "#...#",
            "#...#",
            "#####"};

    private ChatWorldMark() {}

    static ChatComponentText run() {
        ChatComponentText marker = new ChatComponentText("");
        marker.setChatStyle(marker.getChatStyle().setChatClickEvent(
                new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, PAYLOAD)));
        return marker;
    }

    static boolean isMarker(IChatComponent component) {
        if (component == null || component.getChatStyle() == null) {
            return false;
        }
        ClickEvent event = component.getChatStyle().getChatClickEvent();
        return event != null && event.getAction()
                == ClickEvent.Action.SUGGEST_COMMAND
                && PAYLOAD.equals(event.getValue());
    }

    static void drawIn(FontRenderer font, IChatComponent row, boolean chatOpen,
                       int alpha) {
        if (font == null || row == null || alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        float x = 0.0F;
        for (Object value : row) {
            if (!(value instanceof IChatComponent)) {
                continue;
            }
            IChatComponent part = (IChatComponent)value;
            if (ChatPrefixMarker.isHidden(part, chatOpen)) {
                continue;
            }
            if (isMarker(part)) {
                draw(x + GAP, LostTalesUiInk.centredStart(
                        LostTalesUiInk.CAP_HEIGHT, SIZE), alpha);
                return;
            }
            x += LostTalesChatVisualStyle.partWidth(font, part, chatOpen);
        }
    }

    static void draw(float x, float y, int alpha) {
        if (alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        int shadow = LostTalesUiInk.shadowAlpha(alpha);
        if (shadow > 0) {
            drawPixels(x + LostTalesUiInk.SHADOW_OFFSET,
                    y + LostTalesUiInk.SHADOW_OFFSET,
                    LostTalesUiInk.argb(LostTalesUiInk.SHADOW, shadow));
        }
        drawPixels(x, y, LostTalesUiInk.argb(
                LostTalesChatVisualStyle.asideRgb(), alpha));
        LostTalesUiInk.beginContent();
    }

    private static void drawPixels(float x, float y, int argb) {
        for (int row = 0; row < SQUARE.length; row++) {
            String pixels = SQUARE[row];
            int column = 0;
            while (column < pixels.length()) {
                if (pixels.charAt(column) != '#') {
                    column++;
                    continue;
                }
                int start = column;
                while (column < pixels.length() && pixels.charAt(column) == '#') {
                    column++;
                }
                LostTalesUiInk.fillRect(x + start, y + row, x + column,
                        y + row + 1.0F, argb);
            }
        }
    }
}
