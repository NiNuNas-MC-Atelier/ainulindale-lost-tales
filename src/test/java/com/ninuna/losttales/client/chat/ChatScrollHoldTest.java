package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatMessageIds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.util.ChatComponentText;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

public final class ChatScrollHoldTest {

    @Before
    public void reset() {
        ClientChatChannelViews.clear();
    }

    @After
    public void cleanUp() {
        ClientChatChannelViews.clear();
    }

    private static List<ChatLine> history(int... chatLineIds) {
        List<ChatLine> lines = new ArrayList<ChatLine>();
        for (int index = 0; index < chatLineIds.length; index++) {
            lines.add(new ChatLine(0, new ChatComponentText("x"),
                    chatLineIds[index]));
        }
        return lines;
    }

    private static ChatFrame frameOver(List<ChatLine> lines,
                                             int dividerLineIndex) {
        ChatFrame frame = ChatFrame.feed();
        frame.lines = lines;
        frame.dividerLineIndex = dividerLineIndex;
        return frame;
    }

    @Test
    public void arrivingMessagesDoNotMoveThePageBeingRead() {
        ConversationPage page = ConversationPage.of(ChatChannel.GLOBAL);
        List<ChatLine> lines = history(10, 9, 8, 7, 6, 5, 4, 3, 2, 1);
        scroll(page, 4, lines.size(), 3.0D);
        ClientChatChannelViews.holdPosition(page, frameOver(lines, -1));
        assertEquals(4.0D,
                ClientChatChannelViews.getScroll(page, lines.size(), 3.0D),
                0.0001D);

        List<ChatLine> grown = history(12, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1);
        ClientChatChannelViews.holdPosition(page, frameOver(grown, -1));
        assertEquals(6.0D,
                ClientChatChannelViews.getScroll(page, grown.size(), 3.0D),
                0.0001D);
    }

    @Test
    public void aViewAtTheNewestMessageIsPushedAlong() {
        ConversationPage page = ConversationPage.of(ChatChannel.OOC);
        List<ChatLine> lines = history(3, 2, 1);
        ClientChatChannelViews.holdPosition(page, frameOver(lines, -1));
        List<ChatLine> grown = history(5, 4, 3, 2, 1);
        ClientChatChannelViews.holdPosition(page, frameOver(grown, -1));
        assertEquals("resting on the newest line, nothing is held",
                0.0D,
                ClientChatChannelViews.getScroll(page, grown.size(), 3.0D),
                0.0001D);
    }

    @Test
    public void anUnreadDividerOpeningARowDoesNotMoveThePage() {
        ConversationPage page = ConversationPage.of(ChatChannel.OOC);
        List<ChatLine> lines = history(10, 9, 8, 7, 6, 5, 4, 3, 2, 1);
        scroll(page, 5, lines.size(), 3.0D);
        ClientChatChannelViews.holdPosition(page, frameOver(lines, -1));
        assertEquals(5.0D,
                ClientChatChannelViews.getScroll(page, lines.size(), 3.0D),
                0.0001D);
        ClientChatChannelViews.holdPosition(page, frameOver(lines, 1));
        assertEquals(6.0D,
                ClientChatChannelViews.getScroll(page, lines.size() + 1,
                        3.0D),
                0.0001D);
    }

    @Test
    public void anUnreadDividerMovingAwayLeavesThePageWhereItWas() {
        ConversationPage page = ConversationPage.of(ChatChannel.OOC);
        List<ChatLine> lines = history(10, 9, 8, 7, 6, 5, 4, 3, 2, 1);
        ChatFrame frame = frameOver(lines, 2);
        ClientChatChannelViews.scrollTo(page, 3.5D, lines.size() + 1, 3.0D);
        ClientChatChannelViews.holdPosition(page, frame);
        double before = frame.rows.top(LostTalesChatOverlayRenderer
                .rowOfLine(3, 2)) - frame.rows.offsetOf(3.5D);
        assertEquals((2 * ChatStackRows.SPACER_HEIGHT
                        + ChatStackRows.LINE_HEIGHT) / 2.0D, before, 1.0E-9D);

        List<ChatLine> grown = history(11, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1);
        ChatFrame after = frameOver(grown, 0);
        ClientChatChannelViews.holdPosition(page, after);
        double scroll = ClientChatChannelViews.getScroll(page,
                grown.size() + 1, 3.0D);
        after.resolveRows();
        assertEquals(before, after.rows.top(LostTalesChatOverlayRenderer
                .rowOfLine(4, 0)) - after.rows.offsetOf(scroll), 1.0E-9D);
    }

    @Test
    public void reWrappingTheHistoryDoesNotMoveThePage() {
        ConversationPage page = ConversationPage.of(ChatChannel.GLOBAL);
        List<ChatLine> lines = history(10, 9, 8, 7, 6, 5, 4, 3, 2, 1);
        scroll(page, 4, lines.size(), 3.0D);
        ClientChatChannelViews.holdPosition(page, frameOver(lines, -1));
        List<ChatLine> wrapped = history(10, 10, 9, 9, 8, 8, 7, 7, 6, 5, 4,
                3, 2, 1);
        ClientChatChannelViews.holdPosition(page, frameOver(wrapped, -1));
        assertEquals("the held line is at index 8 now", 8.0D,
                ClientChatChannelViews.getScroll(page, wrapped.size(), 3.0D),
                0.0001D);
    }

