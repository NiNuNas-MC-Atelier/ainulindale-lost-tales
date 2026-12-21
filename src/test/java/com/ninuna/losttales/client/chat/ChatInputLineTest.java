package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.style.LostTalesUiCaret;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public final class ChatInputLineTest {
    private static final int BUTTONS_RIGHT = 60;
    private static final int CONTROLS_LEFT = 240;
    private static final int COUNTER_WIDTH = 31;

    private static ChatInputLine line() {
        return ChatInputLine.between(BUTTONS_RIGHT, CONTROLS_LEFT,
                COUNTER_WIDTH);
    }

    @Test
    public void theLinesGapsAreThreePixelsSaveAnEdgesGapBetweenEachDividerAndTheWell() {
        ChatInputLine line = line();
        int gap = ChatInputBar.BAR_GAP;
        int divider = WindowStyle.DIVIDER_WIDTH;
        assertEquals(WindowStyle.EDGE_GAP, ChatInputLine.WELL_GAP);
        assertEquals(WindowStyle.EDGE_GAP, line.leftDividerX - BUTTONS_RIGHT);
        assertEquals(ChatInputLine.WELL_GAP,
                line.wellLeft - (line.leftDividerX + divider));
        assertEquals(gap, line.fieldLeft - line.wellLeft);
        assertEquals(gap, line.wellRight
                - (line.fieldRight + LostTalesUiCaret.WIDTH));
        assertEquals(ChatInputLine.WELL_GAP, line.rightDividerX - line.wellRight);
        assertEquals(gap, line.counterLeft - (line.rightDividerX + divider));
        assertEquals(gap, CONTROLS_LEFT - (line.counterLeft + COUNTER_WIDTH));
    }

    @Test
    public void theWellStandsBetweenTheDividersAndHoldsTheField() {
        ChatInputLine line = line();
        assertTrue(line.wellLeft > line.leftDividerX
                + WindowStyle.DIVIDER_WIDTH);
        assertTrue(line.wellRight < line.rightDividerX);
        assertTrue(line.fieldLeft > line.wellLeft);
        assertTrue(line.fieldRight + LostTalesUiCaret.WIDTH
                < line.wellRight);
    }

    @Test
    public void theLeadingButtonsEndAtTheFirstDivider() {
        assertEquals(line().leftDividerX,
                ChatInputLine.dividerAfter(BUTTONS_RIGHT));
    }

    @Test
    public void onlyTheCounterSlotMovesTheSecondDivider() {
        ChatInputLine narrow = ChatInputLine.between(BUTTONS_RIGHT,
                CONTROLS_LEFT, 20);
        ChatInputLine wide = ChatInputLine.between(BUTTONS_RIGHT,
                CONTROLS_LEFT, 30);
        assertEquals(narrow.leftDividerX, wide.leftDividerX);
        assertEquals(narrow.fieldLeft, wide.fieldLeft);
        assertEquals(10, narrow.rightDividerX - wide.rightDividerX);
    }
}
