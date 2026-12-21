package com.ninuna.losttales.character.deletion;

import com.ninuna.losttales.util.LostTalesLangFile;
import org.junit.Test;

import static org.junit.Assert.assertTrue;

public final class CharacterRestoreQuestionTest {

    @Test
    public void theQuestionSaysWhatComesBackAndWhatStaysTaken() {
        String detail = LostTalesLangFile.english().get(
                "gui.losttales.character.restore_detail");
        for (String back : new String[] {"as it was when it was deleted",
                "hired units", "waystones shared with it"}) {
            assertTrue("it comes back with " + back, detail.contains(back));
        }
        int staysTaken = detail.indexOf("don't come back");
        assertTrue(staysTaken > 0);
        for (String taken : new String[] {"fellowships", "invitations",
                "go-here mark"}) {
            int at = detail.indexOf(taken);
            assertTrue(taken + " stays taken", at > 0 && at < staysTaken);
        }
    }
}
