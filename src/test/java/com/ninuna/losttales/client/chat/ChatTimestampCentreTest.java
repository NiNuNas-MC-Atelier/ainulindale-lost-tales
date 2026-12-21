package com.ninuna.losttales.client.chat;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.util.ChatComponentText;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public final class ChatTimestampCentreTest {

    private static final int LINE = ChatStackRows.LINE_HEIGHT;

    @Test
    public void aMessageOnOneRowIsStampedWhereItStands() {
        List<ChatLine> lines = list(words(2), words(1));
        ChatStackRows rows = rows(lines);
        assertEquals(0, LostTalesChatOverlayRenderer.messageCentreShift(
                lines, 0, rows, -1));
        assertEquals(0, LostTalesChatOverlayRenderer.messageCentreShift(
                lines, 1, rows, -1));
    }

    @Test
    public void aNameOnItsOwnRowIsStampedOnTheWordsBelowIt() {
        List<ChatLine> lines = list(words(1), name(1), words(0));
        assertEquals(LINE, LostTalesChatOverlayRenderer.messageCentreShift(
                lines, 1, rows(lines), -1));
        List<ChatLine> longer = list(plain(1), plain(1), words(1), name(1));
        assertEquals(LINE * 2, LostTalesChatOverlayRenderer.messageCentreShift(
                longer, 3, rows(longer), -1));
    }

    @Test
    public void aReplyIsStampedOnItsWordsNotOnItsQuoteOrName() {
        List<ChatLine> lines = list(words(1), name(1), plain(1));
        assertEquals(LINE, LostTalesChatOverlayRenderer.messageCentreShift(
                lines, 1, rows(lines), -1));
    }

    @Test
    public void aGroupedLineAndALineWithNoNameAreCentredOnTheirOwnRows() {
        List<ChatLine> grouped = list(plain(1), words(1));
        assertEquals(LINE / 2, LostTalesChatOverlayRenderer.messageCentreShift(
                grouped, 1, rows(grouped), -1));
        List<ChatLine> system = list(plain(1), plain(1));
        assertEquals(LINE / 2, LostTalesChatOverlayRenderer.messageCentreShift(
                system, 1, rows(system), -1));
    }

    @Test
    public void reactionsAreNotTheWords() {
        List<ChatLine> lines = list(reactions(1), words(1), name(1));
        assertEquals(LINE, LostTalesChatOverlayRenderer.messageCentreShift(
                lines, 2, rows(lines), -1));
    }

    @Test
    public void aBlankRowOrAnotherMessageEndsTheSpan() {
        List<ChatLine> lines = list(words(2), spacer(0), name(1));
        assertEquals(0, LostTalesChatOverlayRenderer.messageCentreShift(
                lines, 2, rows(lines), -1));
        List<ChatLine> divided = list(words(1), name(1), words(0));
        assertEquals(LINE, LostTalesChatOverlayRenderer.messageCentreShift(
                divided, 1, rows(divided, 2), 2));
    }

    private static ChatStackRows rows(List<ChatLine> lines) {
        return rows(lines, -1);
    }

    private static ChatStackRows rows(List<ChatLine> lines, int dividerIndex) {
        ChatStackRows rows = new ChatStackRows();
        rows.reset(lines, dividerIndex);
        return rows;
    }

    private static List<ChatLine> list(ChatLine... rows) {
        List<ChatLine> lines = new ArrayList<ChatLine>();
        for (ChatLine row : rows) {
            lines.add(row);
        }
        return lines;
    }

    private static ChatLine words(int id) {
        ChatComponentText row = new ChatComponentText("");
        row.appendSibling(ChatBodyMarker.separator(
                ChatLineMark.SAID.separator, -1));
        row.appendSibling(new ChatComponentText("words"));
        return new ChatLine(0, row, id);
    }

    private static ChatLine name(int id) {
        return new ChatLine(0, new ChatComponentText("<Name>"), id);
    }

    private static ChatLine plain(int id) {
        return new ChatLine(0, new ChatComponentText("x"), id);
    }

    private static ChatLine reactions(int id) {
        ChatComponentText row = new ChatComponentText("");
        row.appendSibling(ChatReactionMarker.create("smile", 1, java.util.Collections.<java.util.UUID>emptyList(), 1L, 6));
        return new ChatLine(0, row, id);
    }

    private static ChatLine spacer(int id) {
        return new ChatLine(0, ChatWindowLines.SPACER, id);
    }
}
