package com.ninuna.losttales.gui.style;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class LostTalesUiCaretTest {
    private static final long MILLIS = 1000000L;

    @Test
    public void itIsLitThenOutForAsLong() {
        long start = 5000L * MILLIS;
        assertTrue(LostTalesUiCaret.isLit(start, start));
        assertTrue(LostTalesUiCaret.isLit(start,
                start + (LostTalesUiCaret.LIT_MILLIS - 1) * MILLIS));
        assertFalse(LostTalesUiCaret.isLit(start,
                start + LostTalesUiCaret.LIT_MILLIS * MILLIS));
        assertFalse(LostTalesUiCaret.isLit(start,
                start + (2 * LostTalesUiCaret.LIT_MILLIS - 1) * MILLIS));
        assertTrue(LostTalesUiCaret.isLit(start,
                start + 2 * LostTalesUiCaret.LIT_MILLIS * MILLIS));
    }

    @Test
    public void aKeyLightsItAtOnce() {
        long now = 9000L * MILLIS;
        assertFalse(LostTalesUiCaret.isLit(now - 700L * MILLIS, now));
        assertTrue(LostTalesUiCaret.isLit(now, now));
        assertTrue(LostTalesUiCaret.isLit(now, now - MILLIS));
    }

    @Test
    public void itIsTheChatBarsCaret() {
        assertEquals(1, LostTalesUiCaret.WIDTH);
        assertEquals(10, LostTalesUiCaret.HEIGHT);
        assertEquals(530L, LostTalesUiCaret.LIT_MILLIS);
        assertEquals(4, LostTalesUiCaret.topFor(5));
    }
}
