package com.ninuna.losttales.gui.style;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public final class LostTalesColorsTest {

    @Test
    public void aShadeLighterIsTheNextStepUpItsOwnRamp() {
        assertEquals("SALMON", LostTalesColors.lighterStep("ORCHID"));
        assertEquals("ORCHID", LostTalesColors.lighterStep("mulberry"));
        assertEquals("PLUM_DARK", LostTalesColors.lighterStep("PLUM_BLACK"));
        assertEquals("HONEY", LostTalesColors.lighterStep(" apricot "));
        assertEquals("CRIMSON", LostTalesColors.lighterStep("WINE"));
        assertEquals("INDIGO", LostTalesColors.lighterStep("DUSK_VIOLET"));
    }

    @Test
    public void aRampsLightestHasNoneAndNeitherHasANonColour() {
        String[] lightest = {"SEAFOAM", "IVORY", "MEADOW_GREEN", "PARCHMENT",
                "SALMON", "HONEY"};
        for (String name : lightest) {
            assertNull(name, LostTalesColors.lighterStep(name));
        }
        assertNull(LostTalesColors.lighterStep("NOT_A_COLOUR"));
        assertNull(LostTalesColors.lighterStep(null));
    }

    @Test
    public void everyStepIsLighterAndEveryEntryStandsOnARamp() {
        int withoutStep = 0;
        for (String name : LostTalesColors.paletteNames()) {
            String lighter = LostTalesColors.lighterStep(name);
            if (lighter == null) {
                withoutStep++;
                continue;
            }
            assertTrue(name + " -> " + lighter,
                    luminance(LostTalesColors.paletteColor(lighter, 0))
                            > luminance(LostTalesColors.paletteColor(name, 0)));
        }
        assertEquals(6, withoutStep);
    }

    @Test
    public void aColourOffThePaletteIsItsNearestEntry() {
        assertEquals("HONEY", LostTalesColors.nearestName(
                LostTalesColors.rgb(LostTalesColors.HONEY)));
        assertEquals("APRICOT", LostTalesColors.nearestName(0xD8B36A));
        assertEquals("PLUM_BLACK", LostTalesColors.nearestName(0x000000));
    }

    @Test
    public void theDarkestShadeKeepsClearOfTheColourAndTheSurface() {
        int plumBlack = LostTalesColors.rgb(LostTalesColors.PLUM_BLACK);
        assertEquals(LostTalesColors.rgb(LostTalesColors.HARBOR_BLUE),
                LostTalesColors.darkestShade(LostTalesColors.rgb(LostTalesColors.FERN_GREEN),
                        plumBlack));
        assertEquals(LostTalesColors.rgb(LostTalesColors.WINE),
                LostTalesColors.darkestShade(LostTalesColors.rgb(LostTalesColors.CRIMSON),
                        plumBlack));
        assertEquals(LostTalesColors.rgb(LostTalesColors.PLUM_DARK),
                LostTalesColors.darkestShade(LostTalesColors.rgb(LostTalesColors.IVORY),
                        plumBlack));
        assertEquals(LostTalesColors.rgb(LostTalesColors.SEA_GREEN),
                LostTalesColors.darkestShade(LostTalesColors.rgb(LostTalesColors.HARBOR_BLUE),
                        plumBlack));
        assertEquals(LostTalesColors.rgb(LostTalesColors.SEA_GREEN),
                LostTalesColors.darkestShade(LostTalesColors.rgb(LostTalesColors.MEADOW_GREEN),
                        LostTalesColors.rgb(LostTalesColors.HARBOR_BLUE)));
    }

    @Test
    public void thePaletteIsReadByNameNeverInherited() {
        assertTrue(Modifier.isFinal(LostTalesColors.class.getModifiers()));
        for (Constructor<?> constructor
                : LostTalesColors.class.getDeclaredConstructors()) {
            assertTrue(Modifier.isPrivate(constructor.getModifiers()));
        }
    }

    private static double luminance(int color) {
        return 0.2126D * ((color >> 16) & 0xFF)
                + 0.7152D * ((color >> 8) & 0xFF)
                + 0.0722D * (color & 0xFF);
    }
}
