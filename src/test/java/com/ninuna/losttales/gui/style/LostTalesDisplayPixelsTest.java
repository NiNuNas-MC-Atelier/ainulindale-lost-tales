package com.ninuna.losttales.gui.style;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public final class LostTalesDisplayPixelsTest {

    private static final float EPSILON = 0.0001F;

    private static final float TIE = (float)LostTalesDisplayPixels.TIE_BREAK;

    @Test
    public void aPointMovesToTheNearestDisplayPixel() {
        assertEquals((0.4F + TIE) / 3.0F,
                LostTalesDisplayPixels.snapDelta(10.2F, 1.0F, 0.0F, 3),
                EPSILON);
        assertEquals((-0.3F + TIE) / 3.0F,
                LostTalesDisplayPixels.snapDelta(10.1F, 1.0F, 0.0F, 3),
                EPSILON);
        assertEquals(TIE / 3.0F,
                LostTalesDisplayPixels.snapDelta(10.0F, 1.0F, 0.0F, 3),
                EPSILON);
    }

    @Test
    public void noTexelEdgeFallsOnAPixelsMiddle() {
        for (float at = 0.0F; at < 2.0F; at += 0.05F) {
            float head = at + LostTalesDisplayPixels.snapDelta(at, 1.0F,
                    0.0F, 3);
            for (int edge = 0; edge <= 8; edge++) {
                double display = (head - 2.0F) * 3.0D + edge * 7.5D;
                double fraction = display - Math.floor(display);
                assertTrue("at " + at + ", edge " + edge,
                        Math.abs(fraction - 0.5D) > 0.01D);
            }
        }
    }

    @Test
    public void theMatrixIsReadIntoIt() {
        assertEquals(0.5F + TIE,
                LostTalesDisplayPixels.snapDelta(3.0F, 0.5F, 0.25F, 2),
                EPSILON);
        assertEquals(0.0F,
                LostTalesDisplayPixels.snapDelta(3.0F, 0.0F, 0.25F, 2),
                EPSILON);
    }
}
