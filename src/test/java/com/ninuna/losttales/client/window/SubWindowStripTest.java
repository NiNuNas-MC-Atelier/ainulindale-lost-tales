package com.ninuna.losttales.client.window;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public final class SubWindowStripTest {

    private static final String LONG_NAME =
            "A name far too long for the narrowest strip there is";

    @Test
    public void theStripKeepsItsWholeName() {
        SubWindowStrip strip = SubWindowStrip.layOut(0,
                SubWindowStrip.minWidth(), 0, LONG_NAME, true);
        assertEquals(LONG_NAME, strip.label);
    }

    @Test
    public void theNameKeepsTheRoomItsControlsLeave() {
        int least = SubWindowStrip.minWidth();
        SubWindowStrip narrowest = SubWindowStrip.layOut(0, least, 0,
                LONG_NAME, true);
        SubWindowStrip wider = SubWindowStrip.layOut(0, least + 40, 0,
                LONG_NAME, true);
        assertEquals(40, wider.labelRoom - narrowest.labelRoom);
        SubWindowStrip bare = SubWindowStrip.layOut(0, least, 0, LONG_NAME,
                false);
        assertEquals(narrowest.textX - (TabIcons.SLOT + TabIcons.GAP),
                bare.textX);
        assertEquals(narrowest.labelRoom + TabIcons.SLOT + TabIcons.GAP,
                bare.labelRoom);
    }

    @Test
    public void aStripTooNarrowForAnyNameLeavesItNoRoom() {
        SubWindowStrip strip = SubWindowStrip.layOut(0, 10, 0, LONG_NAME,
                true);
        assertEquals(0, strip.labelRoom);
        assertEquals("", SubWindowStrip.layOut(0, 100, 0, null, true).label);
    }
}
