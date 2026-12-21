package com.ninuna.losttales.client.chat;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

public final class ChatFeedCatchUpTest {

    private static final int FADE = ChatFeedPlacement.fadeTicks();

    @Test
    public void aRunBreaksWhereAWholeFadeLiesBetweenTwoArrivals() {
        boolean[] grouped = {true, true, false};
        int[] arrivals = {1000, 990, 990 - FADE};
        assertArrayEquals(new boolean[] {true, false, false},
                ChatWindowLines.heldToArrivals(grouped, arrivals));
    }

    @Test
    public void runsWithinTheFadeAreKept() {
        boolean[] grouped = {true, false, true, false};
        int[] arrivals = {500, 480, 470, 300};
        assertArrayEquals(grouped,
                ChatWindowLines.heldToArrivals(grouped, arrivals));
        assertEquals(0, ChatWindowLines.heldToArrivals(null, null).length);
        assertArrayEquals(new boolean[] {true},
                ChatWindowLines.heldToArrivals(new boolean[] {true},
                        new int[0]));
    }

    @Test
    public void theHatchKeepsTheGapTwoGroupsStandApartBy() {
        assertEquals(-40.0F - ChatStackRows.SPACER_HEIGHT,
                LostTalesChatOverlayRenderer.hatchBottom(0.0F, 40.0F), 0.0F);
        assertEquals(-40.0F - ChatStackRows.SPACER_HEIGHT + 6.0F,
                LostTalesChatOverlayRenderer.hatchBottom(6.0F, 40.0F), 0.0F);
        assertEquals(0.0F,
                LostTalesChatOverlayRenderer.hatchBottom(50.0F, 0.0F), 0.0F);
    }
}
