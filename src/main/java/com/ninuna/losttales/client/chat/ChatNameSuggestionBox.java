package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.PointerRegions;
import com.ninuna.losttales.gui.style.LostTalesUiCornerMark;
import com.ninuna.losttales.chat.ChatMentionCandidate;
import com.ninuna.losttales.chat.ChatNameSuggester;
import com.ninuna.losttales.chat.ChatPresenceIdentity;
import com.ninuna.losttales.chat.emoji.ChatEmoji;
import com.ninuna.losttales.client.render.player.LostTalesCharacterHeadIconRenderer;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;

final class ChatNameSuggestionBox extends ChatSuggestionBox {
    private static final int ICON_SIZE = 8;
    private static final int ICON_WIDTH =
            ICON_SIZE + LostTalesUiCornerMark.OVERHANG_X;
    private static final int ICON_GAP = 3;

    private List<ChatMentionCandidate> matches = Collections.emptyList();
    private ChatNameSuggester.Query query;
    private int selectedIndex;
    private int dismissedAtIndex = -1;
    private int candidateRevision = -1;

    void update(String text, int cursor,
                List<ChatMentionCandidate> candidates, int revision) {
        ChatNameSuggester.Query found =
                ChatNameSuggester.findQuery(text, cursor);
        if (found == null) {
            this.query = null;
            this.matches = Collections.emptyList();
            this.dismissedAtIndex = -1;
            return;
        }
        if (found.atIndex != this.dismissedAtIndex) {
            this.dismissedAtIndex = -1;
        }
        boolean changed = this.query == null
                || this.query.atIndex != found.atIndex
                || !this.query.prefix.equals(found.prefix)
                || this.candidateRevision != revision;
        this.query = found;
        if (changed) {
            this.matches = ChatNameSuggester.matches(
                    found.prefix, candidates, MAX_ROWS);
            this.candidateRevision = revision;
            if (this.selectedIndex >= this.matches.size()) {
                this.selectedIndex = 0;
            }
        }
    }

    @Override
    boolean isActive() {
        return this.query != null && !this.matches.isEmpty()
                && this.query.atIndex != this.dismissedAtIndex;
    }

    ChatMentionCandidate getSelected() {
        return isActive() && this.selectedIndex < this.matches.size()
                ? this.matches.get(this.selectedIndex) : null;
    }

    ChatNameSuggester.Query getQuery() {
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
            this.dismissedAtIndex = this.query.atIndex;
        }
    }

    @Override
    int shownRows() {
        return this.matches.size();
    }

    ChatMentionCandidate at(int row) {
        return row >= 0 && row < this.matches.size()
                ? this.matches.get(row) : null;
    }

    void draw(Minecraft minecraft, FontRenderer font,
              PointerRegions regions, int screenHeight, int inputX,
              double mouseX, double mouseY) {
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
            int rowTop = top + PADDING + row * ROW_HEIGHT;
            ChatMentionCandidate candidate = this.matches.get(row);
            drawFace(minecraft, candidate, inputX + PADDING, rowTop + 1);
            LostTalesUiInk.drawText(font,
                    "@" + candidate.getDisplayName(),
                    inputX + PADDING + ICON_WIDTH + ICON_GAP, rowTop + 2,
                    rowColor(candidate), 255);
        }
    }

    private static int rowColor(ChatMentionCandidate candidate) {
        return ChatMentionColors.rowColorOf(candidate);
    }

    private static void drawFace(Minecraft minecraft,
                                 ChatMentionCandidate candidate,
                                 int x, int y) {
        UUID account = accountId(candidate);
        if (minecraft == null || account == null) {
            return;
        }
        if (LostTalesChatMessagePacket.isDiscordSender(account)) {
            int inset = (ChatEmoji.SPRITE_SIZE - ICON_SIZE) / 2;
            ChatInlineIcons.drawEmoji(minecraft, ChatEmoji.DISCORD,
                    x - inset, y - inset, ChatEmoji.SPRITE_SIZE, 255);
            return;
        }
        int shadow = LostTalesUiInk.shadowAlpha(255);
        if (shadow > 0) {
            ChatPresenceMark.beginShadowCut(x, y, ICON_SIZE);
            try {
                LostTalesChatOverlayRenderer.drawHeadShadow(minecraft, false,
                        true, account, null, x, y, ICON_SIZE, shadow / 255.0F);
            } finally {
                ChatPresenceMark.endHeadCut();
            }
        }
        ChatPresenceMark.beginHeadCut(x, y, ICON_SIZE);
        try {
            LostTalesCharacterHeadIconRenderer.drawAccountHead(minecraft,
                    account, x, y, ICON_SIZE, 1.0F, 1.0F);
        } finally {
            ChatPresenceMark.endHeadCut();
        }
        ChatPresenceMark.draw(x, y, ICON_SIZE,
                ClientChatPresence.presenceOf(account, identityOf(candidate)),
                255);
    }

    private static ChatPresenceIdentity identityOf(
            ChatMentionCandidate candidate) {
        String id = candidate.getCharacterId();
        if (id.length() == 0) {
            return ChatPresenceIdentity.ACCOUNT;
        }
        try {
            return ChatPresenceIdentity.character(UUID.fromString(id));
        } catch (IllegalArgumentException notAnId) {
            return ChatPresenceIdentity.ACCOUNT;
        }
    }

    private static UUID accountId(ChatMentionCandidate candidate) {
        String id = candidate == null ? "" : candidate.getAccountId();
        if (id.length() == 0) {
            return null;
        }
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException notAnId) {
            return null;
        }
    }

    @Override
    int boxWidth(FontRenderer font) {
        int width = 0;
        for (int index = 0; index < this.matches.size(); index++) {
            width = Math.max(width, font.getStringWidth(
                    "@" + this.matches.get(index).getDisplayName()));
        }
        return width + PADDING * 2 + ICON_WIDTH + ICON_GAP;
    }
}
