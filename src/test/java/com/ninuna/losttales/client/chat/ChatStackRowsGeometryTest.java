package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.util.ChatComponentText;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class ChatStackRowsGeometryTest {

    private static final int LINE = ChatStackRows.LINE_HEIGHT;
    private static final int GAP = ChatStackRows.SPACER_HEIGHT;

    @Test
    public void aBlankRowIsTwoThirdsOfALine() {
        assertEquals(8, GAP);
        assertEquals(12, LINE);
        assertEquals(GAP, heightOf(
                new ChatLine(0, ChatWindowLines.SPACER, 0)));
        assertEquals(LINE, heightOf(
                new ChatLine(0, new ChatComponentText("x"), 1)));
        assertEquals(LINE, heightOf(null));
    }

    @Test
    public void rowsStandOnTheRowsBelowThem() {
        ChatStackRows rows = new ChatStackRows();
        rows.reset(lines(false, true, false, false, true, false), -1);
        assertEquals(6, rows.count());
        assertEquals(0, rows.top(0));
        assertEquals(LINE, rows.top(1));
        assertEquals(LINE + GAP, rows.top(2));
        assertEquals(2 * LINE + GAP, rows.top(3));
        assertEquals(3 * LINE + GAP, rows.top(4));
        assertEquals(3 * LINE + 2 * GAP, rows.top(5));
        assertEquals(4 * LINE + 2 * GAP, rows.total());
        assertEquals(rows.total(), rows.top(6));
        assertEquals(rows.total(), rows.top(99));
        assertEquals(GAP, rows.height(1));
        assertEquals(LINE, rows.height(0));
        assertEquals(LINE, rows.height(6));
    }

    @Test
    public void theDividerRowIsALineWithAGapEitherSide() {
        ChatStackRows rows = new ChatStackRows();
        rows.reset(lines(false, true, false, false), 2);
        assertEquals(5, rows.count());
        assertTrue(ChatStackRows.isDividerRow(3, 2));
        assertFalse(ChatStackRows.isDividerRow(2, 2));
        assertFalse(ChatStackRows.isDividerRow(3, -1));
        assertEquals(GAP + LINE + GAP, rows.height(3));
        assertEquals(3 * LINE + 3 * GAP, rows.top(4));
        assertEquals(4 * LINE + 3 * GAP, rows.total());
        assertEquals(rows.top(3) + GAP, rows.dividerLineBottom());
        assertEquals(28, rows.height(3));
        assertEquals(14, ruleClearBelow(rows, 3));
        assertEquals(13, ruleClearAbove(rows, 4));
        assertEquals(16, capsClearBelow(rows, 3));
        assertEquals(capsClearBelow(rows, 3), capsClearAbove(rows, 4));
    }

    @Test
    public void theDividerSharesTheBlankRowAboveIt() {
        ChatStackRows rows = new ChatStackRows();
        List<ChatLine> lines = lines(false, false, true, false);
        rows.reset(lines, 1);
        assertEquals(GAP + LINE, ChatStackRows.dividerHeight(lines, 1));
        assertEquals(GAP + LINE, rows.height(2));
        assertEquals(GAP, rows.height(3));
        assertEquals(rows.top(2) + GAP, rows.dividerLineBottom());
        assertEquals(20, rows.height(2));
        assertEquals(14, ruleClearBelow(rows, 2));
        assertEquals(13, ruleClearAbove(rows, 4));
        assertEquals(capsClearBelow(rows, 2), capsClearAbove(rows, 4));
        assertEquals(4 * LINE + 2 * GAP, rows.total());
    }

    @Test
    public void theDividerAtTheTopOfTheHistoryHasNoGapAboveIt() {
        ChatStackRows rows = new ChatStackRows();
        List<ChatLine> lines = lines(false, false);
        rows.reset(lines, 1);
        assertEquals(3, rows.count());
        assertEquals(GAP + LINE, rows.height(2));
        assertEquals(3 * LINE + GAP, rows.total());
        assertEquals(0, ChatStackRows.gapBeside(lines, 2));
        assertEquals(0, ChatStackRows.gapBeside(lines, -1));
        assertEquals(0, ChatStackRows.gapBeside(null, 0));
        assertEquals(GAP, ChatStackRows.gapBeside(lines, 1));
        rows.reset(lines, -1);
        assertEquals(0, rows.dividerLineBottom());
    }

    private static int ruleClearBelow(ChatStackRows rows, int dividerRow) {
        return ruleBottom(rows) - rows.top(dividerRow);
    }

    private static int ruleClearAbove(ChatStackRows rows, int olderMessageRow) {
        return rows.top(olderMessageRow) - (ruleBottom(rows) + 1);
    }

    private static int capsClearBelow(ChatStackRows rows, int dividerRow) {
        return ruleClearBelow(rows, dividerRow)
                + WindowStyle.ROW_TEXT_TOP;
    }

    private static int capsClearAbove(ChatStackRows rows, int olderMessageRow) {
        return ruleClearAbove(rows, olderMessageRow)
                + LostTalesChatOverlayRenderer.TEXT_OFFSET
                - LostTalesUiInk.CAP_HEIGHT;
    }

    private static int ruleBottom(ChatStackRows rows) {
        return rows.dividerLineBottom() + LINE
                - (WindowStyle.ROW_TEXT_TOP + WindowStyle.centredBoxTop(1)) - 1;
    }

    @Test
    public void scrollOffsetsMapOntoDistancesAndBack() {
        ChatStackRows rows = new ChatStackRows();
        rows.reset(lines(false, true, false, false), -1);
        assertEquals(0.0D, rows.offsetOf(0.0D), 1.0E-9D);
        assertEquals(LINE / 2.0D, rows.offsetOf(0.5D), 1.0E-9D);
        assertEquals(LINE, rows.offsetOf(1.0D), 1.0E-9D);
        assertEquals(LINE + GAP / 2.0D, rows.offsetOf(1.5D), 1.0E-9D);
        assertEquals(LINE + GAP, rows.offsetOf(2.0D), 1.0E-9D);
        assertEquals(3 * LINE + GAP, rows.offsetOf(4.0D), 1.0E-9D);
        assertEquals(4 * LINE + GAP, rows.offsetOf(5.0D), 1.0E-9D);
        for (double offset = 0.0D; offset <= 5.0D; offset += 0.125D) {
            assertEquals(offset, rows.rowsAt(rows.offsetOf(offset)), 1.0E-9D);
        }
        assertEquals(0.0D, rows.rowsAt(-3.0D), 1.0E-9D);
        assertEquals(0.0D, new ChatStackRows().rowsAt(12.0D), 1.0E-9D);
    }

    @Test
    public void theHighestRowBelowALimit() {
        ChatStackRows rows = new ChatStackRows();
        rows.reset(lines(false, true, false), -1);
        assertEquals(-1, rows.lastRowBelow(0.0D));
        assertEquals(0, rows.lastRowBelow(0.5D));
        assertEquals(0, rows.lastRowBelow(LINE));
        assertEquals(1, rows.lastRowBelow(LINE + 0.5D));
        assertEquals(2, rows.lastRowBelow(LINE + GAP + 1.0D));
        assertEquals(2, rows.lastRowBelow(1000.0D));
        assertEquals(-1, new ChatStackRows().lastRowBelow(1000.0D));
    }

    @Test
    public void theDrawStartsFromEveryRowTheStripReveals() {
        ChatStackRows rows = new ChatStackRows();
        rows.reset(lines(false, true, false, true), -1);
        float strip = LINE;
        assertEquals(0, rows.firstRowShown(2, 0.0F, strip));
        assertEquals(1, rows.firstRowShown(2, LINE - GAP, strip));
        rows.reset(lines(false, false, false), -1);
        assertEquals(1, rows.firstRowShown(2, 0.0F, strip));
        assertEquals(0, rows.firstRowShown(1, 0.0F, strip));
        assertEquals(0, rows.firstRowShown(0, 0.0F, strip));
    }

    @Test
    public void rowsDescribeTheirSource() {
        List<ChatLine> lines = lines(false, true, false);
        ChatStackRows rows = new ChatStackRows();
        rows.reset(lines, -1);
        assertTrue(rows.describes(lines, 3, -1, true));
        assertFalse(rows.describes(lines, 3, 0, true));
        assertFalse(rows.describes(lines, 4, -1, true));
        assertFalse(rows.describes(new ArrayList<ChatLine>(lines), 3, -1, true));
    }

    private static List<ChatLine> lines(boolean... spacers) {
        List<ChatLine> lines = new ArrayList<ChatLine>();
        for (int index = 0; index < spacers.length; index++) {
            lines.add(spacers[index]
                    ? new ChatLine(0, ChatWindowLines.SPACER, 0)
                    : new ChatLine(0, new ChatComponentText("x"), index + 1));
        }
        return lines;
    }

    private static int heightOf(ChatLine line) {
        ChatStackRows rows = new ChatStackRows();
        rows.reset(java.util.Collections.singletonList(line), -1, true);
        return rows.height(0);
    }
}
