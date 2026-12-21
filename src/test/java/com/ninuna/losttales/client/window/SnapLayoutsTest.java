package com.ninuna.losttales.client.window;

import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

// Without Minecraft the narrowest window is 166 by 88. A window keeps two pixels inside its part, a
// panel four. Motion is off, so transitions land at once.
public final class SnapLayoutsTest {
    private static final double EPSILON = 1.0E-9D;
    private boolean animations;

    @Before
    public void setUp() {
        this.animations = LostTalesConfig.animations;
        LostTalesConfig.animations = false;
    }

    @After
    public void tearDown() {
        LostTalesConfig.animations = this.animations;
    }

    // No pixel in two zones and none in no zone, at any size, so neighbouring windows meet at one
    // edge.
    @Test
    public void everyLayoutSharesTheScreenOutExactly() {
        int[][] screens = {{960, 540}, {853, 480}, {427, 240}, {1001, 563}};
        List<Window.ScreenFill[]> layouts = SnapLayouts.offered(
                100000, 100000, 0.0D, 0.0D);
        assertEquals(6, layouts.size());
        for (int[] screen : screens) {
            for (Window.ScreenFill[] layout : layouts) {
                int[][] owner = new int[screen[0]][screen[1]];
                for (int index = 0; index < layout.length; index++) {
                    Window.ScreenFill zone = layout[index];
                    for (int x = zone.left(screen[0]);
                            x < zone.left(screen[0]) + zone.width(screen[0]);
                            x++) {
                        for (int y = zone.top(screen[1]);
                                y < zone.top(screen[1])
                                        + zone.height(screen[1]); y++) {
                            assertEquals(0, owner[x][y]);
                            owner[x][y] = index + 1;
                        }
                    }
                }
                for (int x = 0; x < screen[0]; x++) {
                    for (int y = 0; y < screen[1]; y++) {
                        assertTrue(owner[x][y] > 0);
                    }
                }
            }
        }
    }

    @Test
    public void halvesAndQuartersKeepTheirPlaces() {
        assertEquals(426, Window.ScreenFill.LEFT.width(853));
        assertEquals(426, Window.ScreenFill.RIGHT.left(853));
        assertEquals(427, Window.ScreenFill.RIGHT.width(853));
        assertEquals(240, Window.ScreenFill.BOTTOM_LEFT.top(481));
        assertEquals(241, Window.ScreenFill.BOTTOM_LEFT.height(481));
        assertEquals(853, Window.ScreenFill.FULL.width(853));
        assertEquals(Window.ScreenFill.TOP_RIGHT,
                Window.ScreenFill.fromId("top_right"));
        assertEquals(Window.ScreenFill.CENTRE_THIRD,
                Window.ScreenFill.fromId("centre_third"));
    }

    @Test
    public void aSmallerScreenOffersFewerLayouts() {
        assertEquals(6, SnapLayouts.offered(null, 960, 540).size());
        List<Window.ScreenFill[]> small = SnapLayouts.offered(null,
                427, 240);
        assertEquals(3, small.size());
        assertArrayEquals(new Window.ScreenFill[] {
                Window.ScreenFill.LEFT, Window.ScreenFill.RIGHT},
                small.get(0));
        assertEquals(Window.ScreenFill.TOP_RIGHT, small.get(1)[1]);
        assertEquals(4, small.get(2).length);
        List<Window.ScreenFill[]> low = SnapLayouts.offered(null,
                427, 180);
        assertEquals(1, low.size());
    }

