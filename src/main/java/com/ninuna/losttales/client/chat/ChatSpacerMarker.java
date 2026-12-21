package com.ninuna.losttales.client.chat;

import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.IChatComponent;

final class ChatSpacerMarker {
    private static final String PREFIX = "losttales-chat-space:";
    private static final int MAX_WIDTH = 64;

    private ChatSpacerMarker() {}

    static ChatComponentText of(int width) {
        ChatComponentText marker = new ChatComponentText("");
        ChatStyle style = marker.getChatStyle().setChatClickEvent(
                new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
                        PREFIX + Math.max(0, Math.min(MAX_WIDTH, width))));
        marker.setChatStyle(style);
        return marker;
    }

    static int decode(IChatComponent component) {
        if (component == null || component.getChatStyle() == null) {
            return -1;
        }
        ClickEvent event = component.getChatStyle().getChatClickEvent();
        String value = event == null ? null : event.getValue();
        if (event == null || event.getAction()
                != ClickEvent.Action.SUGGEST_COMMAND
                || value == null || !value.startsWith(PREFIX)) {
            return -1;
        }
        try {
            int width = Integer.parseInt(value.substring(PREFIX.length()));
            return Math.max(0, Math.min(MAX_WIDTH, width));
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    static boolean isMarker(IChatComponent component) {
        return decode(component) >= 0;
    }
}
