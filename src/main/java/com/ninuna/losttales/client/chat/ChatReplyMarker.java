package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatColorMarkers;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import java.nio.charset.Charset;
import java.util.Base64;
import java.util.UUID;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;

// Colour and message id ride one marker, because a component only carries one click event.
final class ChatReplyMarker {
    private static final String PREFIX = "losttales-chat-reply:";
    private static final String CUT_PREFIX = "losttales-chat-quote-cut:";
    private static final Charset UTF_8 = Charset.forName("UTF-8");
    private static final String BUBBLE = "bubble";
    private static final String FORWARD = "forward";
    static final int ICON_SLOT_WIDTH =
            LostTalesUiSheet.SPEECH_BUBBLE.getWidth() + 3;
    static final int OPEN_INDENT = 10;

    private ChatReplyMarker() {}

    static ChatComponentText cutAt(int roomRight, int wordsRight) {
        ChatComponentText marker = new ChatComponentText("");
        marker.setChatStyle(marker.getChatStyle().setChatClickEvent(
                new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, CUT_PREFIX
                        + Math.max(0, roomRight) + ':'
                        + Math.max(0, wordsRight))));
        return marker;
    }

    static int[] cutOf(IChatComponent row) {
        if (row == null) {
            return null;
        }
        for (Object value : row) {
            if (!(value instanceof IChatComponent)) {
                continue;
            }
            IChatComponent part = (IChatComponent)value;
            ClickEvent event = part.getChatStyle() == null ? null
                    : part.getChatStyle().getChatClickEvent();
            String payload = event == null
                    || event.getAction() != ClickEvent.Action.SUGGEST_COMMAND
                    ? null : event.getValue();
            if (payload == null || !payload.startsWith(CUT_PREFIX)) {
                continue;
            }
            String[] edges = payload.substring(CUT_PREFIX.length()).split(":");
            try {
                int room = Integer.parseInt(edges[0]);
                int words = Integer.parseInt(edges[1]);
                return words > room ? new int[] {room, words} : null;
            } catch (RuntimeException unreadable) {
                return null;
            }
        }
        return null;
    }

    static ChatComponentText apply(ChatComponentText component, int color,
                                   long messageId) {
        if (component != null) {
            component.setChatStyle(component.getChatStyle()
                    .setChatClickEvent(new ClickEvent(
                            ClickEvent.Action.SUGGEST_COMMAND,
                            PREFIX + ChatColorMarkers.hex(color) + ':' + messageId)));
        }
        return component;
    }

    static ChatComponentText applyHead(ChatComponentText component,
                                       int color, long messageId,
                                       UUID senderId, boolean accountLine,
                                       boolean npc, String skinId) {
        if (component != null && senderId != null) {
            component.setChatStyle(component.getChatStyle()
                    .setChatClickEvent(new ClickEvent(
                            ClickEvent.Action.SUGGEST_COMMAND,
                            PREFIX + ChatColorMarkers.hex(color) + ':' + messageId
                                    + ':' + senderId + ':'
                                    + (npc ? 'N' : accountLine ? 'A' : 'C')
                                    + ':' + Base64.getUrlEncoder()
                                            .withoutPadding().encodeToString(
                                                    (skinId == null ? ""
                                                            : skinId)
                                                            .getBytes(UTF_8)))));
        }
        return component;
    }

    static ChatComponentText applyIcon(ChatComponentText component,
                                       int color, long messageId) {
        return applyIcon(component, color, messageId, false);
    }

    static ChatComponentText applyIcon(ChatComponentText component,
                                       int color, long messageId,
                                       boolean forward) {
        if (component != null) {
            component.setChatStyle(component.getChatStyle()
                    .setChatClickEvent(new ClickEvent(
                            ClickEvent.Action.SUGGEST_COMMAND,
                            PREFIX + ChatColorMarkers.hex(color) + ':' + messageId
                                    + ':' + (forward ? FORWARD : BUBBLE))));
        }
        return component;
    }

    static boolean isIconSlot(IChatComponent component) {
        String icon = iconOf(component);
        return BUBBLE.equals(icon) || FORWARD.equals(icon);
    }

    static boolean isForwardIcon(IChatComponent component) {
        return FORWARD.equals(iconOf(component));
    }

    private static String iconOf(IChatComponent component) {
        String payload = payload(component);
        if (payload == null) {
            return null;
        }
        String[] fields = payload.split(":", -1);
        return fields.length == 3 ? fields[2] : null;
    }

    static ChatHeadMarker.Data headOf(IChatComponent component) {
        String payload = payload(component);
        if (payload == null) {
            return null;
        }
        String[] fields = payload.split(":", -1);
        if (fields.length != 5) {
            return null;
        }
        try {
            UUID senderId = UUID.fromString(fields[2]);
            char identity = fields[3].length() == 1 ? fields[3].charAt(0) : '?';
            if (identity != 'A' && identity != 'C' && identity != 'N') {
                return null;
            }
            String skinId = new String(
                    Base64.getUrlDecoder().decode(fields[4]), UTF_8);
            return ChatHeadMarker.Data.head(senderId, identity == 'A',
                    identity == 'N', skinId);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    static long messageIdOf(IChatComponent component) {
        String payload = payload(component);
        if (payload == null) {
            return 0L;
        }
        int separator = payload.indexOf(':');
        if (separator < 0) {
            return 0L;
        }
        int end = payload.indexOf(':', separator + 1);
        try {
            return Long.parseLong(payload.substring(separator + 1,
                    end < 0 ? payload.length() : end));
        } catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    static Integer colorOf(IChatComponent component) {
        String payload = payload(component);
        if (payload == null) {
            return null;
        }
        int separator = payload.indexOf(':');
        if (separator < 0) {
            return null;
        }
        try {
            return Integer.valueOf(Integer.parseInt(
                    payload.substring(0, separator), 16) & 0xFFFFFF);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    static boolean isMarker(IChatComponent component) {
        return payload(component) != null;
    }

    static boolean isQuoteRow(IChatComponent row) {
        if (row == null) {
            return false;
        }
        for (Object value : row) {
            if (!(value instanceof IChatComponent)) {
                continue;
            }
            IChatComponent part = (IChatComponent)value;
            if (isMarker(part)) {
                return true;
            }
            if (ChatLayoutMarker.isMarker(part)
                    || ChatSpacerMarker.isMarker(part)
                    || part.getUnformattedTextForChat().length() == 0) {
                continue;
            }
            return false;
        }
        return false;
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
