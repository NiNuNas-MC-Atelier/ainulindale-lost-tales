package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatMarkdown;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public final class ChatInputStylesTest {

    @Test
    public void decorationsFollowTheStyleAndMarksWearTheirSurroundings() {
        assertEquals("", ChatInputStyles.prefixOf(ChatMarkdown.Span.PLAIN));
        assertEquals("\u00a7l", ChatInputStyles.prefixOf(ChatMarkdown.Span.BOLD));
        assertEquals("\u00a7l\u00a7o\u00a7n\u00a7m", ChatInputStyles.prefixOf(
                ChatMarkdown.Span.BOLD | ChatMarkdown.Span.ITALIC
                        | ChatMarkdown.Span.UNDERLINE
                        | ChatMarkdown.Span.STRIKETHROUGH));
        assertEquals("§o", ChatInputStyles.prefixOf(ChatMarkdown.Span.CODE));
        assertEquals("", ChatInputStyles.prefixOf(ChatMarkdown.Span.SPOILER));
        assertEquals("\u00a7l", ChatInputStyles.prefixOf(
                ChatMarkdown.Span.BOLD | ChatMarkdown.Span.MARK));
    }

    @Test
    public void eachStyleWearsItsOwnColour() {
        int ivory = LostTalesUiInk.IVORY;
        assertEquals(ivory, ChatInputStyles.colorOf(ChatMarkdown.Span.PLAIN));
        assertEquals(ivory, ChatInputStyles.colorOf(ChatMarkdown.Span.BOLD));
        assertFalse(ivory == ChatInputStyles.colorOf(ChatMarkdown.Span.SPOILER));
        assertEquals(LostTalesChatVisualStyle.asideRgb(),
                ChatInputStyles.colorOf(ChatMarkdown.Span.CODE));
        assertFalse(ivory == ChatInputStyles.colorOf(ChatMarkdown.Span.MARK));
        assertEquals(ChatInputStyles.colorOf(ChatMarkdown.Span.MARK),
                ChatInputStyles.colorOf(ChatMarkdown.Span.BOLD | ChatMarkdown.Span.MARK));
    }

    @Test
    public void widthAndCodeAreReadFromTheLayoutSafely() {
        int[] styles = ChatMarkdown.layout("**a** `b`");
        assertTrue(ChatInputStyles.isBold(styles, 2));
        assertFalse(ChatInputStyles.isBold(styles, 0));
        assertFalse(ChatInputStyles.isBold(styles, 5));
        assertTrue(ChatInputStyles.isCode(styles, 7));
        assertFalse(ChatInputStyles.isCode(styles, 6));
        assertFalse(ChatInputStyles.isBold(null, 2));
        assertFalse(ChatInputStyles.isBold(styles, -1));
        assertFalse(ChatInputStyles.isBold(styles, styles.length));
        assertEquals(ChatMarkdown.Span.PLAIN, ChatInputStyles.styleAt(null, 0));
    }

    @Test
    public void aCommandIsInlineCodeAndAWhispersWordsAreTheWhisper() {
        String command = "/losttales hud **bold** @Bilbo";
        int[] styles = ChatInputStyles.layout(command);
        assertEquals(command.length(), styles.length);
        for (int index = 0; index < styles.length; index++) {
            assertEquals(ChatMarkdown.Span.CODE, styles[index]);
        }
        String whisper = "/w Bilbo hi **there**";
        int[] whisperStyles = ChatInputStyles.layout(whisper);
        int words = whisper.indexOf("hi");
        for (int index = 0; index < words; index++) {
            assertTrue(ChatInputStyles.isCode(whisperStyles, index));
        }
        assertEquals(ChatMarkdown.Span.PLAIN, whisperStyles[words]);
        assertTrue(ChatInputStyles.isBold(whisperStyles,
                whisper.indexOf("there")));
        assertFalse(ChatInputStyles.isCode(whisperStyles,
                whisper.indexOf("there")));
        assertEquals(command.length(),
                ChatInputStyles.commandCodeLength(command));
        assertEquals(words, ChatInputStyles.commandCodeLength(whisper));
        assertEquals(0, ChatInputStyles.commandCodeLength("a `b`"));
        assertTrue(ChatInputStyles.isCode(
                ChatInputStyles.layout("/msg Bilbo "), 10));
        assertArrayEquals(ChatMarkdown.layout("a **b**"),
                ChatInputStyles.layout("a **b**"));
        assertNull(ChatInputStyles.layout("hello"));
    }
}
