package com.ninuna.losttales.fellowship.model;

import com.ninuna.losttales.gui.style.LostTalesColors;
import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public final class FellowshipColorTest {

    @Test
    public void theEightColoursAreEightColours() {
        Set<Integer> drawn = new HashSet<Integer>();
        for (FellowshipColor color : FellowshipColor.values()) {
            assertTrue(color.getId() + " has a colour of its own",
                    drawn.add(Integer.valueOf(color.getRgb())));
        }
        assertEquals(FellowshipColor.values().length, drawn.size());
    }

    @Test
    public void everyColourComesFromThePalette() {
        assertEquals(LostTalesColors.rgb(LostTalesColors.MEADOW_GREEN),
                FellowshipColor.GREEN.getRgb());
        assertEquals(LostTalesColors.rgb(LostTalesColors.HONEY),
                FellowshipColor.YELLOW.getRgb());
        assertEquals(LostTalesColors.rgb(LostTalesColors.ORCHID),
                FellowshipColor.PURPLE.getRgb());
        assertEquals(LostTalesColors.rgb(LostTalesColors.SEAFOAM),
                FellowshipColor.BLUE.getRgb());
        assertEquals(LostTalesColors.rgb(LostTalesColors.APRICOT),
                FellowshipColor.ORANGE.getRgb());
        assertEquals(LostTalesColors.rgb(LostTalesColors.SALMON),
                FellowshipColor.RED.getRgb());
        assertEquals(LostTalesColors.rgb(LostTalesColors.TEAL),
                FellowshipColor.TEAL.getRgb());
        assertEquals(LostTalesColors.rgb(LostTalesColors.ROSE_BEIGE),
                FellowshipColor.ROSE.getRgb());
    }

    @Test
    public void theNetworkIdsRunFromZeroToSeven() {
        for (FellowshipColor color : FellowshipColor.values()) {
            assertEquals(color.ordinal(), color.getNetworkId());
        }
    }

    @Test
    public void theTintIsTheColour() {
        for (FellowshipColor color : FellowshipColor.values()) {
            assertEquals(color.getRgb(), Integer.parseInt(
                    color.getTint().substring(1), 16));
        }
    }

    @Test
    public void aColourCarriesNoAlphaOfItsOwn() {
        for (FellowshipColor color : FellowshipColor.values()) {
            assertEquals(color.getId() + " is three bytes",
                    color.getRgb() & 0xFFFFFF, color.getRgb());
        }
    }

    @Test
    public void theWireAndConfigNamesAreUnchanged() {
        for (FellowshipColor color : FellowshipColor.values()) {
            assertEquals(color, FellowshipColor.fromNetworkId(color.getNetworkId()));
            assertEquals(color, FellowshipColor.fromId(color.getId()));
        }
    }
}
