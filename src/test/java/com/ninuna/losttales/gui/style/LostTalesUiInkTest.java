package com.ninuna.losttales.gui.style;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

public final class LostTalesUiInkTest {

    @Test
    public void anEvenRemainderStandsInTheMiddle() {
        assertEquals(2, LostTalesUiInk.centredStart(11, 7));
        assertEquals(0, LostTalesUiInk.centredStart(8, 8));
    }

    @Test
    public void anOddRemainderStandsThePixelUpOrLeft() {
        assertEquals(2, LostTalesUiInk.centredStart(12, 7));
        assertEquals(0, LostTalesUiInk.centredStart(8, 7));
    }

    @Test
    public void inkWiderThanItsBoxKeepsTheSameSide() {
        assertEquals(-1, LostTalesUiInk.centredStart(8, 10));
        assertEquals(-2, LostTalesUiInk.centredStart(8, 11));
    }

    @Test
    public void aScaledSpaceKeepsTheSameSideOnTheDisplaysGrid() {
        assertEquals(0.5F, LostTalesUiInk.centredStart(5.0F, 3.5F, 2.0F),
                0.0001F);
        assertEquals(1.0F, LostTalesUiInk.centredStart(5.0F, 3.0F, 2.0F),
                0.0001F);
    }

    @Test
    public void theDiamondIsSevenRowsFiveWide() {
        int[] widths = new int[LostTalesUiInk.DIAMOND_HEIGHT];
        int widest = 0;
        for (int row = 0; row < LostTalesUiInk.DIAMOND_HEIGHT; row++) {
            widths[row] = LostTalesUiInk.diamondReach(row) * 2 + 1;
            widest = Math.max(widest, widths[row]);
        }
        assertArrayEquals(new int[] {1, 3, 5, 5, 5, 3, 1}, widths);
        assertEquals(LostTalesUiInk.DIAMOND_WIDTH, widest);
        assertEquals(-1, LostTalesUiInk.diamondReach(-1));
        assertEquals(-1, LostTalesUiInk.diamondReach(
                LostTalesUiInk.DIAMOND_HEIGHT));
    }

    @Test
    public void theDiamondsMiddleRowIsItsMiddle() {
        assertEquals(3, LostTalesUiInk.DIAMOND_HEIGHT / 2);
        assertEquals(LostTalesUiInk.diamondReach(0),
                LostTalesUiInk.diamondReach(LostTalesUiInk.DIAMOND_HEIGHT - 1));
        assertEquals(LostTalesUiInk.diamondReach(1),
                LostTalesUiInk.diamondReach(LostTalesUiInk.DIAMOND_HEIGHT - 2));
    }
}
