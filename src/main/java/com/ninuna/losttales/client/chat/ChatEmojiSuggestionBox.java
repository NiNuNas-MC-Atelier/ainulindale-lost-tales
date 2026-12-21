package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.PointerRegions;
import com.ninuna.losttales.chat.emoji.ChatEmoji;
import com.ninuna.losttales.chat.emoji.ChatEmojiSuggester;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;

final class ChatEmojiSuggestionBox extends ChatSuggestionBox {
    private static final int ICON_GAP = 4;

    private List<ChatEmoji> matches = Collections.emptyList();
    private ChatEmojiSuggester.Query query;
    private int selectedIndex;
    private int dismissedColonIndex = -1;

    void update(String text, int cursor) {
        ChatEmojiSuggester.Query found =
                ChatEmojiSuggester.findQuery(text, cursor);
        if (found == null) {
            this.query = null;
            this.matches = Collections.emptyList();
            this.dismissedColonIndex = -1;
            return;
        }
        if (found.colonIndex != this.dismissedColonIndex) {
            this.dismissedColonIndex = -1;
        }
        boolean changed = this.query == null
                || this.query.colonIndex != found.colonIndex
                || !this.query.prefix.equals(found.prefix);
        this.query = found;
        if (changed) {
            this.matches = ChatEmojiSuggester.matches(
                    found.prefix, MAX_ROWS);
            this.selectedIndex = 0;
        }
    }

    @Override
    boolean isActive() {
        return this.query != null && !this.matches.isEmpty()
                && this.query.colonIndex != this.dismissedColonIndex;
    }

    ChatEmoji getSelected() {
        return isActive() && this.selectedIndex < this.matches.size()
                ? this.matches.get(this.selectedIndex) : null;
    }

    ChatEmojiSuggester.Query getQuery() {
        return this.query;
    }

    void moveSelection(int delta) {
        if (!isActive()) {
            return;
        }
        int size = this.matches.size();
        this.selectedIndex =
                ((this.selectedIndex + delta) % size + size) % size;
    }

    void dismiss() {
        if (this.query != null) {
            this.dismissedColonIndex = this.query.colonIndex;
        }
    }

    @Override
    int shownRows() {
        return this.matches.size();
    }

    ChatEmoji at(int row) {
        return row >= 0 && row < this.matches.size()
                ? this.matches.get(row) : null;
    }

    void draw(Minecraft minecraft, FontRenderer font,
              PointerRegions regions, int screenHeight,
              int inputX, double mouseX, double mouseY) {
        if (!isActive()) {
            return;
        }
        int hoveredRow = rowAt(font, mouseX, mouseY, screenHeight, inputX);
        if (hoveredRow >= 0) {
            this.selectedIndex = hoveredRow;
        }
        int top = drawFrame(font, regions, screenHeight, inputX,
                this.selectedIndex < this.matches.size()
                        ? this.selectedIndex : -1);
        for (int row = 0; row < this.matches.size(); row++) {
            ChatEmoji emoji = this.matches.get(row);
            int rowTop = top + PADDING + row * ROW_HEIGHT;
            ChatInlineIcons.drawEmoji(minecraft, emoji,
                    ChatInlineIcons.boxLeft(inputX + PADDING,
                            ChatInlineIcons.SLOT_WIDTH),
                    ChatInlineIcons.boxTop(rowTop + 2,
                            ChatInlineIcons.SLOT_WIDTH),
                    ChatInlineIcons.CONTENT_SIZE, 255);
            LostTalesChatVisualStyle.drawPlain(font, emoji.getShortcode(),
                    inputX + PADDING + ChatInlineIcons.SLOT_WIDTH + ICON_GAP,
                    rowTop + 2,
                    255);
        }
    }

    @Override
    int boxWidth(FontRenderer font) {
        int width = 0;
        for (ChatEmoji emoji : this.matches) {
            width = Math.max(width,
                    font.getStringWidth(emoji.getShortcode()));
        }
        return PADDING + ChatInlineIcons.SLOT_WIDTH + ICON_GAP + width
                + PADDING;
    }
}