    @Test
    public void zonesStandAGapApartInsideTheirSmallScreen() {
        assertBox(0, 0, 17, 20, SnapLayouts.zoneBox(
                Window.ScreenFill.LEFT, 0, 0, 36, 20));
        assertBox(19, 0, 17, 20, SnapLayouts.zoneBox(
                Window.ScreenFill.RIGHT, 0, 0, 36, 20));
        assertBox(19, 0, 17, 9, SnapLayouts.zoneBox(
                Window.ScreenFill.TOP_RIGHT, 0, 0, 36, 20));
        assertBox(19, 11, 17, 9, SnapLayouts.zoneBox(
                Window.ScreenFill.BOTTOM_RIGHT, 0, 0, 36, 20));
        assertBox(0, 0, 8, 20, SnapLayouts.zoneBox(
                Window.ScreenFill.LEFT_QUARTER, 0, 0, 36, 20));
        assertBox(10, 0, 16, 20, SnapLayouts.zoneBox(
                Window.ScreenFill.CENTRE_HALF, 0, 0, 36, 20));
        assertBox(13, 0, 10, 20, SnapLayouts.zoneBox(
                Window.ScreenFill.CENTRE_THIRD, 0, 0, 36, 20));
        assertEquals(27, SnapLayouts.thumbHeight(960, 540));
        assertEquals(SnapLayouts.MIN_THUMB_HEIGHT,
                SnapLayouts.thumbHeight(1000, 200));
    }

    @Test
    public void aPanelAnswersWithTheZoneUnderThePointer() {
        List<Window.ScreenFill[]> layouts = SnapLayouts.offered(null,
                960, 540);
        SnapLayouts.Panel panel = SnapLayouts.lay(
                Collections.<SnapLayouts.Suggestion>emptyList(), layouts,
                6, 100.0D, 2.0D, 960, 540);
        assertEquals(316, SnapLayouts.panelWidth(layouts.size(), 6));
        assertEquals(35, SnapLayouts.panelHeight(layouts.size(), 6,
                SnapLayouts.thumbHeight(960, 540)));
        assertEquals(0, panel.zoneAt(108.0D, 10.0D));
        assertEquals(7, panel.zoneAt(263.0D, 10.0D));
        assertEquals(Window.ScreenFill.LEFT, panel.fillOf(0));
        assertEquals(Window.ScreenFill.TOP_LEFT, panel.fillOf(7));
        assertEquals(-1, panel.zoneAt(127.0D, 10.0D));
        assertEquals(-1, panel.zoneAt(102.0D, 10.0D));
        assertEquals(Window.ScreenFill.NONE, panel.fillOf(-1));
        assertTrue(panel.companionsOf(0).isEmpty());
        assertEquals(160, SnapLayouts.panelWidth(6, 3));
        assertEquals(52, SnapLayouts.panelHeight(6, 3, 20));
    }

    @Test
    public void theZonesWearTheThemesColours() {
        String primary = LostTalesConfig.windowPrimaryColor;
        String secondary = LostTalesConfig.windowSecondaryColor;
        String accent = LostTalesConfig.windowAccentColor;
        try {
            LostTalesConfig.windowPrimaryColor = "plum_black";
            LostTalesConfig.windowSecondaryColor = "slate_blue";
            LostTalesConfig.windowAccentColor = "coral";
            assertEquals(LostTalesColors.rgb(LostTalesColors.SLATE_BLUE),
                    SnapLayouts.zoneRgb(false));
            assertEquals(LostTalesUiInk.blend(
                    LostTalesColors.rgb(LostTalesColors.PLUM_BLACK),
                    LostTalesColors.rgb(LostTalesColors.CORAL), 2.0F / 3.0F),
                    SnapLayouts.zoneRgb(true));
        } finally {
            LostTalesConfig.windowPrimaryColor = primary;
            LostTalesConfig.windowSecondaryColor = secondary;
            LostTalesConfig.windowAccentColor = accent;
        }
    }

