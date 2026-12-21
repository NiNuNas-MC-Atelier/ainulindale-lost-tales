package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.config.LostTalesConfig;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;

final class ChatAccountMarker {
    private static final String PREFIX = "losttales-chat-account:";

    private ChatAccountMarker() {}

    static ChatComponentText apply(ChatComponentText component) {
        if (component != null) {
            component.setChatStyle(component.getChatStyle()
                    .setChatClickEvent(new ClickEvent(
                            ClickEvent.Action.SUGGEST_COMMAND, PREFIX)));
        }
        return component;
    }

    static boolean isMarker(IChatComponent component) {
        if (component == null || component.getChatStyle() == null) {
            return false;
        }
        ClickEvent event = component.getChatStyle().getChatClickEvent();
        return event != null && event.getAction()
                == ClickEvent.Action.SUGGEST_COMMAND
                && PREFIX.equals(event.getValue());
    }

    static boolean isHidden(IChatComponent component) {
        return !LostTalesConfig.chatShowAccounts && isMarker(component);
    }

    static Integer colorOf(IChatComponent component) {
        return isMarker(component)
                ? Integer.valueOf(LostTalesChatVisualStyle.asideRgb()) : null;
    }
}
