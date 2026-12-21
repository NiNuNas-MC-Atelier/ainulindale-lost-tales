package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.gui.style.FoldRule;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.StatCollector;

final class ChatFoldMarker {
    private static final String PREFIX = "losttales-chat-fold:";
    private static final Set<Integer> OPEN = new HashSet<Integer>();

    private ChatFoldMarker() {}

    static boolean isOpen(int chatLineId) {
        return OPEN.contains(Integer.valueOf(chatLineId));
    }

    // Null for vanilla lines, since they all share id 0.
    static ChatLineWrapper.Fold foldFor(int chatLineId) {
        if (chatLineId == 0) {
            return null;
        }
        boolean open = isOpen(chatLineId);
        return new ChatLineWrapper.Fold(open, toggle(chatLineId, open));
    }

    static IChatComponent toggle(int chatLineId, boolean open) {
        ChatComponentText run = new ChatComponentText(
                StatCollector.translateToLocal(FoldRule.toggleKey(open)));
        run.getChatStyle().setColor(LostTalesChatPresentation
                .nearestFormatting(LostTalesChatVisualStyle.asideRgb()));
        run.getChatStyle().setChatClickEvent(new ClickEvent(
                ClickEvent.Action.SUGGEST_COMMAND, PREFIX + chatLineId));
        return run;
    }

    static boolean isMarker(IChatComponent part) {
        return lineIdOf(part) != null;
    }

    static Integer lineIdOf(IChatComponent part) {
        ClickEvent event = part == null || part.getChatStyle() == null
                ? null : part.getChatStyle().getChatClickEvent();
        String value = event == null ? null : event.getValue();
        if (event == null || event.getAction() != ClickEvent.Action.SUGGEST_COMMAND
                || value == null || !value.startsWith(PREFIX)) {
            return null;
        }
        try {
            return Integer.valueOf(value.substring(PREFIX.length()));
        } catch (NumberFormatException notOurs) {
            return null;
        }
    }

    static boolean flip(int chatLineId) {
        Integer key = Integer.valueOf(chatLineId);
        boolean open = !OPEN.remove(key);
        if (open) {
            OPEN.add(key);
        }
        ChatWindowLines.noteMutated();
        return open;
    }

    static void clear() {
        OPEN.clear();
    }
}