    @Test
    public void theArrowsWalkThePanelsZonesByWhereTheyStand() {
        List<Window.ScreenFill[]> layouts = SnapLayouts.offered(null,
                960, 540);
        SnapLayouts.Panel panel = SnapLayouts.lay(
                Collections.<SnapLayouts.Suggestion>emptyList(), layouts,
                3, 0.0D, 0.0D, 960, 540);
        assertEquals(1, panel.step(0, SnapKeys.Direction.RIGHT));
        assertEquals(2, panel.step(1, SnapKeys.Direction.RIGHT));
        assertEquals(0, panel.step(0, SnapKeys.Direction.LEFT));
        assertEquals(0, panel.step(0, SnapKeys.Direction.UP));
        assertEquals(7, panel.step(0, SnapKeys.Direction.DOWN));
        assertEquals(Window.ScreenFill.TOP_LEFT, panel.fillOf(7));
        assertEquals(Window.ScreenFill.BOTTOM_LEFT,
                panel.fillOf(panel.step(7, SnapKeys.Direction.DOWN)));
    }

    @Test
    public void everyZoneKnowsItsLayout() {
        assertArrayEquals(new Window.ScreenFill[] {
                        Window.ScreenFill.LEFT,
                        Window.ScreenFill.RIGHT},
                SnapLayouts.layoutFor(Window.ScreenFill.RIGHT));
        assertEquals(4, SnapLayouts.layoutFor(
                Window.ScreenFill.BOTTOM_LEFT).length);
        assertEquals(Window.ScreenFill.RIGHT_THIRD,
                SnapLayouts.layoutFor(
                        Window.ScreenFill.LEFT_TWO_THIRDS)[1]);
        assertNull(SnapLayouts.layoutFor(Window.ScreenFill.FULL));
        assertNull(SnapLayouts.layoutFor(
                Window.ScreenFill.free(0.2D, 0.0D, 0.7D, 1.0D)));
    }

    @Test
    public void aFreePartStandsWhereTheNamedPartWithItsEdgesDoes() {
        Window.ScreenFill[] named = {Window.ScreenFill.FULL,
                Window.ScreenFill.RIGHT, Window.ScreenFill.TOP_LEFT,
                Window.ScreenFill.CENTRE_THIRD,
                Window.ScreenFill.RIGHT_TWO_THIRDS,
                Window.ScreenFill.RIGHT_QUARTER};
        int[] sizes = {427, 480, 540, 853, 960, 961, 1001};
        for (Window.ScreenFill fill : named) {
            Window.ScreenFill free = Window.ScreenFill.free(
                    fill.leftShare(), fill.topShare(), fill.rightShare(),
                    fill.bottomShare());
            assertTrue(free.isFree());
            for (int size : sizes) {
                assertEquals(fill + " at " + size, fill.left(size),
                        free.left(size));
                assertEquals(fill + " at " + size, fill.width(size),
                        free.width(size));
                assertEquals(fill + " at " + size, fill.top(size),
                        free.top(size));
                assertEquals(fill + " at " + size, fill.height(size),
                        free.height(size));
            }
        }
    }

    @Test
    public void aFreePartIsWrittenAsItsEdges() {
        Window.ScreenFill free = Window.ScreenFill.free(0.625D, 0.0D,
                1.0D, 0.5D);
        assertEquals("free:0.62500,0.00000,1.00000,0.50000", free.id());
        assertEquals(free, Window.ScreenFill.fromId(free.id()));
        assertTrue(Window.ScreenFill.fromId(free.id()) != free);
        assertEquals("left", Window.ScreenFill.LEFT.id());
        assertTrue(Window.ScreenFill.LEFT
                == Window.ScreenFill.fromId("LEFT"));
        assertEquals(Window.ScreenFill.NONE,
                Window.ScreenFill.fromId("free:0.5,0.2"));
        assertEquals(Window.ScreenFill.NONE,
                Window.ScreenFill.fromId("free:0.5,0.5,0.5,1.0"));
        assertEquals(Window.ScreenFill.NONE,
                Window.ScreenFill.fromId("free:a,b,c,d"));
        assertFalse(Window.ScreenFill.RIGHT.equals(
                Window.ScreenFill.free(0.5D, 0.0D, 1.0D, 1.0D)));
    }

