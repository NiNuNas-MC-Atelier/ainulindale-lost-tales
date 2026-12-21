package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import java.util.List;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public final class ChatRowSizesTest {

    private static final int LINE = ChatStackRows.LINE_HEIGHT;
    private static final int TEXT_OFFSET =
            LostTalesChatOverlayRenderer.TEXT_OFFSET;

    private static final ChatLineWrapper.TextMetrics METRICS =
            new ChatLineWrapper.TextMetrics() {
                @Override
                public int width(String text) {
                    return text.length() * 6;
                }
            };

    @After
    public void resetSizes() {
        LostTalesConfig.chatSpeakerSize = LostTalesConfig.CHAT_SIZE_LARGER;
        LostTalesConfig.chatFeedSpeakerSize =
                LostTalesConfig.CHAT_SIZE_LARGER;
        LostTalesConfig.chatFeedMessageSize =
                LostTalesConfig.CHAT_SIZE_SMALLER;
        LostTalesConfig.chatQuoteSize = LostTalesConfig.CHAT_SIZE_SMALLER;
        LostTalesConfig.chatFeedQuoteSize = LostTalesConfig.CHAT_SIZE_SAME;
    }

    @Test
    public void everySizeIsAWholeDisplayPixelStep() {
        assertEquals(2, LostTalesChatVisualStyle.rowPixels(1.0F, 3, -1));
        assertEquals(3, LostTalesChatVisualStyle.rowPixels(1.0F, 3, 0));
        assertEquals(4, LostTalesChatVisualStyle.rowPixels(1.0F, 3, 1));
        assertEquals(1, LostTalesChatVisualStyle.rowPixels(1.0F, 1, -1));
        assertEquals(2, LostTalesChatVisualStyle.rowPixels(1.0F, 1, 1));
        assertEquals(2, LostTalesChatVisualStyle.rowPixels(0.87F, 3, -1));
        assertEquals(3, LostTalesChatVisualStyle.rowPixels(0.87F, 3, 1));
        for (int factor = 1; factor <= 4; factor++) {
            assertEquals("factor " + factor,
                    LostTalesChatVisualStyle.rowPixels(1.0F, factor, -1),
                    LostTalesChatVisualStyle.smallPixels(1.0F, factor));
        }
    }

    @Test
    public void aSizeOptionNamesItsStep() {
        assertEquals(-1, LostTalesChatVisualStyle.sizeStep(
                LostTalesConfig.CHAT_SIZE_SMALLER));
        assertEquals(0, LostTalesChatVisualStyle.sizeStep(
                LostTalesConfig.CHAT_SIZE_SAME));
        assertEquals(1, LostTalesChatVisualStyle.sizeStep(
                LostTalesConfig.CHAT_SIZE_LARGER));
        assertEquals(0, LostTalesChatVisualStyle.sizeStep(null));
        assertEquals(0, LostTalesChatVisualStyle.sizeStep("HUGE"));
        assertEquals(LostTalesConfig.CHAT_SIZE_LARGER,
                LostTalesConfig.normalizeSize("larger",
                        LostTalesConfig.CHAT_SIZE_SAME));
        assertEquals(LostTalesConfig.CHAT_SIZE_SAME,
                LostTalesConfig.normalizeSize("HUGE",
                        LostTalesConfig.CHAT_SIZE_SAME));
    }

    @Test
    public void theFeedShowsTheVoicePlainAndShrinksWhatItSays() {
        assertEquals(1, LostTalesChatVisualStyle.sizeStep(
                LostTalesConfig.chatSpeakerSize));
        assertEquals(1, LostTalesChatVisualStyle.sizeStep(
                LostTalesConfig.chatFeedSpeakerSize));
        assertEquals(-1, LostTalesChatVisualStyle.sizeStep(
                LostTalesConfig.chatFeedMessageSize));
        assertEquals(-1, LostTalesChatVisualStyle.sizeStep(
                LostTalesConfig.chatQuoteSize));
        assertEquals(0, LostTalesChatVisualStyle.sizeStep(
                LostTalesConfig.chatFeedQuoteSize));
        assertEquals(0, LostTalesChatVisualStyle.messageStep(true));
        assertEquals(-1, LostTalesChatVisualStyle.messageStep(false));
        assertEquals(1, LostTalesChatVisualStyle.messageStep(true)
                + LostTalesChatVisualStyle.sizeStep(
                        LostTalesConfig.chatSpeakerSize));
        assertEquals(0, LostTalesChatVisualStyle.messageStep(false)
                + LostTalesChatVisualStyle.sizeStep(
                        LostTalesConfig.chatFeedSpeakerSize));
        assertEquals(-1, LostTalesChatVisualStyle.messageStep(true)
                + LostTalesChatVisualStyle.sizeStep(
                        LostTalesConfig.chatQuoteSize));
        assertEquals(-1, LostTalesChatVisualStyle.messageStep(false)
                + LostTalesChatVisualStyle.sizeStep(
                        LostTalesConfig.chatFeedQuoteSize));
        assertEquals(1, LostTalesChatVisualStyle.rowPixels(1.0F, 3, -2));
        assertEquals(2, LostTalesChatVisualStyle.rowPixels(1.0F, 4, -2));
        assertEquals(1, LostTalesChatVisualStyle.rowPixels(1.0F, 2, -2));
        assertEquals(1.0F, LostTalesChatVisualStyle.messageRowScale(true),
                0.0F);
    }

    @Test
    public void theOptionsChangeTheSizes() {
        LostTalesConfig.chatSpeakerSize = LostTalesConfig.CHAT_SIZE_SAME;
        assertEquals(1.0F, LostTalesChatVisualStyle.speakerRowScale(true),
                0.0F);
        assertEquals(LINE, ChatStackRows.speakerRowHeight(true));
        LostTalesConfig.chatSpeakerSize = LostTalesConfig.CHAT_SIZE_LARGER;
        assertTrue(LostTalesChatVisualStyle.speakerRowScale(true) > 1.0F);
        assertTrue(ChatStackRows.speakerRowHeight(true) > LINE);
    }

    @Test
    public void everyRowStandsOnTheLineTheWordsDo() {
        for (int factor = 1; factor <= 4; factor++) {
            int large = LostTalesChatVisualStyle.rowPixels(1.0F, factor, 1);
            int small = LostTalesChatVisualStyle.rowPixels(1.0F, factor, -1);
            assertEquals("factor " + factor, TEXT_OFFSET,
                    LostTalesChatVisualStyle.rowRise(1.0F, factor, large));
            assertEquals("factor " + factor,
                    factor == 1 ? 0 : -TEXT_OFFSET,
                    LostTalesChatVisualStyle.rowRise(1.0F, factor, small));
            float largeScale = (factor + 1) / (float)factor;
            assertEquals("factor " + factor,
                    TEXT_OFFSET * (largeScale - 1.0F),
                    LostTalesChatVisualStyle.rowRise(1.0F, factor, large)
                            / (float)factor, 0.0001F);
        }
    }

    @Test
    public void aRowIsAsTallAsTheTextItIsDrawnIn() {
        assertEquals(24, ChatStackRows.rowHeight(2.0F));
        assertEquals(18, ChatStackRows.rowHeight(1.5F));
        assertEquals(16, ChatStackRows.rowHeight(4.0F / 3.0F));
        assertEquals(15, ChatStackRows.rowHeight(1.25F));
        assertEquals(LINE, ChatStackRows.rowHeight(1.0F));
        assertEquals(9, ChatStackRows.rowHeight(0.75F));
        assertEquals(8, ChatStackRows.rowHeight(2.0F / 3.0F));
        assertEquals(6, ChatStackRows.rowHeight(0.5F));
        for (int factor = 1; factor <= 4; factor++) {
            float large = (factor + 1) / (float)factor;
            float small = LostTalesChatVisualStyle.smallTextScale(factor);
            assertEquals("factor " + factor, LINE * large,
                    ChatStackRows.rowHeight(large), 0.0001F);
            assertEquals("factor " + factor, LINE * small,
                    ChatStackRows.rowHeight(small), 0.0001F);
        }
    }

    @Test
    public void theWrapperMarksTheSpeakersRowsAndTheWords() {
        List<IChatComponent> lines = ChatLineWrapper.wrap(METRICS,
                message("<Aldric> ", "aaa bbb ccc ddd eee fff ggg hhh"),
                100, true, 1.0F, 1.0F, 1.0F, null);
        assertNotNull(lines);
        assertTrue(lines.size() > 2);
        assertTrue(ChatLayoutMarker.isHeaderRow(lines.get(0)));
        assertFalse(ChatLayoutMarker.isBodyRow(lines.get(0)));
        for (int index = 1; index < lines.size(); index++) {
            assertFalse("row " + index,
                    ChatLayoutMarker.isHeaderRow(lines.get(index)));
            assertTrue("row " + index,
                    ChatLayoutMarker.isBodyRow(lines.get(index)));
        }
    }

    @Test
    public void aReplyKeepsItsQuoteItsNameAndItsWordsApart() {
        ChatComponentText root = new ChatComponentText("");
        root.appendSibling(ChatReplyMarker.applyIcon(
                new ChatComponentText(""), 0x9C807E, 42L));
        root.appendSibling(ChatReplyMarker.apply(
                new ChatComponentText("<Beren> the road"), 0xFCECD1, 42L));
        root.appendSibling(ChatLayoutMarker.lineBreak());
        root.appendSibling(ChatLayoutMarker.anchor());
        root.appendSibling(text("<Aldric> "));
        root.appendSibling(ChatLayoutMarker.bodyBreak(0xFFFFFF));
        root.appendSibling(text("hello"));
        List<IChatComponent> lines = ChatLineWrapper.wrap(METRICS, root, 200,
                true, 1.0F, 1.0F, 1.0F, null);
        assertEquals(3, lines.size());
        assertTrue(ChatReplyMarker.isQuoteRow(lines.get(0)));
        assertFalse(ChatLayoutMarker.isHeaderRow(lines.get(0)));
        assertFalse(ChatLayoutMarker.isBodyRow(lines.get(0)));
        assertTrue(ChatLayoutMarker.isHeaderRow(lines.get(1)));
        assertTrue(ChatLayoutMarker.isBodyRow(lines.get(2)));
        assertEquals(ChatStackRows.quoteRowHeight(true),
                heightOf(new ChatLine(0, lines.get(0), 1)));
        assertEquals(ChatStackRows.speakerRowHeight(true),
                heightOf(new ChatLine(0, lines.get(1), 1)));
        assertEquals(ChatStackRows.messageRowHeight(true),
                heightOf(new ChatLine(0, lines.get(2), 1)));
    }

    @Test
    public void aGroupedContinuationIsAllWords() {
        ChatComponentText root = new ChatComponentText("");
        root.appendSibling(ChatLayoutMarker.anchor());
        root.appendSibling(ChatLayoutMarker.bodyBreak(0xFFFFFF));
        root.appendSibling(text("and on, down from the door"));
        List<IChatComponent> lines = ChatLineWrapper.wrap(METRICS, root,
                100, true, 1.0F, 1.0F, 1.0F, null);
        assertNotNull(lines);
        for (int index = 0; index < lines.size(); index++) {
            assertFalse("row " + index,
                    ChatLayoutMarker.isHeaderRow(lines.get(index)));
            assertTrue("row " + index,
                    ChatLayoutMarker.isBodyRow(lines.get(index)));
        }
    }

    @Test
    public void aRowIsLaidOutAgainstTheRoomItsSizeLeavesIt() {
        assertEquals(100, ChatLineWrapper.roomFor(100, 1.0F));
        assertEquals(66, ChatLineWrapper.roomFor(100, 1.5F));
        assertEquals(75, ChatLineWrapper.roomFor(100, 4.0F / 3.0F));
        assertEquals(150, ChatLineWrapper.roomFor(100, 2.0F / 3.0F));
        assertEquals(1, ChatLineWrapper.roomFor(1, 2.0F));

        ChatComponentText root = message("<Aldric Grey> ", "hello");
        List<IChatComponent> whole = ChatLineWrapper.wrap(METRICS, root,
                100, true, 1.0F, 1.0F, 1.0F, null);
        List<IChatComponent> large = ChatLineWrapper.wrap(METRICS, root,
                100, true, 1.5F, 1.0F, 1.0F, null);
        assertEquals(2, whole.size());
        assertEquals(3, large.size());
        assertTrue(ChatLayoutMarker.isHeaderRow(large.get(0)));
        assertTrue(ChatLayoutMarker.isHeaderRow(large.get(1)));
        assertTrue(ChatLayoutMarker.isBodyRow(large.get(2)));

        ChatComponentText long_ = message("<A> ", "aaaaaa bbbbbb cccccc");
        assertEquals(4, ChatLineWrapper.wrap(METRICS, long_, 78, true,
                1.0F, 1.0F, 1.0F, null).size());
        assertEquals(2, ChatLineWrapper.wrap(METRICS, long_, 78, true,
                1.0F, 0.5F, 1.0F, null).size());
    }

    @Test
    public void aStampIsCentredInTheRowsOfTheWords() {
        assertEquals(-TEXT_OFFSET,
                LostTalesChatOverlayRenderer.stampTextTop(0, LINE, 0, 1.0F),
                0.0001F);
        assertEquals(-TEXT_OFFSET,
                LostTalesChatOverlayRenderer.stampTextTop(-12, 16, 14, 1.0F),
                0.0001F);
        float small = 2.0F / 3.0F;
        float top = LostTalesChatOverlayRenderer.stampTextTop(0, LINE, 0,
                small);
        float wordsMiddle = -TEXT_OFFSET
                + LostTalesUiInk.CAP_HEIGHT / 2.0F;
        float stampMiddle = top
                + LostTalesUiInk.CAP_HEIGHT * small / 2.0F;
        assertTrue(stampMiddle <= wordsMiddle + 0.0001F);
        assertTrue(stampMiddle > wordsMiddle - 1.0F);
    }

    private static ChatComponentText message(String sender, String body) {
        ChatComponentText root = new ChatComponentText("");
        root.appendSibling(ChatLayoutMarker.anchor());
        root.appendSibling(text(sender));
        root.appendSibling(ChatLayoutMarker.bodyBreak(0xFFFFFF));
        root.appendSibling(text(body));
        return root;
    }

    private static ChatComponentText text(String value) {
        ChatComponentText component = new ChatComponentText(value);
        component.setChatStyle(new ChatStyle().setColor(
                EnumChatFormatting.WHITE));
        return component;
    }

    private static int heightOf(ChatLine line) {
        ChatStackRows rows = new ChatStackRows();
        rows.reset(java.util.Collections.singletonList(line), -1, true);
        return rows.height(0);
    }
}
