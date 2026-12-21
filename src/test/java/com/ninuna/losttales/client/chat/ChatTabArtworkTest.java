package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.TabRow;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public final class ChatTabArtworkTest {

    @Test
    public void theTabRowFitsTheSheetsTabPieces() {
        assertSameSize(LostTalesUiSheet.TAB_LEFT, LostTalesUiSheet.TAB_RIGHT);
        assertSameSize(LostTalesUiSheet.TAB_HOVER_LEFT,
                LostTalesUiSheet.TAB_HOVER_RIGHT);
        assertSameSize(LostTalesUiSheet.TAB_SELECTED_LEFT,
                LostTalesUiSheet.TAB_SELECTED_RIGHT);
        assertSameSize(LostTalesUiSheet.TAB_LEFT, LostTalesUiSheet.TAB_HOVER_LEFT);
        assertEquals(LostTalesUiSheet.TAB_LEFT.getWidth()
                        + TabRow.SELECTED_FOOT,
                LostTalesUiSheet.TAB_SELECTED_LEFT.getWidth());
        assertEquals(1, TabRow.SELECTED_FOOT);
        assertEquals(TabRow.LIFT + 1,
                LostTalesUiSheet.TAB_SELECTED_LEFT.getHeight()
                        - LostTalesUiSheet.TAB_LEFT.getHeight());
        assertEquals(0, TabRow.LIFT);
        assertEquals("A page is its pieces whole, plus the rule they stand on",
                TabRow.HEIGHT,
                LostTalesUiSheet.TAB_LEFT.getHeight() + 1);
    }

    private static void assertSameSize(LostTalesUiSheet a, LostTalesUiSheet b) {
        assertEquals(a + " and " + b + " differ in width",
                a.getWidth(), b.getWidth());
        assertEquals(a + " and " + b + " differ in height",
                a.getHeight(), b.getHeight());
    }
}
