package com.ninuna.losttales.client.chat;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class ChatFeedPlacementTest {
    @Test
    public void theFeedStaysWholeOnScreen() {
        assertEquals(300.0D, ChatFeedPlacement.keepOnScreen(400.0D, 60,
                300), 0.0001D);
        assertEquals(60.0D, ChatFeedPlacement.keepOnScreen(20.0D, 60,
                300), 0.0001D);
    }

    @Test
    public void theRowsOverTheHotbarReachAsForgeCountedThem() {
        assertEquals("hearts and food", 39,
                ChatFeedPlacement.hudRise(49, true, true));
        assertEquals("armour over the hearts", 49,
                ChatFeedPlacement.hudRise(59, true, true));
        assertEquals("no row, the experience bar", 29,
                ChatFeedPlacement.hudRise(39, true, true));
        assertEquals("creative: the hotbar alone", 22,
                ChatFeedPlacement.hudRise(39, false, false));
    }
}