    @Test
    public void aWindowStretchedToTheScreensHeightFillsItsOwnColumn() {
        Window.ScreenFill column = WindowPlacement.columnFill(
                100.0D, 400.0D, 1000);
        assertEquals((100.0D - WindowPlacement.EDGE_MARGIN) / 1000.0D,
                column.leftShare(), EPSILON);
        assertEquals((400.0D + WindowPlacement.EDGE_MARGIN) / 1000.0D,
                column.rightShare(), EPSILON);
        assertEquals(0.0D, column.topShare(), EPSILON);
        assertEquals(1.0D, column.bottomShare(), EPSILON);
        assertEquals(Window.ScreenFill.NONE,
                WindowPlacement.columnFill(0.0D, 10.0D, 0));
    }

    @Test
    public void aSuggestionHoldsTheWindowsInFrontBesideTheOneInHand() {
        List<Window.ScreenFill[]> layouts = SnapLayouts.offered(null,
                960, 540);
        assertTrue(SnapLayouts.suggested(layouts, "hand",
                Collections.<String>emptyList()).isEmpty());
        List<SnapLayouts.Suggestion> one = SnapLayouts.suggested(
                layouts, "hand", Arrays.asList("front"));
        assertEquals(1, one.size());
        assertArrayEquals(new String[] {"hand", "front"}, one.get(0).windows);
        assertEquals(Window.ScreenFill.RIGHT, one.get(0).layout[1]);
        List<SnapLayouts.Suggestion> two = SnapLayouts.suggested(
                layouts, "hand", Arrays.asList("front", "behind", "further"));
        assertEquals(2, two.size());
        assertArrayEquals(new String[] {"hand", "front", "behind"},
                two.get(1).windows);
        assertEquals(Window.ScreenFill.BOTTOM_RIGHT, two.get(1).layout[2]);
        assertEquals(1, SnapLayouts.suggested(SnapLayouts.offered(
                null, 427, 180), "hand", Arrays.asList("front", "behind"))
                .size());
    }

    @Test
    public void aSuggestionAnswersAsOneAndSendsItsWindowsAlong() {
        List<Window.ScreenFill[]> layouts = SnapLayouts.offered(null,
                960, 540);
        SnapLayouts.Panel panel = SnapLayouts.lay(
                SnapLayouts.suggested(layouts, "hand",
                        Arrays.asList("front", "behind")),
                layouts, 8, 100.0D, 2.0D, 960, 540);
        assertEquals(420, SnapLayouts.panelWidth(2 + layouts.size(), 8));
        assertEquals(0, panel.zoneAt(108.0D, 10.0D));
        assertEquals(0, panel.zoneAt(138.0D, 10.0D));
        assertEquals(Window.ScreenFill.LEFT, panel.fillOf(0));
        Map<String, Window.ScreenFill> halves =
                new HashMap<String, Window.ScreenFill>();
        halves.put("front", Window.ScreenFill.RIGHT);
        assertEquals(halves, panel.companionsOf(0));
        assertEquals(2, panel.zoneAt(188.0D, 23.0D));
        Map<String, Window.ScreenFill> stacked =
                new HashMap<String, Window.ScreenFill>();
        stacked.put("front", Window.ScreenFill.TOP_RIGHT);
        stacked.put("behind", Window.ScreenFill.BOTTOM_RIGHT);
        assertEquals(stacked, panel.companionsOf(2));
        assertEquals(6, panel.zoneAt(243.0D, 10.0D));
        assertTrue(panel.companionsOf(6).isEmpty());
        assertEquals(2, panel.step(0, SnapKeys.Direction.RIGHT));
    }

    private static void assertBox(double left, double top, double width,
                                  double height, LostTalesUiHitBox box) {
        assertEquals(Arrays.asList(left, top, width, height),
                Arrays.asList(box.left, box.top, box.width, box.height));
    }
}
