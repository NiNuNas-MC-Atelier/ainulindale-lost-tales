package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.Window;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.chat.ChatMessageValidator;
import com.ninuna.losttales.chat.ChatNames;
import com.ninuna.losttales.chat.ChatReplyReference;
import com.ninuna.losttales.client.gui.animation.LostTalesGuiAnimationSample;
import com.ninuna.losttales.util.LostTalesWords;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.util.StatCollector;
import org.lwjgl.opengl.GL11;

final class ChatComposer {
    private long replyToMessageId = ChatMessageIds.NONE;
    private String replyToName = "";
    private String replyToExcerpt = "";
    private ChatHeadMarker.Data replyToHead;
    private ConversationPage replyPage;
    private long editingMessageId = ChatMessageIds.NONE;
    private ConversationPage editingPage;
    private double chipLeft;
    private double chipTop;
    private double chipRight;
    private double chipBottom;

    void startReply(ConversationPage page, long messageId, String name, String excerpt,
                    ChatHeadMarker.Data head) {
        this.replyToMessageId = messageId;
        this.replyToName = name == null ? "" : name;
        this.replyToExcerpt = ChatMessageValidator.oneLine(excerpt);
        this.replyToHead = head;
        this.replyPage = page;
    }

    void startEdit(ConversationPage page, long messageId) {
        cancelReply();
        this.editingMessageId = messageId;
        this.editingPage = page;
    }

    boolean isReplying() {
        boolean named = ChatMessageIds.isServerId(this.replyToMessageId)
                || this.replyToName.length() > 0;
        return named && this.replyPage != null
                && this.replyPage.equals(ClientChatChannelState.getSelected());
    }

    boolean isEditing() {
        return ChatMessageIds.isServerId(this.editingMessageId)
                && this.editingPage != null
                && this.editingPage.equals(ClientChatChannelState.getSelected());
    }

    long editingMessageId() {
        return this.editingMessageId;
    }

    ChatReplyReference replyReference() {
        if (!isReplying()) {
            return ChatReplyReference.NONE;
        }
        ChatHeadMarker.Data head = this.replyToHead;
        int color = head == null ? ChatReplyReference.NO_COLOR
                : head.nameColor;
        ChatReplyReference reference =
                this.replyToMessageId != ChatMessageIds.NONE
                        ? ChatReplyReference.of(this.replyToMessageId,
                                this.replyToName, this.replyToExcerpt, color)
                        : ChatReplyReference.unanchored(this.replyToName,
                                this.replyToExcerpt, color);
        ClientChatMessages.Remembered answered =
                this.replyToMessageId == ChatMessageIds.NONE ? null
                        : ClientChatMessages.get(this.replyToMessageId);
        if (answered != null && answered.packet.isAction()) {
            reference = reference.asAction(true);
        }
        if (head == null || head.senderId == null) {
            return reference;
        }
        return head.npcIdentity
                ? reference.withNpcHead(head.senderId, head.skinId)
                : reference.withHead(head.senderId, head.accountIdentity,
                        head.skinId);
    }

    void cancelReply() {
        this.replyToMessageId = ChatMessageIds.NONE;
        this.replyToName = "";
        this.replyToExcerpt = "";
        this.replyToHead = null;
        this.replyPage = null;
    }

    void cancelEdit() {
        this.editingMessageId = ChatMessageIds.NONE;
        this.editingPage = null;
    }

    void forgetEditOf(long messageId) {
        if (this.editingMessageId == messageId) {
            cancelEdit();
        }
    }

    void cancelComposing(GuiTextField field) {
        if (isEditing()) {
            cancelEdit();
            field.setText("");
            ClientChatChannelState.setDraft("");
            return;
        }
        cancelReply();
    }

    void onPageSelected(ConversationPage page) {
        if (this.replyPage != null && !this.replyPage.equals(page)) {
            cancelReply();
        }
        if (this.editingPage != null && !this.editingPage.equals(page)) {
            cancelEdit();
        }
    }

    private String shownReplyName() {
        ChatHeadMarker.Data head = this.replyToHead;
        return head == null ? this.replyToName : ChatNames.sender(
                LostTalesWords.LANG, head.senderId, head.skinId, this.replyToName);
    }

    private ConversationPage composingPage() {
        return isEditing() ? this.editingPage : isReplying() ? this.replyPage : null;
    }

    boolean drawChip(FontRenderer font, Window window,
                     ChatFrame frame, LostTalesGuiAnimationSample opening,
                     int mouseX, int mouseY) {
        this.chipRight = 0;
        ConversationPage composing = composingPage();
        if (composing == null || !composing.equals(
                ChatFrame.activeTab(window,
                        ChatFrame.visibleTabs(window)))) {
            return false;
        }
        int alpha = Math.round(255.0F * opening.getOpacity());
        if (alpha < 4) {
            return false;
        }
        ChatTrailingStrip strip = ChatTrailingStrip.of(frame, font);
        int x = strip.x;
        int y = strip.y;
        int room = strip.room;
        String label = isEditing()
                ? StatCollector.translateToLocal("gui.losttales.chat.editing")
                : StatCollector.translateToLocalFormatted(
                        "gui.losttales.chat.message.replying",
                        shownReplyName());
        int labelRoom = Math.max(20, room - LostTalesUiSheet.CLOSE.getWidth()
                - 6);
        int width = (int)LostTalesUiCutName.shownWidth(
                font.getStringWidth(label), labelRoom);
        int crossX = x + width + 3;
        int crossY = y + 1;
        this.chipLeft = crossX - 2 + strip.fractionX;
        this.chipTop = crossY - 2 + strip.fractionY;
        this.chipRight = this.chipLeft + LostTalesUiSheet.CLOSE.getWidth() + 4;
        this.chipBottom = this.chipTop + LostTalesUiSheet.CLOSE.getHeight() + 4;
        LostTalesUiSheet cross = chipContains(mouseX, mouseY)
                ? LostTalesUiSheet.CLOSE_HOVER : LostTalesUiSheet.CLOSE;
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(strip.fractionX, strip.fractionY, 0.0F);
            LostTalesUiCutName.drawText(font, label, x, y, labelRoom,
                    LostTalesChatVisualStyle.asideRgb(), alpha);
            LostTalesUiInk.beginContent();
            cross.drawWithShadow(crossX, crossY, alpha);
        } finally {
            GL11.glPopMatrix();
        }
        return true;
    }

    boolean chipContains(double x, double y) {
        return this.chipRight > this.chipLeft
                && x >= this.chipLeft && x < this.chipRight
                && y >= this.chipTop && y < this.chipBottom;
    }
}