    @Test
    public void aTallerWindowLowersTheCeilingWithoutAJitter() {
        ConversationPage page = ConversationPage.of(ChatChannel.GLOBAL);
        List<ChatLine> lines = history(10, 9, 8, 7, 6, 5, 4, 3, 2, 1);
        ChatFrame frame = frameOver(lines, -1);
        frame.room = 3 * LostTalesChatOverlayRenderer.LINE_HEIGHT;
        scroll(page, 7, lines.size(), 3.0D);
        ClientChatChannelViews.holdPosition(page, frame);
        assertEquals(7.0D,
                ClientChatChannelViews.getScroll(page, lines.size(), 3.0D),
                0.0001D);
        frame.room = 5 * LostTalesChatOverlayRenderer.LINE_HEIGHT;
        ClientChatChannelViews.holdPosition(page, frame);
        assertEquals(5.0D,
                ClientChatChannelViews.getScroll(page, lines.size(), 5.0D),
                0.0001D);
        ClientChatChannelViews.holdPosition(page, frame);
        assertEquals(5.0D,
                ClientChatChannelViews.getScroll(page, lines.size(), 5.0D),
                0.0001D);
        ClientChatChannelViews.holdPosition(page, frame);
        assertEquals(5.0D,
                ClientChatChannelViews.getScroll(page, lines.size(), 5.0D),
                0.0001D);
    }

    @Test
    public void scrollingAgainTakesAFreshHold() {
        ConversationPage page = ConversationPage.of(ChatChannel.GLOBAL);
        List<ChatLine> lines = history(10, 9, 8, 7, 6, 5, 4, 3, 2, 1);
        scroll(page, 4, lines.size(), 3.0D);
        ClientChatChannelViews.holdPosition(page, frameOver(lines, -1));
        scroll(page, 2, lines.size(), 3.0D);
        ClientChatChannelViews.holdPosition(page, frameOver(lines, -1));
        assertEquals(6.0D,
                ClientChatChannelViews.getScroll(page, lines.size(), 3.0D),
                0.0001D);
    }

    @Test
    public void messagesArrivingWhileScrolledBackAreCounted() {
        ConversationPage page = ConversationPage.of(ChatChannel.GLOBAL);
        List<ChatLine> lines = history(10, 9, 8, 7, 6, 5, 4, 3, 2, 1);
        assertEquals(0, ClientChatChannelViews.waitingBelow(page));

        ClientChatChannelViews.record(11, page, page, false, ChatMessageIds.NONE, System.currentTimeMillis(), false);
        assertEquals(0, ClientChatChannelViews.waitingBelow(page));

        scroll(page, 4, lines.size(), 3.0D);
        ClientChatChannelViews.record(12, page, page, false, ChatMessageIds.NONE, System.currentTimeMillis(), false);
        ClientChatChannelViews.record(13, page, page, false, ChatMessageIds.NONE, System.currentTimeMillis(), false);
        assertEquals("two arrived behind the page being read",
                2, ClientChatChannelViews.waitingBelow(page));
        assertNotNull(ClientChatChannelViews.unreadDividerLine(page));
        assertEquals(12,
                ClientChatChannelViews.unreadDividerLine(page).intValue());

        ClientChatChannelViews.scrollHome(page);
        assertEquals(0, ClientChatChannelViews.waitingBelow(page));
    }

    @Test
    public void scrollingBackDownClearsWhatWasWaiting() {
        ConversationPage page = ConversationPage.of(ChatChannel.GLOBAL);
        List<ChatLine> lines = history(10, 9, 8, 7, 6, 5, 4, 3, 2, 1);
        scroll(page, 4, lines.size(), 3.0D);
        ClientChatChannelViews.record(11, page, page, false, ChatMessageIds.NONE, System.currentTimeMillis(), false);
        assertEquals(1, ClientChatChannelViews.waitingBelow(page));
        scroll(page, -100, lines.size(), 3.0D);
        ClientChatChannelViews.holdPosition(page, frameOver(lines, -1));
        assertEquals(0, ClientChatChannelViews.waitingBelow(page));
    }

    @Test
    public void aHeldMessageTrimmedAwayLeavesTheViewWhereItIs() {
        ConversationPage page = ConversationPage.of(ChatChannel.GLOBAL);
        List<ChatLine> lines = history(10, 9, 8, 7, 6, 5, 4, 3, 2, 1);
        scroll(page, 8, lines.size(), 3.0D);
        ClientChatChannelViews.holdPosition(page, frameOver(lines, -1));
        List<ChatLine> trimmed = history(10, 9, 8, 7, 6, 5);
        ClientChatChannelViews.holdPosition(page, frameOver(trimmed, -1));
        assertEquals(3.0D,
                ClientChatChannelViews.getScroll(page, trimmed.size(), 3.0D),
                0.0001D);
    }

    private static void scroll(ConversationPage page, int lines, int totalLines, double roomLines) {
        double current = ClientChatChannelViews.getScroll(page, totalLines, roomLines);
        ClientChatChannelViews.scrollTo(page, current + lines, totalLines, roomLines);
    }
}
