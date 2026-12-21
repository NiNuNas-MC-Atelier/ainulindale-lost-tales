package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatColorMarkers;
import com.ninuna.losttales.chat.ChatMessageIds;
import java.nio.charset.Charset;
import java.util.Base64;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;

// Rides on a click event, since that survives vanilla's chat component copies.
final class ChatChannelLinkMarker {
    private static final String PREFIX = "losttales-chat-link:";
    private static final Charset UTF_8 = Charset.forName("UTF-8");
    static final String ICON_SLOT = "  ";
    static final String MESSAGE_SEPARATOR = " > ";

    private ChatChannelLinkMarker() {}

    static ChatComponentText apply(ChatComponentText component, int color,
                                   String pageId, int chatLineId) {
        return apply(component, color, pageId, chatLineId,
                ChatMessageIds.NONE);
    }

    static ChatComponentText applyMessage(ChatComponentText component,
                                          int color, String pageId,
                                          long messageId) {
        return apply(component, color, pageId, 0, messageId);
    }

    private static ChatComponentText apply(ChatComponentText component,
                                           int color, String pageId,
                                           int chatLineId, long messageId) {
        if (component != null && pageId != null && pageId.length() > 0) {
            String payload = PREFIX + ChatColorMarkers.hex(color) + ':' + chatLineId + ':'
                    + Base64.getUrlEncoder().withoutPadding()
                            .encodeToString(pageId.getBytes(UTF_8));
            if (ChatMessageIds.isServerId(messageId)) {
                payload += ":" + messageId;
            }
            component.setChatStyle(component.getChatStyle()
                    .setChatClickEvent(new ClickEvent(
                            ClickEvent.Action.SUGGEST_COMMAND, payload)));
        }
        return component;
    }

    static Data decode(IChatComponent component) {
        String payload = payload(component);
        if (payload == null) {
            return null;
        }
        String[] fields = payload.split(":", 4);
        if (fields.length != 3 && fields.length != 4) {
            return null;
        }
        try {
            int color = Integer.parseInt(fields[0], 16) & 0xFFFFFF;
            int chatLineId = Integer.parseInt(fields[1]);
            String pageId = new String(
                    Base64.getUrlDecoder().decode(fields[2]), UTF_8);
            long messageId = fields.length == 4
                    ? Long.parseLong(fields[3]) : ChatMessageIds.NONE;
            if (fields.length == 4 && !ChatMessageIds.isServerId(messageId)) {
                return null;
            }
            return pageId.length() == 0 ? null
                    : new Data(color, pageId, chatLineId, messageId);
        } catch (IllegalArgumentException malformed) {
            return null;
        }
    }

    static boolean isMarker(IChatComponent component) {
        return payload(component) != null;
    }

    static boolean linksMessage(IChatComponent component) {
        String payload = payload(component);
        if (payload == null) {
            return false;
        }
        String[] fields = payload.split(":", 4);
        return fields.length == 4
                || (fields.length == 3 && !"0".equals(fields[1]));
    }

    static boolean sameLink(IChatComponent one, IChatComponent other) {
        String left = payload(one);
        return left != null && left.equals(payload(other));
    }

    static boolean isIconSlot(IChatComponent component) {
        Data data = decode(component);
        if (data == null || !data.linksMessage()) {
            return false;
        }
        String text = LostTalesChatVisualStyle.removeColorCodes(
                component.getUnformattedTextForChat());
        return ICON_SLOT.equals(text);
    }

    static Integer colorOf(IChatComponent component) {
        Data data = decode(component);
        return data == null ? null : Integer.valueOf(data.color);
    }

    private static String payload(IChatComponent component) {
        if (component == null || component.getChatStyle() == null) {
            return null;
        }
        ClickEvent event = component.getChatStyle().getChatClickEvent();
        String value = event == null ? null : event.getValue();
        if (event == null
                || event.getAction() != ClickEvent.Action.SUGGEST_COMMAND
                || value == null || !value.startsWith(PREFIX)) {
            return null;
        }
        return value.substring(PREFIX.length());
    }

    static final class Data {
        final int color;
        final String pageId;
        final int chatLineId;
        final long messageId;

        private Data(int color, String pageId, int chatLineId,
                     long messageId) {
            this.color = color;
            this.pageId = pageId;
            this.chatLineId = chatLineId;
            this.messageId = messageId;
        }

        boolean linksMessage() {
            return this.chatLineId != 0 || this.messageId != ChatMessageIds.NONE;
        }
    }
}
