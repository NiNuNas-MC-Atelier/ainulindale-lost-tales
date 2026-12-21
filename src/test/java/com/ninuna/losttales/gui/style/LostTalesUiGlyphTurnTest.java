package com.ninuna.losttales.gui.style;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import javax.imageio.ImageIO;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public final class LostTalesUiGlyphTurnTest {

    @Test
    public void theCogIsUnchangedByAQuarterTurnSoItCannotShowOne()
            throws Exception {
        assertTrue("the cog cannot show a turn",
                unchangedByAQuarterTurn(LostTalesUiSheet.COG));
        assertEquals("so it is not given one", 0.0F,
                LostTalesUiButtonMotion.Character.LIFT.getTurnDegrees(), 0.0F);
    }

    @Test
    public void thePlusIsUnchangedByAQuarterTurnToo() throws Exception {
        assertTrue(unchangedByAQuarterTurn(LostTalesUiSheet.PLUS));
    }

    @Test
    public void theMagnifierAndTheSendArrowAreLopsidedEnoughToTurn()
            throws Exception {
        assertFalse("the magnifier hangs off its handle",
                unchangedByAQuarterTurn(LostTalesUiSheet.SEARCH));
        assertFalse("and the send arrow points somewhere",
                unchangedByAQuarterTurn(LostTalesUiSheet.SEND));
        assertTrue("both are given a turn",
                LostTalesUiButtonMotion.Character.TURN.getTurnDegrees() > 0.0F);
    }

    private static boolean unchangedByAQuarterTurn(LostTalesUiSheet cell)
            throws Exception {
        assertEquals(cell + " is not square, so a quarter turn moves it "
                        + "out of its own box", cell.getWidth(),
                cell.getHeight());
        BufferedImage sheet = readSheet();
        int size = cell.getWidth();
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                boolean here = opaqueAt(sheet, cell.getTextureU() + x,
                        cell.getTextureV() + y);
                boolean turned = opaqueAt(sheet,
                        cell.getTextureU() + y,
                        cell.getTextureV() + (size - 1 - x));
                if (here != turned) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean opaqueAt(BufferedImage sheet, int x, int y) {
        return (sheet.getRGB(x, y) >>> 24) > 16;
    }

    private static BufferedImage readSheet() throws Exception {
        InputStream stream = LostTalesUiGlyphTurnTest.class
                .getResourceAsStream("/assets/losttales/"
                        + LostTalesUiSheet.TEXTURE_PATH);
        assertNotNull("the sheet is on the test classpath", stream);
        try {
            BufferedImage sheet = ImageIO.read(stream);
            assertNotNull("the sheet decodes", sheet);
            return sheet;
        } finally {
            stream.close();
        }
    }
}
