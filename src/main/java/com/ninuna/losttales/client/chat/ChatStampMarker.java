package com.ninuna.losttales.client.chat;

import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.IChatComponent;

final class ChatStampMarker {
    private static final String PREFIX = "losttales-chat-stamp:";
    private static final int MAX_WIDTH = 1024;

    private ChatStampMarker() {}

    static ChatComponentText of(String text, int width) {
        ChatComponentText marker = new ChatComponentText("");
        ChatStyle style = marker.getChatStyle().setChatClickEvent(
                new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
                        PREFIX + Math.max(0, Math.min(MAX_WIDTH, width))
                                + ":" + (text == null ? "" : text)));
        marker.setChatStyle(style);
        return marker;
    }

    static boolean isMarker(IChatComponent component) {
        return payload(component) != null;
    }

    static int widthOf(IChatComponent component) {
        String value = payload(component);
        int colon = value == null ? -1 : value.indexOf(':');
        if (colon < 0) {
            return -1;
        }
        try {
            int width = Integer.parseInt(value.substring(0, colon));
            return Math.max(0, Math.min(MAX_WIDTH, width));
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    static String textOf(IChatComponent component) {
        String value = payload(component);
        int colon = value == null ? -1 : value.indexOf(':');
        return colon < 0 ? null : value.substring(colon + 1);
    }

    private static String payload(IChatComponent component) {
        if (component == null || component.getChatStyle() == null) {
            return null;
        }
        ClickEvent event = component.getChatStyle().getChatClickEvent();
        String value = event == null ? null : event.getValue();
        if (event == null || event.getAction()
                != ClickEvent.Action.SUGGEST_COMMAND
                || value == null || !value.startsWith(PREFIX)) {
            return null;
        }
        return value.substring(PREFIX.length());
    }
}
