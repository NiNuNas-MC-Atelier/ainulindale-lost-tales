package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatChannel;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

// The unread divider takes its own row. Rendering and the scroll range both read this, so they must
// agree or the oldest message ends up under the tab strip.
public final class ChatStackRowsTest {

    @Before
    public void reset() {
        ClientChatChannelViews.clear();
    }

    @After
    public void cleanUp() {
        ClientChatChannelViews.clear();
    }

    @Test
    public void withoutADividerRowsAreLines() {
        for (int index = 0; index < 5; index++) {
            assertEquals(index,
                    LostTalesChatOverlayRenderer.rowOfLine(index, -1));
            assertEquals(index,
                    LostTalesChatOverlayRenderer.lineOfRow(index, -1));
        }
    }

    @Test
    public void linesOlderThanTheDividerStandARowHigher() {
        int divider = 2;
        assertEquals(0, LostTalesChatOverlayRenderer.rowOfLine(0, divider));
        assertEquals(1, LostTalesChatOverlayRenderer.rowOfLine(1, divider));
        assertEquals(2, LostTalesChatOverlayRenderer.rowOfLine(2, divider));
        assertEquals(4, LostTalesChatOverlayRenderer.rowOfLine(3, divider));
        assertEquals(5, LostTalesChatOverlayRenderer.rowOfLine(4, divider));
    }


    @Test
    public void rowsMapBackToTheLineThatDrawsThem() {
        int divider = 2;
        for (int line = 0; line < 6; line++) {
            int row = LostTalesChatOverlayRenderer.rowOfLine(line, divider);
            assertEquals(line,
                    LostTalesChatOverlayRenderer.lineOfRow(row, divider));
        }
        assertEquals(divider,
                LostTalesChatOverlayRenderer.lineOfRow(divider + 1,
                        divider));
    }

    @Test
    public void rowsAreMonotonicSoTheStackNeverOverlaps() {
        int divider = 3;
        int previous = -1;
        for (int line = 0; line < 10; line++) {
            int row = LostTalesChatOverlayRenderer.rowOfLine(line, divider);
            assertEquals("rows must climb with the line index", true,
                    row > previous);
            previous = row;
        }
    }

    @Test
    public void theScrollCeilingReachesTheDividersRow() {
        ConversationPage page = ConversationPage.of(ChatChannel.OOC);
        int lines = 30;
        int rows = lines + 1;
        double room = 10.0D;
        scroll(page, 1000, rows, room);
        double ceiling = ClientChatChannelViews.getScroll(page, rows, room);
        int topRow = LostTalesChatOverlayRenderer.rowOfLine(lines - 1, 0);
        assertEquals(rows - room, ceiling, 0.0001D);
        assertTrue("the oldest message must be reachable",
                ceiling + room - 1 >= topRow);
        double lineCeiling = ClientChatChannelViews.getScroll(page, lines,
                room);
        assertTrue(lineCeiling + room - 1 < topRow);
    }

    private static void scroll(ConversationPage page, int lines, int totalLines, double roomLines) {
        double current = ClientChatChannelViews.getScroll(page, totalLines, roomLines);
        ClientChatChannelViews.scrollTo(page, current + lines, totalLines, roomLines);
    }
}
