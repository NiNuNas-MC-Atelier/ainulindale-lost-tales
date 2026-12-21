package com.ninuna.losttales.chat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class ChatMutedCommandsTest {

    @Test
    public void theListIsReadAsNamesAndNeverTakesALogin() {
        List<String> warnings = new ArrayList<String>();
        List<String> names = ChatCommandText.parseMutedNames(new String[] {
                "/PM", "reply", "pm", "login", "two words", ""}, warnings);
        assertEquals(Arrays.asList("pm", "reply"), names);
        assertEquals(2, warnings.size());
    }

    @Test
    public void theListHoldsAtMostItsBound() {
        String[] lines = new String[ChatCommandText.MAX_MUTED_NAMES + 3];
        for (int index = 0; index < lines.length; index++) {
            lines[index] = "cmd" + index;
        }
        List<String> warnings = new ArrayList<String>();
        assertEquals(ChatCommandText.MAX_MUTED_NAMES,
                ChatCommandText.parseMutedNames(lines, warnings).size());
        assertEquals(3, warnings.size());
    }

    @Test
    public void aCommandIsHeldByAnyNameItAnswersToButALoginNever() {
        List<String> muted = Arrays.asList("pm", "mail");
        assertTrue(ChatCommandText.isMutedCommand("PM", null, muted));
        assertTrue(ChatCommandText.isMutedCommand("privatemessage",
                Arrays.asList("pm"), muted));
        assertFalse(ChatCommandText.isMutedCommand("say", null, muted));
        assertFalse(ChatCommandText.isMutedCommand("pm", null,
                Collections.<String>emptyList()));
        assertFalse(ChatCommandText.isMutedCommand("login",
                Arrays.asList("pm"), muted));
    }
}
