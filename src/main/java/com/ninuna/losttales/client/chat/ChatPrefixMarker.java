package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatColorMarkers;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.IChatComponent;

// Every walk over a line asks #isHidden, so drawing, wrapping and hit tests never disagree.
final class ChatPrefixMarker {
    private static final String CHANNEL = "losttales-chat-channel:";

    private ChatPrefixMarker() {}

    static ChatComponentText channel(ChatComponentText component, int color) {
        if (component != null) {
            ChatStyle style = component.getChatStyle().setChatClickEvent(
                    new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
                            CHANNEL + ChatColorMarkers.hex(color)));
            component.setChatStyle(style);
        }
        return component;
    }

    static Integer decode(IChatComponent component) {
        String value = payload(component);
        if (value == null) {
            return null;
        }
        try {
            return Integer.valueOf(Integer.parseInt(
                    value.substring(CHANNEL.length()), 16) & 0xFFFFFF);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    static boolean isMarker(IChatComponent component) {
        return payload(component) != null;
    }

    static boolean isHidden(IChatComponent component, boolean chatOpen) {
        return (chatOpen && isMarker(component))
                || ChatAccountMarker.isHidden(component);
    }

    private static String payload(IChatComponent component) {
        if (component == null || component.getChatStyle() == null) {
            return null;
        }
        ClickEvent event = component.getChatStyle().getChatClickEvent();
        String value = event == null ? null : event.getValue();
        if (event == null || event.getAction()
                != ClickEvent.Action.SUGGEST_COMMAND || value == null
                || !value.startsWith(CHANNEL)) {
            return null;
        }
        return value;
    }
}
