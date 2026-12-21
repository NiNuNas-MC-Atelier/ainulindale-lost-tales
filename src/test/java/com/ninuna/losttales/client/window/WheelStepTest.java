package com.ninuna.losttales.client.window;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public final class WheelStepTest {

    @Test
    public void aTurnIsTwoLinesAndOneWithShift() {
        assertEquals(2, WheelStep.lines(120, false));
        assertEquals(-2, WheelStep.lines(-120, false));
        assertEquals(1, WheelStep.lines(120, true));
        assertEquals(-1, WheelStep.lines(-3, true));
        assertEquals(0, WheelStep.lines(0, false));
    }

    @Test
    public void eachThingMovesInItsOwnUnit() {
        assertEquals(2 * WindowStyle.LINE_HEIGHT, WheelStep.pixels(
                WheelStep.lines(120, false), WindowStyle.LINE_HEIGHT));
        assertEquals(-WindowStyle.LINE_HEIGHT, WheelStep.pixels(
                WheelStep.lines(-120, true), WindowStyle.LINE_HEIGHT));
        assertEquals(2, WheelStep.menuRows(WheelStep.lines(120, false)));
        assertEquals(1, WheelStep.menuRows(WheelStep.lines(120, true)));
        assertEquals(22, WheelStep.pixels(WheelStep.lines(120, false), 11));
        assertEquals(11, WheelStep.pixels(WheelStep.lines(120, true), 11));
    }
}
