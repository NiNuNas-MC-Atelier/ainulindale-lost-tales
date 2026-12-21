package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatMessageIds;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.IChatComponent;

// A reveal is stored by message and spoiler number, so revealing it in one copy reveals it
// everywhere.
final class ChatSpoilerMarker {
    private static final String PREFIX = "losttales-chat-spoiler:";
    private static final Set<String> REVEALED = new HashSet<String>();

    private ChatSpoilerMarker() {}

    static void mark(List<?> siblings, int from, long messageId) {
        if (!ChatMessageIds.isServerId(messageId) || siblings == null) {
            return;
        }
        int index = -1;
        boolean inSpoiler = false;
        for (int at = Math.max(0, from); at < siblings.size(); at++) {
            Object value = siblings.get(at);
            IChatComponent part = value instanceof IChatComponent
                    ? (IChatComponent)value : null;
            if (part == null || part.getChatStyle() == null
                    || !part.getChatStyle().getObfuscated()) {
                inSpoiler = false;
                continue;
            }
            if (!inSpoiler) {
                inSpoiler = true;
                index++;
            }
            if (part.getChatStyle().getChatClickEvent() != null) {
                continue;
            }
            part.getChatStyle().setChatClickEvent(new ClickEvent(
                    ClickEvent.Action.SUGGEST_COMMAND,
                    PREFIX + messageId + ":" + index));
        }
    }

    static boolean isMarker(IChatComponent component) {
        return keyOf(component) != null;
    }

    static boolean sameSpoiler(IChatComponent one, IChatComponent other) {
        String key = keyOf(one);
        return key != null && key.equals(keyOf(other));
    }

    static boolean isRevealed(IChatComponent component) {
        String key = keyOf(component);
        return key != null && REVEALED.contains(key);
    }

    static void reveal(IChatComponent component) {
        String key = keyOf(component);
        if (key != null) {
            REVEALED.add(key);
        }
    }

    static void clear() {
        REVEALED.clear();
    }

    private static String keyOf(IChatComponent component) {
        if (component == null || component.getChatStyle() == null) {
            return null;
        }
        ClickEvent event = component.getChatStyle().getChatClickEvent();
        return event != null
                && event.getAction() == ClickEvent.Action.SUGGEST_COMMAND
                && event.getValue() != null
                && event.getValue().startsWith(PREFIX)
                ? event.getValue().substring(PREFIX.length()) : null;
    }
}
