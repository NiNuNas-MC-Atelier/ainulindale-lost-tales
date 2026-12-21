package com.ninuna.losttales.gui.screen.character;

import com.ninuna.losttales.client.window.MenuWindow;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public final class CharacterProfileColumnTest {

    @Test
    public void aHeadingIsAMenuRowAndAClearPixel() {
        int row = MenuWindow.ROW_HEIGHT;
        int height = CharacterProfileColumn.headingHeight(row);
        int hairline = row - 1;
        int wordsUnder = height;
        assertEquals(1, wordsUnder - hairline - 1);
        assertEquals(row + CharacterProfileColumn.HEADING_CLEARANCE, height);
    }

    @Test
    public void itGrowsWithTheMenusRows() {
        assertEquals(MenuWindow.ROW_HEIGHT + 4,
                CharacterProfileColumn.headingHeight(MenuWindow.ROW_HEIGHT + 3));
    }
}
