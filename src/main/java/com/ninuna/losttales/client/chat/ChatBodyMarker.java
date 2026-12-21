package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatColorMarkers;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.IChatComponent;

// The chevron isn't part of the message, so copying a line skips it. It carries its own colour
// since a sender's colour is exact RGB.
final class ChatBodyMarker {
    private static final String PREFIX = "losttales-chat-body:";
    private static final String NO_COLOR = "none";

    private ChatBodyMarker() {}

    static ChatComponentText separator(String text, int color) {
        ChatComponentText component = new ChatComponentText(text);
        ChatStyle style = component.getChatStyle().setChatClickEvent(
                new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
                        PREFIX + (color < 0 ? NO_COLOR : ChatColorMarkers.hex(color))));
        component.setChatStyle(style);
        return component;
    }

    static Integer decode(IChatComponent component) {
        String payload = payload(component);
        if (payload == null || NO_COLOR.equals(payload)) {
            return null;
        }
        try {
            return Integer.valueOf(
                    Integer.parseInt(payload, 16) & 0xFFFFFF);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    static boolean isMarker(IChatComponent component) {
        return payload(component) != null;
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
