package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.TabRow;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public final class ChatTabReorderTest {

    private static final int[] REST = {100, 131, 162};
    private static final int[] WIDTHS = {30, 30, 30};
    private static final int GAP = 1;

    private static int slot(int left, int current,
                            TabRow.ReorderLatch latch) {
        return TabRow.reorderSlot(left, current, REST, WIDTHS,
                GAP, latch);
    }

    @Test
    public void aThirdOfTheWayOntoTheNeighbourTakesItsPlace() {
        assertEquals(0, slot(111, 0, new TabRow.ReorderLatch()));
        assertEquals(1, slot(112, 0, new TabRow.ReorderLatch()));
        assertEquals(1, slot(119, 1, new TabRow.ReorderLatch()));
        assertEquals(0, slot(118, 1, new TabRow.ReorderLatch()));
    }

    @Test
    public void aFreshSwapHoldsUntilARealRetreat() {
        TabRow.ReorderLatch latch =
                new TabRow.ReorderLatch();
        assertEquals(1, slot(112, 0, latch));
        assertEquals(1, slot(112, 1, latch));
        assertEquals(1, slot(109, 1, latch));
        assertEquals(0, slot(107, 1, latch));
    }

    @Test
    public void slidingOnPastTheFarLineDoesNotFlapAroundIt() {
        TabRow.ReorderLatch latch =
                new TabRow.ReorderLatch();
        assertEquals(1, slot(112, 0, latch));
        assertEquals(1, slot(121, 1, latch));
        assertEquals(1, slot(118, 1, latch));
        assertEquals(1, slot(122, 1, latch));
        assertEquals(1, slot(123, 1, latch));
        assertEquals(1, slot(119, 1, latch));
        assertEquals(0, slot(118, 1, latch));
    }

    @Test
    public void aFastDragCrossesSeveralBoundariesAtOnce() {
        assertEquals(2, slot(170, 0, new TabRow.ReorderLatch()));
        assertEquals(0, slot(101, 2, new TabRow.ReorderLatch()));
    }

    @Test
    public void aLeftwardSwapDoesNotBounceBackEither() {
        TabRow.ReorderLatch latch =
                new TabRow.ReorderLatch();
        // Between the two lines of the middle boundary (150 and 143), the left swap must stand.
        assertEquals(1, slot(147, 2, latch));
        assertEquals(1, slot(147, 1, latch));
        assertEquals(1, slot(143, 1, latch));
        assertEquals(1, slot(139, 1, latch));
        assertEquals(2, slot(143, 1, latch));
    }

    @Test
    public void aSlowJitteringSweepNeverRocksBack() {
        TabRow.ReorderLatch latch =
                new TabRow.ReorderLatch();
        int current = 0;
        for (int left = 100; left <= 190; left++) {
            int forward = slot(left, current, latch);
            assertTrue("rocked back at " + left, forward >= current);
            current = forward;
            assertEquals("trembled at " + left, current,
                    slot(left - 2, current, latch));
        }
        assertEquals(3, current);
        for (int left = 190; left >= 100; left--) {
            int back = slot(left, current, latch);
            assertTrue("rocked forward at " + left, back <= current);
            current = back;
            assertEquals("trembled at " + left, current,
                    slot(left + 2, current, latch));
        }
        assertEquals(0, current);
    }

    @Test
    public void aRowWithNothingElseHasOnePlace() {
        assertEquals(0, TabRow.reorderSlot(500, 0, new int[0],
                new int[0], GAP, new TabRow.ReorderLatch()));
    }
}
