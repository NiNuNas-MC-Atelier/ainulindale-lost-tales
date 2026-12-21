package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.gui.style.LostTalesUiFramedButton;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public final class ChatRowCentringTest {

    private static final int LINE = LostTalesChatOverlayRenderer.LINE_HEIGHT;
    private static final int TEXT_TOP =
            WindowStyle.ROW_TEXT_TOP;
    private static final int TEXT_OFFSET =
            LostTalesChatOverlayRenderer.TEXT_OFFSET;
    private static final int CAPS =
            LostTalesUiInk.CAP_HEIGHT;
    private static final int BOX =
            LostTalesChatOverlayRenderer.CONTENT_BOX_HEIGHT;

    @Test
    public void aRowIsTwelvePixelsAndTheGapTwoThirdsOfOne() {
        assertEquals(12, LINE);
        assertEquals(2, TEXT_TOP);
        assertEquals(10, TEXT_OFFSET);
        assertEquals(LINE, TEXT_TOP + TEXT_OFFSET);
        assertEquals(8, ChatStackRows.SPACER_HEIGHT);
        assertEquals(Math.round(LINE * 2.0D / 3.0D),
                ChatStackRows.SPACER_HEIGHT);
    }

    @Test
    public void theCapitalsHaveTwoClearRowsAboveAndThreeBelow() {
        assertEquals(7, CAPS);
        assertEquals(2, TEXT_TOP);
        assertEquals(3, LINE - TEXT_TOP - CAPS);
        assertEquals(3, TEXT_OFFSET - CAPS);
        assertEquals(LINE - 1, 2 * TEXT_TOP + CAPS);
        int shadowRow = TEXT_TOP + CAPS + 1;
        assertEquals(LINE - 2, shadowRow);
    }

    @Test
    public void aBoxIsCentredOnTheCapitalsOrHalfAPixelAboveThem() {
        int capsMiddle = 2 * TEXT_TOP + CAPS;
        for (int height = 1; height < LINE; height++) {
            int top = TEXT_TOP
                    + WindowStyle.centredBoxTop(height);
            int boxMiddle = 2 * top + height;
            assertTrue("height " + height, boxMiddle == capsMiddle
                    || boxMiddle == capsMiddle - 1);
            assertEquals("height " + height, height % 2 == 1,
                    boxMiddle == capsMiddle);
            assertTrue(top >= 0);
            assertTrue(top + height <= LINE);
        }
        assertEquals(0, TEXT_TOP + WindowStyle.centredBoxTop(
                LINE));
    }

    @Test
    public void theContentBoxStandsTwoRowsAboveTheText() {
        assertEquals(10, BOX);
        int top = TEXT_TOP + WindowStyle.centredBoxTop(BOX);
        assertEquals(0, top);
        assertEquals(2, LINE - top - BOX);
        assertEquals(WindowStyle.centredBoxTop(BOX),
                ChatInlineIcons.CONTENT_TOP_OFFSET);
        assertEquals(ChatInlineIcons.CONTENT_TOP_OFFSET,
                ChatInlineIcons.boxTop(0.0F, ChatInlineIcons.SLOT_WIDTH),
                0.0D);
        assertEquals(BOX, ChatReactionMarker.ICON);
    }

    @Test
    public void aHeadStandsOneRowAboveTheText() {
        int size = LostTalesChatOverlayRenderer.HEAD_SIZE;
        float offset = LostTalesChatOverlayRenderer.HEAD_TOP_OFFSET;
        assertEquals(8, size);
        assertEquals(Math.floor(offset), offset, 0.0D);
        int top = TEXT_TOP + (int)offset;
        assertEquals(1, top);
        assertEquals(3, LINE - top - size);
        assertEquals(WindowStyle.centredBoxTop(size),
                (int)offset);
    }

    @Test
    public void aReactionChipIsAFramedButtonCentredInItsRow() {
        int height = ChatReactionMarker.HEIGHT;
        assertEquals(BOX + 2 * LostTalesUiFramedButton.INSET, height);
        assertEquals(18, ChatStackRows.reactionRowHeight(1.0F));
        assertEquals(LINE, ChatStackRows.reactionRowHeight(0.5F));
        assertEquals(LINE, ChatStackRows.reactionRowHeight(2.0F / 3.0F));
        assertEquals(14, ChatStackRows.reactionRowHeight(0.75F));
        float textTop = LostTalesChatOverlayRenderer.reactionTextTop(100, 18,
                1.0F);
        float chipTop = textTop - ChatReactionMarker.TEXT_DROP;
        assertEquals(82.0F, chipTop, 0.0F);
        assertEquals(100.0F, chipTop + height, 0.0F);
        int emojiTop = LostTalesChatVisualStyle.chipEmojiTop(0);
        assertEquals(LostTalesUiFramedButton.INSET, emojiTop);
        assertEquals(LostTalesUiFramedButton.INSET, height - (emojiTop + BOX));
        float capsMiddle = ChatReactionMarker.TEXT_DROP + CAPS / 2.0F;
        float emojiMiddle = emojiTop + BOX / 2.0F;
        assertEquals(0.5F, emojiMiddle - capsMiddle, 0.0F);
        float half = LostTalesChatOverlayRenderer.reactionTextTop(100, LINE,
                0.5F) - ChatReactionMarker.TEXT_DROP * 0.5F;
        assertEquals(89.5F, half, 0.0F);
        assertEquals(0.0F, (half * 2.0F) % 1.0F, 0.0F);
    }

    @Test
    public void theToolbarStandsOnItsRowsCapitals() {
        assertEquals(BOX + 8, LostTalesChatOverlayRenderer.TOOLBAR_HEIGHT);
        int rowBottom = 100;
        int capsTop = rowBottom - LINE + TEXT_TOP;
        float top = LostTalesChatOverlayRenderer.toolbarTop(rowBottom, LINE,
                2, 1, 2.0F);
        assertEquals(capsTop - 1.0F, top, 0.0F);
        assertEquals(0.0F, (top * 2.0F) % 1.0F, 0.0F);
        float third = LostTalesChatOverlayRenderer.toolbarTop(rowBottom, LINE,
                3, 2, 3.0F);
        assertEquals(capsTop * 3.0F - 8.0F, third * 3.0F, 0.001F);
        assertEquals(0.0F, Math.abs(Math.round(third * 3.0F) - third * 3.0F), 0.001F);
    }

    @Test
    public void theSpeechBubbleTakesOneRowWhereverItIsDrawn() {
        int height = LostTalesUiSheet.SPEECH_BUBBLE.getHeight();
        assertEquals(6, height);
        int top = WindowStyle.centredBoxTop(height);
        assertEquals(2, TEXT_TOP + top);
        assertEquals(4, LINE - (TEXT_TOP + top + height));
        for (int slot = 8; slot <= ChatInlineIcons.SLOT_WIDTH; slot++) {
            assertEquals(top, ChatInlineIcons.spriteTop(
                    ChatInlineIcons.boxTop(0.0F, slot),
                    ChatInlineIcons.contentSize(slot), height), 0.0D);
        }
    }

    @Test
    public void aSpriteInTheContentBoxFollowsTheRowsRule() {
        for (int extent = 1; extent <= BOX; extent++) {
            assertEquals("extent " + extent,
                    WindowStyle.centredBoxTop(extent),
                    ChatInlineIcons.spriteTop(
                            ChatInlineIcons.boxTop(0.0F,
                                    ChatInlineIcons.SLOT_WIDTH),
                            ChatInlineIcons.CONTENT_SIZE, extent), 0.0D);
        }
    }

    @Test
    public void aHoverRuleStandsOnTheDescendersShadowRow() {
        int rule = TEXT_TOP + LostTalesChatVisualStyle.UNDERLINE_ROW;
        assertEquals(TEXT_TOP + CAPS + 1, rule);
        assertEquals(LINE - 2, rule);
        assertEquals(LINE - 1, rule + LostTalesUiInk.SHADOW_OFFSET);
    }

    @Test
    public void aDividerRuleAndItsDateShareTheCapitalsMiddle() {
        int rule = TEXT_TOP + WindowStyle.centredBoxTop(1);
        assertEquals(5, rule);
        assertEquals(6, LINE - 1 - rule);
        assertEquals(3, rule - TEXT_TOP);
        assertEquals(3, TEXT_TOP + CAPS - 1 - rule);
        int capsMiddle = 2 * TEXT_TOP + CAPS;
        int ruleMiddle = 2 * rule + 1;
        assertEquals(ruleMiddle, capsMiddle);
    }
}
