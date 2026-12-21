package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.Window;
import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class ChatWindowFrameToolbarTest {
    private static final int REACT =
            LostTalesChatOverlayRenderer.TOOLBAR_REACT;
    private static final int REPLY =
            LostTalesChatOverlayRenderer.TOOLBAR_REPLY;
    private static final int LINK = LostTalesChatOverlayRenderer.TOOLBAR_LINK;
    private static final int MORE = LostTalesChatOverlayRenderer.TOOLBAR_MORE;
    private static final int FORWARD =
            LostTalesChatOverlayRenderer.TOOLBAR_FORWARD;

    @After
    public void cleanUp() {
        ChatFrame.clear();
    }

    @Test
    public void eachControlAnswersAcrossItsSquare() {
        ChatFrame frame = ChatFrame.of(new Window("w9"));
        frame.drawn = true;
        assertEquals(88, LostTalesChatOverlayRenderer.toolbarWidth());
        assertEquals(18, LostTalesChatOverlayRenderer.TOOLBAR_HEIGHT);
        frame.toolbarLeft = 100.0F;
        frame.toolbarTop = 20.0F;
        frame.toolbarRight = 144.0F;
        frame.toolbarBottom = 29.0F;
        frame.toolbarCellsLeft = 101.0F;
        frame.toolbarCellWidth = 7.0F;
        frame.toolbarKinds = LostTalesChatOverlayRenderer.TOOLBAR_KINDS;
        frame.toolbarWhy = new String[] {"", "", "", "",
                "Only on this computer", ""};
        assertEquals(REACT, frame.toolbarKindAt(100.0D, 25.0D));
        assertEquals(REACT, frame.toolbarKindAt(107.9D, 25.0D));
        assertEquals(REPLY, frame.toolbarKindAt(108.0D, 25.0D));
        assertEquals(FORWARD, frame.toolbarKindAt(115.0D, 25.0D));
        assertEquals(LINK, frame.toolbarKindAt(135.5D, 25.0D));
        assertEquals(MORE, frame.toolbarKindAt(136.0D, 25.0D));
        assertEquals(MORE, frame.toolbarKindAt(143.5D, 25.0D));
        assertEquals(136.0F, frame.toolbarCellLeft(MORE), 0.0F);
        assertEquals(101.0F, frame.toolbarCellLeft(REACT), 0.0F);
        assertEquals(-1, frame.toolbarKindAt(144.0D, 25.0D));
        assertEquals(-1, frame.toolbarKindAt(120.0D, 29.0D));
        assertEquals("Only on this computer", frame.toolbarWhy(LINK));
        assertEquals("", frame.toolbarWhy(REACT));
    }

    @Test
    public void theToolbarWaitsForTheHistoryAndThePointerToRest() {
        ChatFrame frame = ChatFrame.of(new Window("w3"));
        long second = 1000000000L;
        assertEquals(0.0F, frame.toolbarShare(7, true, second), 0.0F);
        assertEquals(0.0F, frame.toolbarShare(7, false, second + 1000000L), 0.0F);
        assertEquals(0.0F, frame.toolbarShare(7, false, second + 50000000L), 0.0F);
        assertEquals(0.0F, frame.toolbarShare(8, false, second + 100000000L), 0.0F);
        assertEquals(0.0F, frame.toolbarShare(8, false, second + 200000000L), 0.0F);
        float share = frame.toolbarShare(8, false, second + 400000000L);
        assertTrue(share >= 0.0F);
        assertTrue(frame.toolbarShare(9, false, second + 900000000L) > 0.0F);
    }

    @Test
    public void onlyTheControlThePointerIsOnLights() {
        ChatFrame first = ChatFrame.of(new Window("w1"));
        ChatFrame second = ChatFrame.of(new Window("w2"));
        ChatFrame.noteHoveredControls(first, REPLY, second);
        assertEquals(REPLY, first.hoveredToolbarKind);
        assertFalse(first.jumpHovered);
        assertEquals(-1, second.hoveredToolbarKind);
        assertTrue(second.jumpHovered);
        ChatFrame.noteHoveredControls(null, -1, null);
        assertEquals(-1, first.hoveredToolbarKind);
        assertFalse(second.jumpHovered);
    }
}
