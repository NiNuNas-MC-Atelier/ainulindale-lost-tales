package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.TabRow;
import com.ninuna.losttales.client.window.WindowGestures;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class ChatTabDragGeometryTest {

    @Test
    public void comingBackIsAShorterReachThanLeaving() {
        assertTrue(WindowGestures.RETURN_DISTANCE
                < WindowGestures.DETACH_DISTANCE);
        assertTrue(WindowGestures.DOCK_BAND_SLACK
                < WindowGestures.RETURN_DISTANCE);
    }

    @Test
    public void theBandBetweenLeavingAndReturningOutlastsAHandTremor() {
        assertTrue(WindowGestures.DETACH_DISTANCE
                - WindowGestures.RETURN_DISTANCE
                > WindowGestures.DRAG_THRESHOLD);
    }

    @Test
    public void leavingTakesLessThanARow() {
        assertTrue(WindowGestures.DETACH_DISTANCE
                < TabRow.ROW_HEIGHT);
    }

    @Test
    public void escapeDistanceIsTheSameInEveryDirection() {
        int reach = WindowGestures.DETACH_DISTANCE;
        assertTrue(WindowGestures.pulledBeyond(reach, 0, reach));
        assertTrue(WindowGestures.pulledBeyond(0, reach, reach));
        assertFalse(WindowGestures.pulledBeyond(reach - 1, 0, reach));
        assertFalse(WindowGestures.pulledBeyond(0, reach - 1, reach));
        int corner = (int)Math.ceil(reach / Math.sqrt(2.0D));
        assertTrue(WindowGestures.pulledBeyond(corner, corner, reach));
        assertFalse(WindowGestures.pulledBeyond(corner - 2, corner - 2,
                reach));
        assertFalse(WindowGestures.pulledBeyond(0, 0, reach));
    }

    @Test
    public void aTabRunBeginsPastTheSearchControl() {
        assertTrue(TabRow.tabRunLeftInset() > 0);
    }
}
