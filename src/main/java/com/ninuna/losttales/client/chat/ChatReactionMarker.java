package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.style.LostTalesUiFramedButton;
import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.chat.emoji.ChatEmoji;
import com.ninuna.losttales.chat.emoji.ChatForeignEmoji;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.IChatComponent;

// The emoji comes last in the marker, since a custom emoji's key holds a colon.
final class ChatReactionMarker {
    private static final String PREFIX = "losttales-chat-reaction:";
    private static final String ADD_PREFIX = "losttales-chat-reaction-add:";
    static final int PAD = LostTalesUiFramedButton.INSET;
    static final int ICON = (int)ChatInlineIcons.CONTENT_SIZE;
    static final int HEIGHT = LostTalesUiFramedButton.HEIGHT;
    static final int TEXT_DROP = PAD + 1;
    static final int GAP = 2;
    static final int TRAIL = PAD - 1;
    static final int BETWEEN = WindowStyle.BUTTON_GAP;
    static final int ADD_WIDTH = PAD + ICON + PAD;
    private static final int DIGIT_WIDTH = 6;

    private static final String MINE_SEPARATOR = ",";

    private static ConversationPage reader;

    private ChatReactionMarker() {}

    static void readAs(ConversationPage copy) {
        reader = copy;
    }

    static ConversationPage reader() {
        return reader;
    }

    static ChatComponentText create(String emoji, int count, List<UUID> mineAs,
                                    long messageId, int countWidth) {
        int width = PAD + ICON + GAP + Math.max(0, countWidth) + TRAIL;
        StringBuilder mine = new StringBuilder();
        if (mineAs != null) {
            for (UUID id : mineAs) {
                if (mine.length() > 0) {
                    mine.append(MINE_SEPARATOR);
                }
                mine.append(id);
            }
        }
        ChatComponentText marker = new ChatComponentText("");
        ChatStyle style = marker.getChatStyle().setChatClickEvent(
                new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
                        PREFIX + count + ':' + mine + ':'
                                + messageId + ':' + width + ':' + emoji));
        marker.setChatStyle(style);
        return marker;
    }

    static int countWidth(FontRenderer font, int count) {
        String text = Integer.toString(Math.max(0, count));
        return font == null ? text.length() * DIGIT_WIDTH
                : font.getStringWidth(text);
    }

    static Data decode(IChatComponent component) {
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
        String[] fields = value.substring(PREFIX.length()).split(":", 5);
        if (fields.length != 5 || !ChatForeignEmoji.isReactionKey(fields[4])) {
            return null;
        }
        try {
            int count = Integer.parseInt(fields[0]);
            long messageId = Long.parseLong(fields[2]);
            int width = Integer.parseInt(fields[3]);
            if (count < 1 || width < 0 || !ChatMessageIds.isServerId(messageId)) {
                return null;
            }
            List<UUID> mineAs = new ArrayList<UUID>();
            if (fields[1].length() > 0) {
                for (String id : fields[1].split(MINE_SEPARATOR)) {
                    mineAs.add(UUID.fromString(id));
                }
            }
            return new Data(fields[4], count, mineAs, messageId, width);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    static boolean isMarker(IChatComponent component) {
        return decode(component) != null;
    }

    static int widthOf(IChatComponent component) {
        if (isAddButton(component)) {
            return ADD_WIDTH;
        }
        Data data = decode(component);
        return data == null ? -1 : data.width;
    }

    static ChatComponentText addButton(long messageId) {
        ChatComponentText marker = new ChatComponentText("");
        ChatStyle style = marker.getChatStyle().setChatClickEvent(
                new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
                        ADD_PREFIX + messageId));
        marker.setChatStyle(style);
        return marker;
    }

    static boolean isAddButton(IChatComponent component) {
        return addButtonMessageId(component) != ChatMessageIds.NONE;
    }

    static long addButtonMessageId(IChatComponent component) {
        if (component == null || component.getChatStyle() == null) {
            return ChatMessageIds.NONE;
        }
        ClickEvent event = component.getChatStyle().getChatClickEvent();
        String value = event == null ? null : event.getValue();
        if (event == null || event.getAction()
                != ClickEvent.Action.SUGGEST_COMMAND
                || value == null || !value.startsWith(ADD_PREFIX)) {
            return ChatMessageIds.NONE;
        }
        try {
            long messageId = Long.parseLong(
                    value.substring(ADD_PREFIX.length()));
            return ChatMessageIds.isServerId(messageId) ? messageId
                    : ChatMessageIds.NONE;
        } catch (NumberFormatException ignored) {
            return ChatMessageIds.NONE;
        }
    }

    static boolean isReactionRow(IChatComponent row) {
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

    static final class Data {
        final String key;
        final ChatEmoji emoji;
        final int count;
        final List<UUID> mineAs;
        final long messageId;
        final int width;

        private Data(String key, int count, List<UUID> mineAs, long messageId,
                     int width) {
            this.key = key;
            this.emoji = ChatEmoji.fromName(key);
            this.count = count;
            this.mineAs = Collections.unmodifiableList(mineAs);
            this.messageId = messageId;
            this.width = width;
        }

        boolean mineFor(ConversationPage copy) {
            UUID id = ClientChatIdentities.reactorIdOf(copy);
            return id != null && this.mineAs.contains(id);
        }

        String countText() {
            return Integer.toString(this.count);
        }

        String label() {
            return ChatForeignEmoji.label(this.key);
        }
    }
}
