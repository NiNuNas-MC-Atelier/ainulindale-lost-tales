package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.BarLead;
import com.ninuna.losttales.client.window.TabIcons;
import com.ninuna.losttales.client.window.WindowBar;
import com.ninuna.losttales.client.window.WindowPlacement;
import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.style.LostTalesUiFramedButton;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public final class ChatInputBarTest {

    @After
    public void reset() {
        ClientChatChannelState.clear();
    }

    @Test
    public void barSlotsCountFromTheRightEdgeInButtonSteps() {
        int send = ChatInputBar.barSlotLeft(200, 0);
        int first = ChatInputBar.barSlotLeft(200, 1);
        int second = ChatInputBar.barSlotLeft(200, 2);
        assertEquals("the send glyph 7 from the edge", 7,
                200 - inkEnd(send));
        assertEquals("7, the hairline, 7 between send and the next", 15,
                inkStart(send) - inkEnd(first));
        assertEquals("5 between the other glyphs", 5,
                inkStart(first) - inkEnd(second));
        int step = ChatPickerPanel.BUTTON_SIZE + ChatPickerPanel.BUTTON_MARGIN;
        assertEquals(first - 2 * step, ChatInputBar.barSlotLeft(200, 3));
    }

    private static int inkStart(int left) {
        return left + (ChatPickerPanel.BUTTON_SIZE - 10) / 2;
    }

    private static int inkEnd(int left) {
        return inkStart(left) + 10;
    }

    @Test
    public void theCounterScaleSnapsToWholeDisplayPixels() {
        assertEquals(1.0F, ChatInputBar.counterScale(1), 0.0F);
        assertEquals(0.5F, ChatInputBar.counterScale(2), 0.0F);
        assertEquals(2.0F / 3.0F, ChatInputBar.counterScale(3), 0.0001F);
        assertEquals(0.75F, ChatInputBar.counterScale(4), 0.0F);
        assertEquals(5.0F / 6.0F, ChatInputBar.counterScale(6), 0.0001F);
    }

    @Test
    public void smallTextIsCentredOnTheCapitals() {
        assertEquals(0.0F,
                LostTalesChatVisualStyle.smallTextTopOffset(1), 0.0F);
        assertEquals(1.5F,
                LostTalesChatVisualStyle.smallTextTopOffset(2), 0.0F);
        assertEquals(1.0F,
                LostTalesChatVisualStyle.smallTextTopOffset(3), 0.0F);
        assertEquals(0.75F,
                LostTalesChatVisualStyle.smallTextTopOffset(4), 0.0F);
    }

    @Test
    public void theCounterSlotHoldsTheWidestCountAtItsScale() {
        int widestInk = 3 * 6 + 6 + 18 - 1;
        assertEquals(41, ChatInputBar.counterSlotWidth(widestInk, 1.0F));
        assertEquals(21, ChatInputBar.counterSlotWidth(widestInk,
                ChatInputBar.counterScale(2)));
        assertEquals(28, ChatInputBar.counterSlotWidth(widestInk,
                ChatInputBar.counterScale(3)));
        assertEquals(31, ChatInputBar.counterSlotWidth(widestInk,
                ChatInputBar.counterScale(4)));
    }

    @Test
    public void theFramedButtonsShareOneHeight() {
        assertEquals(18, LostTalesUiFramedButton.HEIGHT);
        assertEquals(TabIcons.SIZE + 2 * LostTalesUiFramedButton.INSET,
                LostTalesUiFramedButton.HEIGHT);
        assertEquals(LostTalesChatOverlayRenderer.CONTENT_BOX_HEIGHT
                + 2 * LostTalesUiFramedButton.INSET, LostTalesUiFramedButton.HEIGHT);
        assertEquals(LostTalesUiFramedButton.HEIGHT,
                LostTalesChatOverlayRenderer.TOOLBAR_HEIGHT);
        assertEquals(LostTalesUiFramedButton.HEIGHT, ChatReactionMarker.HEIGHT);
        assertEquals(ChatReactionMarker.ICON + 2 * ChatReactionMarker.PAD,
                ChatReactionMarker.HEIGHT);
        assertEquals(LostTalesUiFramedButton.HEIGHT,
                BarLead.IDENTITY_SIZE);
        assertEquals(LostTalesChatOverlayRenderer.HEAD_SIZE
                        + 2 * LostTalesUiFramedButton.WIDE_INSET,
                BarLead.IDENTITY_SIZE);
        assertEquals(LostTalesUiFramedButton.HEIGHT, ChatInputBar.CONTENT_HEIGHT);
    }

    @Test
    public void theBarKeepsTwoRowsAboveAndBelowAndFivePixelsBetweenItsFramedButtons() {
        assertEquals(2, ChatInputBar.CLEARANCE);
        assertEquals(1 + 2 + LostTalesUiFramedButton.HEIGHT + 2,
                WindowPlacement.BAR_STRIP_HEIGHT);
        assertEquals(7, WindowStyle.EDGE_GAP);
        assertEquals(5, BarLead.BUTTON_GAP);
    }

    @Test
    public void theWellLaysItsContentOutLikeAMessageRow() {
        int barTop = 100;
        int contentTop = ChatInputBar.contentTopFor(barTop);
        int wellTop = ChatInputBar.wellTopFor(barTop);
        int wellBottom = wellTop + ChatInputBar.WELL_HEIGHT;
        int textTop = ChatInputBar.textTopFor(barTop);
        int caretTop = ChatInputField.caretTop(textTop);
        int caretBottom = caretTop + (int)ChatInlineIcons.CONTENT_SIZE;
        assertEquals(1 + ChatInputBar.CLEARANCE, contentTop - barTop);
        assertEquals(ChatInputBar.CLEARANCE, barTop + WindowPlacement.BAR_STRIP_HEIGHT
                - (contentTop + ChatInputBar.CONTENT_HEIGHT));
        assertEquals(LostTalesUiFramedButton.HEIGHT, ChatInputBar.CONTENT_HEIGHT);
        assertEquals(LostTalesChatOverlayRenderer.LINE_HEIGHT,
                ChatInputBar.WELL_HEIGHT);
        assertEquals(3, wellTop - contentTop);
        assertEquals(3, contentTop + ChatInputBar.CONTENT_HEIGHT - wellBottom);
        int rowTop = wellTop;
        assertEquals(WindowStyle.ROW_TEXT_TOP,
                textTop - rowTop);
        assertEquals(1, caretTop - rowTop);
        assertEquals(1, rowTop + LostTalesChatOverlayRenderer.LINE_HEIGHT
                - caretBottom);
        assertEquals(rowTop + LostTalesChatOverlayRenderer.LINE_HEIGHT,
                caretBottom + LostTalesUiInk.SHADOW_OFFSET);
        assertEquals(textTop + WindowStyle.centredBoxTop(
                        (int)ChatInlineIcons.CONTENT_SIZE),
                ChatInlineIcons.boxTop(textTop, ChatInlineIcons.SLOT_WIDTH),
                0.0F);
        assertEquals(rowTop, ChatInlineIcons.boxTop(textTop,
                ChatInlineIcons.SLOT_WIDTH), 0.0F);
        assertEquals(ChatInputBar.controlTopFor(barTop), rowTop);
    }

    @Test
    public void theNoticeFadesInQuicklyAndOutSlowly() {
        assertEquals(0.0F, ChatInputBar.noticeOpacity(0.0F), 0.0F);
        assertEquals(0.5F, ChatInputBar.noticeOpacity(50.0F), 0.0001F);
        assertEquals(1.0F, ChatInputBar.noticeOpacity(100.0F), 0.0F);
        assertEquals(1.0F, ChatInputBar.noticeOpacity(
                ChatInputBar.NOTICE_LIFETIME_MILLIS - 250.0F), 0.0F);
        assertEquals(0.5F, ChatInputBar.noticeOpacity(
                ChatInputBar.NOTICE_LIFETIME_MILLIS - 125.0F), 0.0001F);
        assertTrue(ChatInputBar.noticeOpacity(
                ChatInputBar.NOTICE_LIFETIME_MILLIS - 1.0F) < 0.01F);
    }

    @Test
    public void thePageButtonNamesTheChannelAsItsTabDoes() {
        ClientChatChannelState.clear();
        ConversationPage ooc = ConversationPage.of(ChatChannel.OOC);
        assertEquals(ClientChatChannelState.displayName(ooc),
                BarLead.fit(ooc, 0, 1000, new WindowBar.Measure() {
                    @Override
                    public int width(String text) {
                        return text.length() * 6;
                    }
                }).label);
    }

    @Test
    public void thePageButtonGivesItsNameUpForTheField() {
        int whole = 80;
        int comfortable = ChatInputBar.COMFORTABLE_FIELD_WIDTH;
        assertEquals(whole, ChatInputBar.leadWidth(whole, comfortable));
        assertEquals(whole, ChatInputBar.leadWidth(whole, comfortable + 30));
        assertEquals(whole - 1, ChatInputBar.leadWidth(whole, comfortable - 1));
        assertEquals(whole - 10,
                ChatInputBar.leadWidth(whole, comfortable - 10));
    }
}
