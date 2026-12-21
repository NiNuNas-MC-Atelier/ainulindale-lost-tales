package com.ninuna.losttales.client.mapmarker;

import com.ninuna.losttales.client.gui.controlbar.LostTalesControlBar;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.util.ResourceLocation;
import org.junit.Test;

public final class LostTalesLotrMapControlBarTest {
    private static final int CHARACTER = 6;
    private static final FontRenderer FONT = new FixedFont();
    private static final String[] LABELS = {
            "Close", "Zoom", "Legend", "Find", "Location", "Waypoint"};
    private static final int KEYS = 2 + CHARACTER + 2;
    private static final int[] CALENDAR = {160, 110};

    @Test
    public void aWideStripShowsEveryHintWithItsLabel() {
        LostTalesControlBar.Layout layout = layout(1200, CALENDAR);

        assertEquals(LABELS.length, layout.visibleHints());
        assertTrue(layout.showLabels);
        assertTrue(layout.showStatus);
    }

    @Test
    public void hintsAreSplitAcrossBothEndsOfTheStrip() {
        LostTalesControlBar.Layout layout = layout(1200, CALENDAR);

        assertTrue("nothing was put on the left", layout.leftHints > 0);
        assertTrue("nothing was put on the right", layout.rightHints > 0);
    }

    @Test
    public void neitherEndReachesIntoTheMiddle() {
        for (int width = 0; width <= 2400; width += 13) {
            LostTalesControlBar.Layout layout = layout(width, CALENDAR);
            int band = Math.max(0, (width - 180) / 2 - 6);
            assertTrue("the left end overflowed at " + width,
                    groupWidth(layout, 0, layout.leftHints) <= band);
            assertTrue("the right end overflowed at " + width,
                    groupWidth(layout, 3, layout.rightHints)
                            + layout.statusWidth() <= band);
        }
    }

    @Test
    public void hintsAreDroppedBeforeTheirLabelsAre() {
        LostTalesControlBar.Layout layout = layout(360, CALENDAR);

        assertTrue("names are worth more than an extra bare key",
                layout.showLabels);
        assertTrue(layout.visibleHints() > 0);
        assertTrue(layout.visibleHints() < LABELS.length);
    }

    @Test
    public void aStripTooNarrowForOneNamedHintFallsBackToIcons() {
        LostTalesControlBar.Layout layout = layout(250, new int[0]);

        assertTrue(layout.visibleHints() > 0);
        assertFalse(layout.showLabels);
    }

    @Test
    public void aStripWithNoRoomAtAllDrawsNothing() {
        LostTalesControlBar.Layout layout = layout(20, CALENDAR);

        assertEquals(0, layout.visibleHints());
        assertFalse(layout.showLabels);
    }

    @Test
    public void theDateIsGivenUpBeforeAControlIs() {
        boolean sawCalendarDropped = false;
        for (int width = 0; width <= 2400; width += 7) {
            LostTalesControlBar.Layout layout = layout(width, CALENDAR);
            LostTalesControlBar.Layout without =
                    layout(width, new int[0]);
            if (layout.rightHints > 0 && !layout.showStatus) {
                sawCalendarDropped = true;
            }
            assertEquals("the date cost a control its place at " + width,
                    without.visibleHints(), layout.visibleHints());
            assertEquals(without.showLabels, layout.showLabels);
        }
        assertTrue("a narrow strip must drop the date", sawCalendarDropped);
    }

    @Test
    public void anEmptyStripIsHandledWithoutHints() {
        LostTalesControlBar.Layout layout =
                LostTalesControlBar.calculateLayout(
                        800, Collections
                                .<LostTalesControlBar.Hint>
                                        emptyList(), 3, 180, CALENDAR);

        assertEquals(0, layout.visibleHints());
        assertFalse(layout.showLabels);
    }

    private static int groupWidth(
            LostTalesControlBar.Layout layout, int from, int count) {
        int width = 0;
        for (int index = 0; index < count; index++) {
            if (index > 0) {
                width += 10;
            }
            width += KEYS + (layout.showLabels
                    ? 3 + FONT.getStringWidth(LABELS[from + index]) : 0);
        }
        return width;
    }

    private static LostTalesControlBar.Layout layout(
            int screenWidth, int[] calendarWidths) {
        List<LostTalesControlBar.Hint> hints =
                new ArrayList<LostTalesControlBar.Hint>();
        for (String label : LABELS) {
            hints.add(LostTalesControlBar.Hint.alternative(
                    null, FONT, null, 0, label));
        }
        return LostTalesControlBar.calculateLayout(
                screenWidth, hints, 3, 180, calendarWidths);
    }

    private static final class FixedFont extends FontRenderer {
        FixedFont() {
            super(new GameSettings(),
                    new ResourceLocation("textures/font/ascii.png"), null,
                    false);
        }

        @Override
        protected void bindTexture(ResourceLocation location) {
        }

        @Override
        protected InputStream getResourceInputStream(
                ResourceLocation location) {
            return new ByteArrayInputStream(new byte[0]);
        }

        @Override
        public int getStringWidth(String text) {
            return text == null ? 0 : text.length() * CHARACTER;
        }
    }
}
