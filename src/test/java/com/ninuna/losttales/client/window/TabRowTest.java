package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.chat.ConversationPage;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import javax.imageio.ImageIO;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public final class TabRowTest {

    private static final double EPSILON = 1.0E-6D;

    @Test
    public void aSplitTakesOneTabsRoom() {
        WindowPage first = new BarLeadTest.Tab("first", true);
        WindowPage left = new BarLeadTest.Tab("left", true);
        WindowPage right = new BarLeadTest.Tab("right", true);
        WindowPage last = new BarLeadTest.Tab("last", true);
        java.util.Map<WindowPage, WindowPage> pairs =
                new java.util.HashMap<WindowPage, WindowPage>();
        pairs.put(left, right);
        pairs.put(right, left);
        java.util.List<int[]> places = TabRow.places(
                java.util.Arrays.asList(first, left, right, last), pairs);
        assertEquals(3, places.size());
        assertEquals(0, places.get(0)[0]);
        assertEquals(0, places.get(0)[1]);
        assertEquals(1, places.get(1)[0]);
        assertEquals(2, places.get(1)[1]);
        assertEquals(3, places.get(2)[0]);
        assertEquals("apart in the row, a split is two places", 4,
                TabRow.places(java.util.Arrays.asList(left, first, right,
                        last), pairs).size());
        double half = TabRow.splitHalf(TabRow.DEFAULT_TAB_WIDTH);
        assertEquals(TabRow.DEFAULT_TAB_WIDTH, half + TabRow.TAB_GAP
                + (TabRow.DEFAULT_TAB_WIDTH - half - TabRow.TAB_GAP), EPSILON);
        assertEquals(half, TabRow.DEFAULT_TAB_WIDTH - half - TabRow.TAB_GAP,
                EPSILON);
        assertEquals(0.0D, TabRow.splitHalf(0.0D), EPSILON);
    }
    private static final int CONTROL =
            TabRow.CONTROL_GAP + TabRow.CONTROL_SIZE;

    @Test
    public void everyControlAnswersOnItsOwnBox() {
        int rowBottom = 100;
        int rowTop = TabRow.rowTop(rowBottom);
        LostTalesUiHitBox views = TabRow.viewsBox(40, rowBottom);
        LostTalesUiHitBox search = TabRow.searchBox(40, rowBottom);
        assertEquals(search.width, search.height, EPSILON);
        assertEquals(views.width, search.width, EPSILON);
        assertEquals(views.top, search.top, EPSILON);
        int stripInset = 2;
        assertEquals(40 - stripInset + 7, views.left, EPSILON);
        assertEquals(views.right() + 5, search.left, EPSILON);
        assertEquals(search.right() + 5,
                40 + TabRow.tabRunLeftInset() - stripInset, EPSILON);
        assertEquals(TabRow.centredInStrip(rowBottom,
                (int)search.height), search.top, EPSILON);
        assertTrue(search.top > rowTop);
        assertTrue(search.bottom() < rowBottom);
        double middleX = search.left + search.width / 2.0D;
        assertTrue(search.contains(middleX, search.top));
        assertTrue(search.contains(middleX, search.bottom() - 1));
        assertFalse(search.contains(middleX, search.top - 1));
        assertFalse(search.contains(middleX, search.bottom()));
        assertFalse(search.contains(middleX, rowBottom - 1));
        assertFalse(search.contains(search.left - 1, search.top));

        LostTalesUiHitBox glyph = TabRow.endControlBox(70, 5, 5, rowBottom);
        assertEquals(TabRow.END_CONTROL_SIZE, glyph.width, EPSILON);
        assertEquals(TabRow.END_CONTROL_SIZE, glyph.height, EPSILON);
        assertEquals(68, glyph.left, EPSILON);
        assertEquals(TabRow.centredInStrip(rowBottom,
                TabRow.END_CONTROL_SIZE), glyph.top, EPSILON);
        assertTrue(glyph.contains(72, glyph.top + 4));
        assertFalse(glyph.contains(72, rowBottom - 1));
        assertFalse(glyph.contains(72, rowTop));
        LostTalesUiHitBox ink = TabRow.endControlInk(70, 5, 5, rowBottom);
        assertEquals(70, ink.left, EPSILON);
        assertEquals(glyph.top + 2, ink.top, EPSILON);

        int liftedTop = TabRow.tabTop(rowBottom, true);
        assertEquals(TabRow.tabTop(rowBottom, false)
                - TabRow.LIFT, liftedTop);
        LostTalesUiHitBox control = TabRow.tabControlBox(50, liftedTop);
        assertEquals(TabRow.CONTROL_SIZE, control.width, EPSILON);
        assertEquals(TabRow.CONTROL_SIZE, control.height, EPSILON);
        assertTrue(control.top >= liftedTop);
        assertTrue(control.bottom() <= liftedTop + TabRow.HEIGHT);
        assertEquals(control.top + TabRow.LIFT,
                TabRow.tabControlBox(50,
                        TabRow.tabTop(rowBottom, false)).top,
                EPSILON);
    }

    @Test
    public void theToolStripIsPartOfTheStripsBand() {
        TabRow.Row row = new TabRow.Row();
        row.rowBottom = 100;
        int rowTop = TabRow.rowTop(100);
        int toolBottom = 100 + WindowPlacement.TOOL_STRIP_HEIGHT;
        assertEquals(17, WindowPlacement.TOOL_STRIP_HEIGHT);
        assertTrue(TabRow.inStripBand(row, rowTop));
        assertFalse(TabRow.inStripBand(row, rowTop - 1));
        assertTrue(TabRow.inRowBand(row, 99));
        assertFalse(TabRow.inRowBand(row, 100));
        assertTrue(TabRow.inStripBand(row, 100));
        assertTrue(TabRow.inStripBand(row, toolBottom - 1));
        assertFalse(TabRow.inStripBand(row, toolBottom));
    }

    @Test
    public void everyTabIsOneWidth() {
        int gap = TabRow.TAB_GAP;
        int fallback = TabRow.DEFAULT_TAB_WIDTH;
        assertEquals(fallback, TabRow.uniformTabWidth(1000, 3),
                EPSILON);
        assertEquals(fallback, TabRow.uniformTabWidth(
                fallback * 3 + gap * 2, 3), EPSILON);
        assertEquals(fallback - 1, TabRow.uniformTabWidth(
                fallback * 3 + gap * 2 - 3, 3), EPSILON);
        assertEquals((200.0D - 2 * gap) / 3,
                TabRow.uniformTabWidth(200, 3), EPSILON);
        assertEquals((200.0D - 2 * gap) / 3 - 1.0D / 9.0D,
                TabRow.uniformTabWidth(200 - 1.0D / 3.0D, 3),
                EPSILON);
        assertEquals(0, TabRow.uniformTabWidth(0, 3), EPSILON);
        assertEquals(0, TabRow.uniformTabWidth(50, 0), EPSILON);
        assertEquals(0, TabRow.uniformTabWidth(-5, 2), EPSILON);
    }


    @Test
    public void buttonsGoAtFixedSharesOfTheFullWidth() {
        double full = TabRow.DEFAULT_TAB_WIDTH;
        assertTrue(TabRow.draftStands(full * 2.0D / 3.0D));
        assertFalse(TabRow.draftStands(full * 2.0D / 3.0D - 0.01D));
        assertTrue(TabRow.optionsStands(full / 2.0D));
        assertFalse(TabRow.optionsStands(full / 2.0D - 0.01D));
        assertTrue(TabRow.closeStands(full / 3.0D));
        assertFalse(TabRow.closeStands(full / 3.0D - 0.01D));
        assertTrue(TabRow.DRAFT_SHARE > TabRow.OPTIONS_SHARE);
        assertTrue(TabRow.OPTIONS_SHARE > TabRow.CLOSE_SHARE);
    }

    @Test
    public void theDotsStandLeftOfTheCross() {
        TabRow.TabRoom both = TabRow.roomFor(100.0D, 13, 90, 0.0D, 1.0F,
                1.0F);
        double crossInk = both.closeLeft + (TabRow.CONTROL_SIZE
                - LostTalesUiSheet.CLOSE.getWidth()) / 2;
        assertEquals(TabRow.END_CONTROL_GAP,
                crossInk - (both.optionsLeft + TabRow.OPTIONS_WIDTH), EPSILON);
        assertEquals(both.optionsLeft - TabRow.CONTROL_GAP,
                both.contentRight, EPSILON);
        TabRow.TabRoom dotsAlone = TabRow.roomFor(100.0D, 13, 90, 0.0D,
                0.0F, 1.0F);
        assertEquals(100 - TabRow.PADDING_X - TabRow.OPTIONS_WIDTH,
                dotsAlone.optionsLeft, EPSILON);
    }

    @Test
    public void aFadingButtonHandsItsRoomToTheName() {
        int icon = 13;
        int name = 90;
        TabRow.TabRoom shown = TabRow.roomFor(100.0D,
                icon, name, 0.0D, 1.0F, 0.0F);
        assertEquals(100 - TabRow.PADDING_X
                - TabRow.CONTROL_SIZE, shown.closeLeft, EPSILON);
        assertEquals(100 - TabRow.PADDING_X - CONTROL,
                shown.contentRight, EPSILON);
        assertEquals(shown.contentRight - TabRow.PADDING_X - icon,
                shown.labelRoom, EPSILON);
        double previous = shown.labelRoom;
        for (float close = 0.9F; close >= 0.0F; close -= 0.1F) {
            TabRow.TabRoom fading = TabRow.roomFor(
                    100.0D, icon, name, 0.0D, close, 0.0F);
            assertTrue(fading.labelRoom > previous);
            assertTrue(fading.labelRoom - previous <= CONTROL * 0.1D + EPSILON);
            previous = fading.labelRoom;
        }
        assertEquals(12.0D, TabRow.roomFor(100.0D, icon, 12, 0.0D,
                0.0F, 0.0F).labelRoom, EPSILON);
        assertEquals(shown.labelRoom - 20.0D, TabRow.roomFor(100.0D,
                icon, name, 20.0D, 1.0F, 0.0F).labelRoom, EPSILON);
    }

    @Test
    public void theTabInFrontCutsItsIconBeforeItsCross() {
        int width = TabRow.PADDING_X * 2 + 10;
        TabRow.TabRoom narrow = TabRow.roomFor(width,
                13, 40, 0.0D, 1.0F, 0.0F);
        assertEquals(width - TabRow.PADDING_X
                - TabRow.CONTROL_SIZE, narrow.closeLeft, EPSILON);
        assertEquals(narrow.closeLeft - TabRow.CONTROL_GAP,
                narrow.contentRight, EPSILON);
        assertEquals(0.0D, narrow.labelRoom, EPSILON);
    }

    @Test
    public void tabsThatMeetAtBothEndsMeetAllAlongTheGlide() {
        double gap = TabRow.TAB_GAP;
        TabRow.Tab first = tab(0.0D, 50.0D, 0.0D, 33.0D);
        TabRow.Tab joining = tab(50.0D + gap, -gap,
                33.0D + gap, 33.0D);
        TabRow.Tab last = tab(50.0D + gap, 50.0D,
                66.0D + 2.0D * gap, 33.0D);
        for (float share = 0.0F; share <= 1.0F; share += 0.05F) {
            TabRow.glide(first, share, 1.0D / 3.0D);
            TabRow.glide(joining, share, 1.0D / 3.0D);
            TabRow.glide(last, share, 1.0D / 3.0D);
            assertEquals(first.leftExact + first.widthExact + gap,
                    joining.leftExact, EPSILON);
            assertEquals(joining.leftExact + joining.widthExact + gap,
                    last.leftExact, 1.0E-5D);
            assertEquals(first.drawnLeftOffset + first.drawnWidthSnapped + gap,
                    joining.drawnLeftOffset, 1.0E-4D);
            if (joining.widthExact >= 0.0D) {
                assertEquals(joining.drawnLeftOffset
                                + joining.drawnWidthSnapped + gap,
                        last.drawnLeftOffset, 1.0E-4D);
            }
        }
    }

    @Test
    public void theButtonsRideTheTabsEdgeAtEveryScale() {
        for (int factor = 1; factor <= 4; factor++) {
            double step = 1.0D / factor;
            for (int index = 0; index < 3000; index++) {
                TabRow.Tab tab = tab(0.0D, 0.0D, 0.0D, 0.0D);
                tab.standAt(31.0D + index * 0.1373D,
                        60.0D + (index % 97) * 0.2111D, step);
                float left = 212 + tab.drawnLeftOffset;
                float width = tab.drawnWidthSnapped;
                TabRow.TabRoom room = TabRow.roomFor(
                        width, 13, 40, 0.0D, 1.0F, 0.0F);
                double edge = left + width;
                assertEquals(edge - TabRow.PADDING_X
                        - TabRow.CONTROL_SIZE,
                        TabRow.snappedLeft(left + room.closeLeft,
                                step), 1.0E-4D);
            }
        }
    }

    @Test
    public void aButtonHoldsItsRoomWhileAnyOfItShows() {
        for (float fade = 0.0F; fade <= 1.0F; fade += 0.01F) {
            if (TabRow.inkPhase(fade) > 0.0F) {
                assertEquals(1.0F, TabRow.roomPhase(fade), 0.0F);
            }
        }
        assertEquals(0.0F, TabRow.roomPhase(0.0F), 0.0F);
        assertEquals(0.5F, TabRow.roomPhase(0.25F), 1.0E-6F);
        assertEquals(0.0F, TabRow.inkPhase(0.5F), 0.0F);
        assertEquals(0.5F, TabRow.inkPhase(0.75F), 1.0E-6F);
        assertEquals(1.0F, TabRow.inkPhase(1.0F), 0.0F);
    }

    @Test
    public void aTabOpeningOrClosingKeepsItsContentsWhereTheyStand() {
        TabRow.Tab tab = tab(0.0D, -1.0D, 0.0D, 90.0D);
        tab.joining = true;
        assertEquals(90.0D, tab.laidWidth(12.0D), EPSILON);
        tab.joining = false;
        assertEquals(12.0D, tab.laidWidth(12.0D), EPSILON);
        tab.leavingWidth = 75.0D;
        assertEquals(75.0D, tab.laidWidth(20.0D), EPSILON);
    }

    @Test
    public void aTabKeepsItsGlideUnlessItsOwnTargetMoves() {
        TabRow.Tab tab = tab(0.0D, 60.0D, 100.0D, 60.0D);
        tab.leg.settle(false);
        long start = 1000000000L;
        long half = com.ninuna.losttales.client.motion.Motions.nanos(
                com.ninuna.losttales.client.motion.MotionIds.WINDOW_TAB_MOVE)
                / 2L;
        float early = tab.leg.advance(start, true);
        float halfway = tab.leg.advance(start + half, true);
        assertEquals(0.0F, early, 1.0E-6F);
        assertTrue(halfway > 0.8F);
        TabRow.Tab relaid = tab(0.0D, 0.0D, 100.0D, 60.0D);
        relaid.carryOn(tab);
        assertTrue(relaid.leg == tab.leg);
        TabRow.glide(relaid, halfway, 1.0D / 3.0D);
        relaid.setOut();
        assertEquals(relaid.leftExact, relaid.fromLeft, EPSILON);
        assertEquals(0.0F, relaid.leg.clamped(), 0.0F);
    }

    @Test
    public void aTabsPingsAreItsCountTile() {
        assertEquals(com.ninuna.losttales.gui.style.LostTalesUiSheet
                .countTileWidth(3), TabMark.pings(3).width());
        assertEquals(com.ninuna.losttales.gui.style.LostTalesUiSheet
                .countTileWidth(42), TabMark.pings(42).width());
        assertTrue(TabMark.pings(42).width() > TabMark.pings(1).width());
    }

    private static TabRow.Tab tab(double fromLeft, double fromWidth,
                                            double toLeft, double toWidth) {
        TabRow.Tab tab = new TabRow.Tab(
                ConversationPage.of(com.ninuna.losttales.chat.ChatChannel.GLOBAL), 0, false,
                "Global", 30, false, 0, (int)toWidth, -1, -1, -1, false);
        tab.standAt(fromLeft, fromWidth, 1.0D / 3.0D);
        tab.toLeft = toLeft;
        tab.exactWidth = toWidth;
        return tab;
    }

    @Test
    public void aRowIsReservedEveryTabAtItsNarrowest() {
        assertEquals(25 + 25 + 22,
                TabRow.reservedRowWidth(new int[] { 25, 25, 22 }));
        assertEquals(25, TabRow.reservedRowWidth(new int[] { 25 }));
        assertEquals(0, TabRow.reservedRowWidth(new int[0]));
    }

    // A rising tab stretches along one seam row of its border pieces, so the rows either side of
    // the seam must be plain side line, or the stretch shows as a smear.
    @Test
    public void everyTabPieceStretchesOnPlainSideLine() throws Exception {
        BufferedImage sheet = readSheet();
        LostTalesUiSheet[] pieces = {LostTalesUiSheet.TAB_LEFT,
                LostTalesUiSheet.TAB_RIGHT, LostTalesUiSheet.TAB_HOVER_LEFT,
                LostTalesUiSheet.TAB_HOVER_RIGHT,
                LostTalesUiSheet.TAB_SELECTED_LEFT,
                LostTalesUiSheet.TAB_SELECTED_RIGHT,
                LostTalesUiSheet.TAB_LIFTED_LEFT,
                LostTalesUiSheet.TAB_LIFTED_RIGHT};
        int seam = TabRow.LIFT_SEAM_ROW;
        for (LostTalesUiSheet piece : pieces) {
            for (int row = seam - 1; row <= seam + 1; row++) {
                for (int x = 0; x < piece.getWidth(); x++) {
                    assertEquals(piece + " is not plain side line at row "
                                    + row + ", column " + x,
                            texel(sheet, piece, x, seam),
                            texel(sheet, piece, x, row));
                }
            }
        }
    }

    @Test
    public void theLiftedPairIsTheSelectedShapeARowTallerAtTheSeam()
            throws Exception {
        BufferedImage sheet = readSheet();
        LostTalesUiSheet[][] pairs = {
                {LostTalesUiSheet.TAB_SELECTED_LEFT,
                        LostTalesUiSheet.TAB_LIFTED_LEFT},
                {LostTalesUiSheet.TAB_SELECTED_RIGHT,
                        LostTalesUiSheet.TAB_LIFTED_RIGHT}};
        int seam = TabRow.LIFT_SEAM_ROW;
        for (LostTalesUiSheet[] pair : pairs) {
            LostTalesUiSheet selected = pair[0];
            LostTalesUiSheet lifted = pair[1];
            assertEquals(selected.getWidth(), lifted.getWidth());
            assertEquals(selected.getHeight() + 1, lifted.getHeight());
            for (int row = 0; row < selected.getHeight(); row++) {
                int liftedRow = row < seam ? row : row + 1;
                for (int x = 0; x < selected.getWidth(); x++) {
                    assertEquals(lifted + " and " + selected
                                    + " differ in shape at row " + row
                                    + ", column " + x,
                            isInk(texel(sheet, selected, x, row)),
                            isInk(texel(sheet, lifted, x, liftedRow)));
                }
            }
        }
    }

    private static int texel(BufferedImage sheet, LostTalesUiSheet piece,
                             int x, int y) {
        return sheet.getRGB(piece.getTextureU() + x, piece.getTextureV() + y);
    }

    private static boolean isInk(int argb) {
        return (argb >>> 24) >= Math.floor(
                LostTalesUiSheet.INK_THRESHOLD * 255.0F);
    }

    private static BufferedImage readSheet() throws Exception {
        InputStream stream = TabRowTest.class.getResourceAsStream(
                "/assets/losttales/" + LostTalesUiSheet.TEXTURE_PATH);
        assertNotNull("The window sheet is missing", stream);
        try {
            return ImageIO.read(stream);
        } finally {
            stream.close();
        }
    }

}
