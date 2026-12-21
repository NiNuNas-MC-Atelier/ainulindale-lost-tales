package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatNames;
import com.ninuna.losttales.chat.ChatNarrator;
import com.ninuna.losttales.chat.emoji.ChatEmoji;
import com.ninuna.losttales.network.packet.ChatPacketFixtures;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import com.ninuna.losttales.util.LostTalesWords;
import java.util.List;
import java.util.UUID;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public final class ChatLineWrapperTest {
    private static final char SECTION = 167;

    private static final ChatLineWrapper.TextMetrics METRICS =
            new ChatLineWrapper.TextMetrics() {
                @Override
                public int width(String text) {
                    int width = 0;
                    boolean bold = false;
                    for (int index = 0; index < text.length(); index++) {
                        char character = text.charAt(index);
                        if (character == SECTION
                                && index + 1 < text.length()) {
                            char code = Character.toLowerCase(
                                    text.charAt(index + 1));
                            index++;
                            if (code == 'l') {
                                bold = true;
                            } else if (code == 'r'
                                    || (code >= '0' && code <= '9')
                                    || (code >= 'a' && code <= 'f')) {
                                bold = false;
                            }
                            continue;
                        }
                        width += bold ? 7 : 6;
                    }
                    return width;
                }
            };

    private static ChatComponentText text(String value) {
        ChatComponentText component = new ChatComponentText(value);
        component.setChatStyle(new ChatStyle().setColor(
                EnumChatFormatting.WHITE));
        return component;
    }

    private static ChatComponentText line(String prefix, String body) {
        ChatComponentText root = new ChatComponentText("");
        root.appendSibling(ChatPrefixMarker.channel(
                text("Global: "), 0x00FF00));
        root.appendSibling(text(prefix));
        root.appendSibling(ChatLayoutMarker.anchor());
        root.appendSibling(text(body));
        return root;
    }

    @Test
    public void eachStateReservesOnlyTheHeaderRunsItDraws() {
        List<IChatComponent> closed = ChatLineWrapper.wrap(METRICS,
                line("<N> ", "aaa bbb ccc ddd"), 150, false, 1.0F, 1.0F, 1.0F, null);
        List<IChatComponent> open = ChatLineWrapper.wrap(METRICS,
                line("<N> ", "aaa bbb ccc ddd"), 150, true, 1.0F, 1.0F, 1.0F, null);
        assertEquals(2, closed.size());
        assertEquals(1, open.size());
        assertEquals(0, indentOf(closed.get(1), false));
    }

    private static String plain(IChatComponent line) {
        StringBuilder plain = new StringBuilder();
        for (Object value : line) {
            plain.append(((IChatComponent)value).getUnformattedTextForChat());
        }
        return plain.toString();
    }

    private static int indentOf(IChatComponent line, boolean chatOpen) {
        for (Object value : line) {
            ChatLayoutMarker.Data data =
                    ChatLayoutMarker.decode((IChatComponent)value);
            if (data != null && !data.anchor
                    && data != ChatLayoutMarker.Data.HEADER
                    && data != ChatLayoutMarker.Data.BODY_ROW) {
                return data.indent(chatOpen);
            }
        }
        return -1;
    }

    @Test
    public void reactionsStandOnARowOfTheirOwnUnderTheWords() {
        ChatComponentText root = new ChatComponentText("");
        root.appendSibling(ChatLayoutMarker.anchor());
        root.appendSibling(text("<N>"));
        root.appendSibling(ChatLayoutMarker.bodyBreak(0xFFFFFF));
        root.appendSibling(text("hello"));
        root.appendSibling(ChatLayoutMarker.rowBreak());
        root.appendSibling(ChatReactionMarker.create(
                com.ninuna.losttales.chat.emoji.ChatEmoji.SMILE.getName(), 3, java.util.Collections.singletonList(ChatReactionMarkerTest.READER),
                12345L, 6));
        root.appendSibling(ChatSpacerMarker.of(ChatReactionMarker.BETWEEN));
        root.appendSibling(ChatReactionMarker.create(
                com.ninuna.losttales.chat.emoji.ChatEmoji.JOY.getName(), 1, java.util.Collections.<java.util.UUID>emptyList(),
                12345L, 6));
        List<IChatComponent> lines = ChatLineWrapper.wrap(METRICS, root, 200,
                true, 1.0F, 1.0F, 1.0F, null);
        assertEquals(3, lines.size());
        assertFalse(ChatReactionMarker.isReactionRow(lines.get(1)));
        assertTrue(ChatReactionMarker.isReactionRow(lines.get(2)));
        assertEquals(12, indentOf(lines.get(2), true));
        assertEquals(ChatReactionMarker.PAD + ChatReactionMarker.ICON
                + ChatReactionMarker.GAP + 6 + ChatReactionMarker.TRAIL,
                ChatInlineIcons.declaredWidth(ChatReactionMarker.create(
                        com.ninuna.losttales.chat.emoji.ChatEmoji.SMILE.getName(), 3,
                        java.util.Collections.singletonList(ChatReactionMarkerTest.READER), 12345L, 6)));
    }

    @Test
    public void linesWithoutAnAnchorAreLeftToVanilla() {
        ChatComponentText vanilla = new ChatComponentText("hello world");
        assertNull(ChatLineWrapper.wrap(METRICS, vanilla, 100, false, 1.0F, 1.0F, 1.0F, null));
    }

    @Test
    public void continuationLinesIndentUnderTheBodyInBothChatStates() {
        List<IChatComponent> lines = ChatLineWrapper.wrap(METRICS,
                line("<Name> ", "one two three four five six"), 150, false, 1.0F, 1.0F, 1.0F, null);
        assertNotNull(lines);
        assertEquals(2, lines.size());
        assertEquals("Global: <Name> one two", plain(lines.get(0)));
        assertEquals("three four five six", plain(lines.get(1)));
        assertEquals(-1, indentOf(lines.get(0), false));
        assertEquals(0, indentOf(lines.get(1), false));
        assertEquals(42, indentOf(lines.get(1), true));
        assertTrue(90 + METRICS.width("one two") <= 150);
        assertTrue(90 + METRICS.width("one two three") > 150);
        assertTrue(METRICS.width("three four five six") <= 150);
    }

    @Test
    public void theOpenLayoutGivesTheChannelPrefixWidthToTheBody() {
        List<IChatComponent> closed = ChatLineWrapper.wrap(METRICS,
                line("<Name> ", "one two three four five six"), 150, false, 1.0F, 1.0F, 1.0F, null);
        List<IChatComponent> open = ChatLineWrapper.wrap(METRICS,
                line("<Name> ", "one two three four five six"), 150, true, 1.0F, 1.0F, 1.0F, null);
        assertNotNull(open);
        assertEquals("Global: <Name> one two", plain(closed.get(0)));
        assertEquals("Global: <Name> one two three four",
                plain(open.get(0)));
        assertEquals(2, open.size());
        assertEquals("five six", plain(open.get(1)));
        assertEquals(42, indentOf(open.get(1), true));
        assertEquals(0, indentOf(open.get(1), false));
        assertTrue(42 + METRICS.width("one two three four") <= 150);
        assertTrue(42 + METRICS.width("one two three four five") > 150);
    }

    @Test
    public void breakSpacesAreDroppedAndNeverInsertedAsText() {
        List<IChatComponent> lines = ChatLineWrapper.wrap(METRICS,
                line("<N> ", "aaaa bbbb cccc dddd eeee"), 140, false, 1.0F, 1.0F, 1.0F, null);
        assertEquals(2, lines.size());
        assertEquals("Global: <N> aaaa bbbb", plain(lines.get(0)));
        assertFalse(plain(lines.get(1)).startsWith(" "));
        assertEquals("cccc dddd eeee", plain(lines.get(1)));
    }

    @Test
    public void unbrokenTextIsCutSoLayoutAlwaysAdvances() {
        StringBuilder word = new StringBuilder();
        for (int index = 0; index < 60; index++) {
            word.append('x');
        }
        List<IChatComponent> lines = ChatLineWrapper.wrap(METRICS,
                line("<N> ", word.toString()), 120, false, 1.0F, 1.0F, 1.0F, null);
        assertTrue(lines.size() > 1);
        StringBuilder joined = new StringBuilder();
        for (IChatComponent line : lines) {
            joined.append(plain(line));
        }
        assertEquals("Global: <N> " + word, joined.toString());
        assertTrue(plain(lines.get(1)).length() > 0);
    }

    @Test
    public void activeFormattingSurvivesASplit() {
        String body = SECTION + "6gold " + SECTION + "lbold words that wrap";
        List<IChatComponent> lines = ChatLineWrapper.wrap(METRICS,
                line("<N> ", body), 130, false, 1.0F, 1.0F, 1.0F, null);
        assertTrue(lines.size() > 1);
        assertEquals("Global: <N> " + SECTION + "6gold " + SECTION + "lbold",
                plain(lines.get(0)));
        String second = plain(lines.get(1));
        assertTrue(second.startsWith(SECTION + "6" + SECTION + "lwords"));
        assertEquals(SECTION + "6" + SECTION + "l",
                ChatLineWrapper.activeFormatting(body));
        assertEquals("", ChatLineWrapper.activeFormatting(
                SECTION + "6x" + SECTION + "r"));
        assertEquals(SECTION + "a", ChatLineWrapper.activeFormatting(
                SECTION + "lx" + SECTION + "a"));
    }

    @Test
    public void formattingCodesCostNoWidth() {
        String plainBody = "abcdef abcdef";
        String codedBody = SECTION + "6abcdef " + SECTION + "cabcdef";
        List<IChatComponent> plainLines = ChatLineWrapper.wrap(METRICS,
                line("<N> ", plainBody), 130, false, 1.0F, 1.0F, 1.0F, null);
        List<IChatComponent> codedLines = ChatLineWrapper.wrap(METRICS,
                line("<N> ", codedBody), 130, false, 1.0F, 1.0F, 1.0F, null);
        assertEquals(plainLines.size(), codedLines.size());
    }

    @Test
    public void inlineGlyphsAreAtomicWords() {
        ChatComponentText root = new ChatComponentText("");
        root.appendSibling(text("<N> "));
        root.appendSibling(ChatLayoutMarker.anchor());
        root.appendSibling(text("hello!!"));
        root.appendSibling(ChatEmojiMarker.create(ChatEmoji.SMILE));
        root.appendSibling(text(" there"));
        List<IChatComponent> lines = ChatLineWrapper.wrap(METRICS, root, 76, false, 1.0F, 1.0F, 1.0F, null);
        assertEquals(2, lines.size());
        assertEquals("<N> hello!!", plain(lines.get(0)));
        boolean emojiOnSecond = false;
        for (Object value : lines.get(1)) {
            emojiOnSecond |= ChatEmojiMarker.isMarker((IChatComponent)value);
        }
        assertTrue(emojiOnSecond);
        assertEquals("   there", plain(lines.get(1)));
        assertTrue(ChatEmojiMarker.reservesFullSlot(
                plain(lines.get(1)).replace(" there", "")));
    }

    @Test
    public void aShortLastWordStaysOnAFilledFirstLine() {
        List<IChatComponent> lines = ChatLineWrapper.wrap(METRICS,
                line("<N> ", "abcdef h"), 100, false, 1.0F, 1.0F, 1.0F, null);
        assertEquals(2, lines.size());
        assertEquals("Global: <N> ", plain(lines.get(0)));
        assertEquals("abcdef h", plain(lines.get(1)));
    }

    @Test
    public void aVeryLongPrefixCapsTheIndentAndStartsTheBodyBelow() {
        StringBuilder name = new StringBuilder("<");
        for (int index = 0; index < 14; index++) {
            name.append('n');
        }
        name.append("> ");
        List<IChatComponent> lines = ChatLineWrapper.wrap(METRICS,
                line(name.toString(), "short"), 160, false, 1.0F, 1.0F, 1.0F, null);
        assertEquals(2, lines.size());
        assertEquals("Global: " + name, plain(lines.get(0)));
        assertEquals("short", plain(lines.get(1)));
        assertEquals(0, indentOf(lines.get(1), false));
        assertNull(ChatLineWrapper.wrap(METRICS,
                line(name.toString(), "short"), 100, false, 1.0F, 1.0F, 1.0F, null));
    }

    @Test
    public void realMessagesPutTheirBodyUnderTheirSender() {
        IChatComponent message = build(
                ChatPacketFixtures.line(
                        ChatChannel.GLOBAL, "Arathorn", "Ranger",
                        "The road goes ever on and on, down from the " + "door where it began.")
                        .colors(0x55AA55, 0x336633).skin("losttales:human_ranger_masculine_2").build());
        for (int state = 0; state < 2; state++) {
            boolean chatOpen = state == 1;
            List<IChatComponent> lines = ChatLineWrapper.wrap(METRICS,
                    message, 200, chatOpen, 1.0F, 1.0F, 1.0F, null);
            assertNotNull(lines);
            assertTrue(lines.size() > 2);
            String header = chatOpen ? "Global Chat:   Arathorn"
                    : "Global Chat: <  Arathorn> ";
            assertEquals(header.trim() + " The road goes ever on "
                    + "and on, down from the door where it began.",
                    joinedText(lines));
            assertEquals(header, plain(lines.get(0)));
            assertNull(indentMarker(lines.get(0)));
            assertTrue(plain(lines.get(1)).startsWith(
                    ChatLineMark.SAID.separator));
            assertEquals(-1, indentOf(lines.get(1), chatOpen));
            int separator = METRICS.width(
                    ChatLineMark.SAID.separator);
            for (int index = 2; index < lines.size(); index++) {
                assertEquals(separator,
                        indentOf(lines.get(index), chatOpen));
            }
        }
    }

    @Test
    public void groupedMessagesKeepTheBodyIndentWithoutAHeaderRow() {
        LostTalesChatMessagePacket packet =
                ChatPacketFixtures.line(
                        ChatChannel.GLOBAL, "Arathorn", "Ranger",
                        "and on, down from the door where it began.").colors(0x55AA55, 0x336633)
                        .skin("losttales:human_ranger_masculine_2").build();
        IChatComponent grouped = LostTalesChatPresentation.build(packet,
                ConversationPage.of(ChatChannel.GLOBAL), new int[0], true);
        for (int state = 0; state < 2; state++) {
            boolean chatOpen = state == 1;
            List<IChatComponent> lines = ChatLineWrapper.wrap(METRICS,
                    grouped, 200, chatOpen, 1.0F, 1.0F, 1.0F, null);
            assertNotNull(lines);
            assertEquals("and on, down from the door where it began.",
                    joinedText(lines));
            assertTrue(plain(lines.get(0)).startsWith(
                    ChatLineMark.SAID.separator));
            assertEquals(-1, indentOf(lines.get(0), chatOpen));
            int separator = METRICS.width(
                    ChatLineMark.SAID.separator);
            for (int index = 1; index < lines.size(); index++) {
                assertEquals(separator,
                        indentOf(lines.get(index), chatOpen));
            }
        }
    }

    @Test
    public void commandEchoesOpenTheBodyBehindTheCommandMark() {
        String command = "/losttales mapmarker add a marker with a "
                + "name long enough to wrap around the window";
        IChatComponent line = LostTalesChatPresentation.build(
                ChatPacketFixtures.line(ChatChannel.GLOBAL, "Arathorn", "Ranger", command)
                        .colors(0x55AA55, 0x336633).skin("losttales:human_ranger_masculine_2").build(),
                ConversationPage.of(ChatChannel.GLOBAL), new int[0], false,
                ChatBodyKind.COMMAND);
        for (int state = 0; state < 2; state++) {
            boolean chatOpen = state == 1;
            List<IChatComponent> lines = ChatLineWrapper.wrap(METRICS,
                    line, 200, chatOpen, 1.0F, 1.0F, 1.0F, null);
            assertNotNull(lines);
            assertTrue(lines.size() > 2);
            String header = chatOpen ? "Global Chat:   Arathorn"
                    : "Global Chat: <  Arathorn> ";
            assertEquals(header, plain(lines.get(0)));
            assertTrue(plain(lines.get(1)).startsWith(
                    ChatLineMark.COMMAND.separator + "losttales"));
            assertEquals(-1, indentOf(lines.get(1), chatOpen));
            int separator = METRICS.width(
                    ChatLineMark.COMMAND.separator);
            for (int index = 2; index < lines.size(); index++) {
                assertEquals(separator,
                        indentOf(lines.get(index), chatOpen));
            }
            assertEquals(header.trim() + " " + command.substring(1),
                    joinedText(lines));
            Integer color = null;
            for (Object value : lines.get(1)) {
                IChatComponent part = (IChatComponent)value;
                if (ChatBodyMarker.isMarker(part)) {
                    color = ChatBodyMarker.decode(part);
                    assertEquals(ChatLineMark.COMMAND.separator,
                            part.getUnformattedTextForChat());
                }
            }
            assertEquals(Integer.valueOf(0x336633), color);
        }
    }

    private static String joinedText(List<IChatComponent> lines) {
        StringBuilder joined = new StringBuilder();
        for (IChatComponent line : lines) {
            joined.append(words(line).trim()).append(' ');
        }
        return joined.toString().trim();
    }

    private static String words(IChatComponent line) {
        StringBuilder text = new StringBuilder();
        for (Object value : line) {
            IChatComponent part = (IChatComponent)value;
            if (!ChatBodyMarker.isMarker(part)) {
                text.append(part.getUnformattedTextForChat());
            }
        }
        return text.toString();
    }

    @Test
    public void continuationLinesCarryTheSendersColours() {
        ChatComponentText root = new ChatComponentText("");
        root.appendSibling(ChatPrefixMarker.channel(
                text("Global: "), 0x00FF00));
        ChatComponentText head = text("  ");
        head.setChatStyle(head.getChatStyle().setChatClickEvent(
                new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
                        ChatHeadMarker.encode(UUID.randomUUID(),
                                true, null, "", "hello",
                                0x123456, 0xA94B54))));
        root.appendSibling(head);
        root.appendSibling(ChatLayoutMarker.anchor());
        root.appendSibling(text("one two three four five six"));
        List<IChatComponent> lines = ChatLineWrapper.wrap(METRICS, root, 150, false, 1.0F, 1.0F, 1.0F, null);
        assertNotNull(lines);
        assertTrue(lines.size() > 1);
        for (int index = 1; index < lines.size(); index++) {
            ChatLayoutMarker.Data indent = indentMarker(lines.get(index));
            assertNotNull(indent);
            assertTrue("line " + index + " lost the sender's colours",
                    indent.hasColors());
            assertEquals(0xA94B54, indent.nameColor);
            assertEquals(0x123456, indent.titleColor);
        }
        assertNull(indentMarker(lines.get(0)));
    }

    @Test
    public void theBodyChevronIsDrawnButNeverReadBack() {
        IChatComponent message = build(
                ChatPacketFixtures.line(ChatChannel.GLOBAL, "Arathorn", "Ranger", "Halt.")
                        .colors(0x55AA55, 0x336633).skin("losttales:human_ranger_masculine_2").build());
        List<IChatComponent> lines = ChatLineWrapper.wrap(METRICS,
                message, 400, true, 1.0F, 1.0F, 1.0F, null);
        assertNotNull(lines);
        assertEquals(2, lines.size());
        IChatComponent chevron = null;
        for (Object value : lines.get(1)) {
            if (ChatBodyMarker.isMarker((IChatComponent)value)) {
                chevron = (IChatComponent)value;
            }
        }
        assertNotNull("the body opens with no chevron", chevron);
        assertEquals(ChatLineMark.SAID.separator,
                chevron.getUnformattedTextForChat());
        assertEquals(Integer.valueOf(0x336633),
                ChatBodyMarker.decode(chevron));
        assertEquals("> Halt.", plain(lines.get(1)));
        assertEquals("Halt.", words(lines.get(1)));
        for (Object value : message) {
            assertFalse(ChatBodyMarker.isMarker((IChatComponent)value));
        }
    }

    @Test
    public void anActionStandsUnderTheNarrator() {
        IChatComponent message = build(
                ChatPacketFixtures.line(ChatChannel.GLOBAL, "Aldric", "Steve",
                        "draws his sword.").colors(0x55AA55, 0x336633).build()
                        .withAction(true));
        for (boolean open : new boolean[] {true, false}) {
            List<IChatComponent> lines = ChatLineWrapper.wrap(METRICS,
                    message, 400, open, 1.0F, 1.0F, 1.0F, null);
            assertNotNull(lines);
            assertEquals(2, lines.size());
            IChatComponent header = lines.get(0);
            assertTrue(ChatLayoutMarker.isHeaderRow(header));
            assertTrue(words(header), words(header).contains(
                    ChatNames.narrator(LostTalesWords.LANG)));
            assertFalse(words(header), words(header).contains("Aldric"));
            ChatHeadMarker.Data head = ChatHeadMarker.of(header);
            assertNotNull(head);
            assertTrue(head.voiced);
            assertTrue(head.isNarrator());
            assertEquals(open, head.avatar);
            IChatComponent row = lines.get(1);
            assertTrue(ChatLayoutMarker.isBodyRow(row));
            assertTrue(words(row), words(row).endsWith(
                    "Aldric draws his sword."));
            boolean spanEnds = false;
            Integer markColour = null;
            for (Object value : row) {
                IChatComponent part = (IChatComponent)value;
                String text = part.getUnformattedTextForChat();
                if (ChatBodyMarker.isMarker(part)) {
                    assertEquals(ChatLineMark.ACTION.separator, text);
                    markColour = ChatBodyMarker.decode(part);
                    continue;
                }
                spanEnds |= ChatLayoutMarker.isSpanEnd(part);
                if (text.trim().length() > 0 && ("Aldric".equals(text)
                        || text.contains("sword"))) {
                    assertTrue(text, part.getChatStyle().getItalic());
                }
            }
            assertTrue(spanEnds);
            assertEquals(Integer.valueOf(ChatNarrator.color() & 0xFFFFFF),
                    markColour);
        }
    }

    @Test
    public void aHeadlessLineCarriesNoColours() {
        List<IChatComponent> lines = ChatLineWrapper.wrap(METRICS,
                line("<Name> ", "one two three four five six"), 150, false, 1.0F, 1.0F, 1.0F, null);
        assertNotNull(lines);
        ChatLayoutMarker.Data indent = indentMarker(lines.get(1));
        assertNotNull(indent);
        assertFalse(indent.hasColors());
    }

    private static ChatLayoutMarker.Data indentMarker(IChatComponent line) {
        for (Object value : line) {
            ChatLayoutMarker.Data data =
                    ChatLayoutMarker.decode((IChatComponent)value);
            if (data != null && !data.anchor
                    && data != ChatLayoutMarker.Data.HEADER
                    && data != ChatLayoutMarker.Data.BODY_ROW) {
                return data;
            }
        }
        return null;
    }

    @Test
    public void anOpenWindowStandsTheHeadAsTheAvatarAndDropsTheBrackets() {
        IChatComponent message = build(
                ChatPacketFixtures.line(ChatChannel.GLOBAL, "Arathorn", "Ranger", "Well met.")
                        .colors(0x55AA55, 0x336633).skin("losttales:human_ranger_masculine_2").build());
        List<IChatComponent> open = ChatLineWrapper.wrap(METRICS,
                message, 200, true, 1.0F, 1.0F, 1.0F, null);
        ChatHeadMarker.Data avatar = ChatAvatar.of(open.get(0));
        assertNotNull(avatar);
        assertTrue(avatar.avatar);
        assertEquals(0x336633, avatar.nameColor);
        int headIndex = ChatAvatar.headIndex(open.get(0));
        assertTrue(headIndex >= 0);
        for (Object value : open.get(0)) {
            IChatComponent part = (IChatComponent)value;
            String text = part.getUnformattedTextForChat().trim();
            assertTrue("no bracket in the open window: " + text,
                    !text.equals("<") && !text.equals(">"));
            assertTrue(ChatSpacerMarker.decode(part) < 0);
            if (ChatHeadMarker.decode(part) != null) {
                assertEquals(0, ChatLineWrapper.partWidth(METRICS, part));
            }
        }
        List<IChatComponent> feed = ChatLineWrapper.wrap(METRICS,
                message, 200, false, 1.0F, 1.0F, 1.0F, null);
        assertEquals(null, ChatAvatar.of(feed.get(0)));
        assertEquals("Global Chat: <  Arathorn> ", plain(feed.get(0)));
    }

    @Test
    public void anOpenWindowsNameRowEndsOnItsTime() {
        LostTalesChatMessagePacket packet = ChatPacketFixtures.line(
                ChatChannel.GLOBAL, "Arathorn", "Ranger", "Well met.").colors(0x55AA55, 0x336633)
                .skin("losttales:human_ranger_masculine_2").build();
        IChatComponent message = build(packet);
        IChatComponent stamp = ChatStampMarker.of("9:54 PM", 30);
        List<IChatComponent> open = ChatLineWrapper.wrap(METRICS, message,
                200, true, 1.0F, 1.0F, 1.0F, stamp);
        assertTrue(ChatLayoutMarker.isHeaderRow(open.get(0)));
        List<IChatComponent> header = runs(open.get(0));
        int at = stampAt(header);
        assertTrue(at > 0);
        assertEquals(METRICS.width(" "),
                ChatSpacerMarker.decode(header.get(at - 1)));
        assertEquals("9:54 PM", ChatStampMarker.textOf(header.get(at)));
        assertEquals(30, ChatLineWrapper.partWidth(METRICS,
                header.get(at)));
        for (int row = 1; row < open.size(); row++) {
            assertEquals(-1, stampAt(runs(open.get(row))));
        }
        for (IChatComponent row : ChatLineWrapper.wrap(METRICS, message,
                200, false, 1.0F, 1.0F, 1.0F, stamp)) {
            assertEquals(-1, stampAt(runs(row)));
        }
        IChatComponent grouped = LostTalesChatPresentation.build(packet,
                ConversationPage.of(ChatChannel.GLOBAL), new int[0], true);
        for (IChatComponent row : ChatLineWrapper.wrap(METRICS, grouped,
                200, true, 1.0F, 1.0F, 1.0F, stamp)) {
            assertEquals(-1, stampAt(runs(row)));
        }
    }

    @Test
    public void aTimeWithNoRoomBesideTheNameTakesARowOfItsOwn() {
        IChatComponent message = build(
                ChatPacketFixtures.line(ChatChannel.GLOBAL, "Arathorn", "Ranger", "Well met.")
                        .colors(0x55AA55, 0x336633).skin("losttales:human_ranger_masculine_2").build());
        List<IChatComponent> open = ChatLineWrapper.wrap(METRICS, message,
                80, true, 1.0F, 1.0F, 1.0F, ChatStampMarker.of("9:54 PM", 30));
        assertEquals(-1, stampAt(runs(open.get(0))));
        assertTrue(stampAt(runs(open.get(1))) >= 0);
        assertTrue(ChatLayoutMarker.isHeaderRow(open.get(1)));
        assertEquals("Well met.", words(open.get(2)));
    }

    private static List<IChatComponent> runs(IChatComponent row) {
        List<IChatComponent> runs = new java.util.ArrayList<IChatComponent>();
        for (Object value : row) {
            runs.add((IChatComponent)value);
        }
        return runs;
    }

    private static int stampAt(List<IChatComponent> runs) {
        for (int index = 0; index < runs.size(); index++) {
            if (ChatStampMarker.isMarker(runs.get(index))) {
                return index;
            }
        }
        return -1;
    }

    @Test
    public void anOpenWindowsQuoteKeepsTheChevronBeforeTheQuotedWords() {
        ChatComponentText root = new ChatComponentText("");
        root.appendSibling(ChatReplyMarker.apply(text("<"), 0x336633, 7L));
        root.appendSibling(ChatReplyMarker.apply(text("Beren"), 0x336633, 7L));
        root.appendSibling(ChatSpacerMarker.of(ChatInlineIcons.NAME_GAP - 1));
        root.appendSibling(ChatReplyMarker.apply(text("> "), 0x336633, 7L));
        root.appendSibling(ChatReplyMarker.apply(text("Where to?"), 0xFCECD1,
                7L));
        root.appendSibling(ChatLayoutMarker.lineBreak());
        root.appendSibling(ChatLayoutMarker.anchor());
        root.appendSibling(text("Rivendell."));
        List<IChatComponent> open = ChatLineWrapper.wrap(METRICS, root, 200,
                true, 1.0F, 1.0F, 1.0F, null);
        assertEquals("Beren> Where to?", plain(open.get(0)));
        int spacer = -1;
        for (Object value : open.get(0)) {
            int width = ChatSpacerMarker.decode((IChatComponent)value);
            if (width >= 0) {
                spacer = width;
            }
        }
        assertEquals(METRICS.width(" "), spacer);
        List<IChatComponent> feed = ChatLineWrapper.wrap(METRICS, root, 200,
                false, 1.0F, 1.0F, 1.0F, null);
        assertEquals("<Beren> Where to?", plain(feed.get(0)));
    }

    @Test
    public void anOpenWindowsQuoteStandsPushedRightWithoutItsBubble() {
        ChatComponentText root = new ChatComponentText("");
        root.appendSibling(ChatReplyMarker.applyIcon(text(""), 0x336633, 7L));
        root.appendSibling(ChatReplyMarker.apply(text("<"), 0x336633, 7L));
        root.appendSibling(ChatReplyMarker.apply(text("Beren"), 0x336633, 7L));
        root.appendSibling(ChatReplyMarker.apply(text("> "), 0x336633, 7L));
        root.appendSibling(ChatReplyMarker.apply(text("Where to?"), 0xFCECD1,
                7L));
        root.appendSibling(ChatLayoutMarker.lineBreak());
        root.appendSibling(ChatLayoutMarker.anchor());
        root.appendSibling(text("Rivendell."));
        IChatComponent open = ChatLineWrapper.wrap(METRICS, root, 200, true, 1.0F, 1.0F, 1.0F, null)
                .get(0);
        IChatComponent first = null;
        boolean bubble = false;
        for (Object value : open) {
            IChatComponent part = (IChatComponent)value;
            if (first == null && (part.getUnformattedTextForChat().length() > 0
                    || ChatInlineIcons.declaredWidth(part) >= 0)) {
                first = part;
            }
            bubble |= ChatReplyMarker.isIconSlot(part);
        }
        assertEquals(ChatReplyMarker.OPEN_INDENT, ChatSpacerMarker.decode(first));
        assertFalse(bubble);
        assertEquals(ChatReplyMarker.OPEN_INDENT,
                LostTalesChatVisualStyle.contentStart(open, true));
        boolean feedBubble = false;
        for (Object value : ChatLineWrapper.wrap(METRICS, root, 200, false, 1.0F, 1.0F, 1.0F, null)
                .get(0)) {
            feedBubble |= ChatReplyMarker.isIconSlot((IChatComponent)value);
        }
        assertTrue(feedBubble);
    }

    private static ChatComponentText quoted(String quote, String body) {
        ChatComponentText root = new ChatComponentText("");
        root.appendSibling(text(quote));
        root.appendSibling(ChatLayoutMarker.lineBreak());
        root.appendSibling(ChatPrefixMarker.channel(
                text("Global: "), 0x00FF00));
        root.appendSibling(ChatLayoutMarker.anchor());
        root.appendSibling(text(body));
        return root;
    }

    @Test
    public void aLeadingRowStandsAboveTheMessage() {
        List<IChatComponent> lines = ChatLineWrapper.wrap(METRICS,
                quoted("to Aldric: hello", "answering"), 400, false, 1.0F, 1.0F, 1.0F, null);
        assertNotNull(lines);
        assertEquals(2, lines.size());
        assertEquals("to Aldric: hello", plain(lines.get(0)));
        assertEquals("Global: answering", plain(lines.get(1)));
    }

    // A long quote must not push the answer down the window.
    @Test
    public void aLeadingRowIsCutRatherThanWrapped() {
        StringBuilder quote = new StringBuilder();
        for (int index = 0; index < 200; index++) {
            quote.append('x');
        }
        int width = METRICS.width("xxxxxxxxxx");
        List<IChatComponent> lines = ChatLineWrapper.wrap(METRICS,
                quoted(quote.toString(), "hi"), width, false, 1.0F, 1.0F, 1.0F, null);
        assertNotNull(lines);
        int reach = Math.round(com.ninuna.losttales.gui.style.LostTalesUiFading.REACH);
        String kept = plain(lines.get(0));
        assertTrue(METRICS.width(kept) > width);
        assertTrue(METRICS.width(kept) <= width + reach);
        int[] cut = ChatReplyMarker.cutOf(lines.get(0));
        assertNotNull(cut);
        assertEquals(width, cut[0]);
        assertEquals(METRICS.width(kept), cut[1]);
        assertTrue(plain(lines.get(1)).startsWith("Global: "));
    }

    @Test
    public void aQuoteThatFitsIsNotMarkedCut() {
        int width = METRICS.width("xxxxxxxxxxxxxxxxxxxx");
        List<IChatComponent> lines = ChatLineWrapper.wrap(METRICS,
                quoted("xxxx", "hi"), width, false, 1.0F, 1.0F, 1.0F, null);
        assertNotNull(lines);
        assertNull(ChatReplyMarker.cutOf(lines.get(0)));
    }

    @Test
    public void aLineWithoutABreakIsUnaffected() {
        List<IChatComponent> lines = ChatLineWrapper.wrap(METRICS,
                line("Global: ", "hello"), 400, false, 1.0F, 1.0F, 1.0F, null);
        assertNotNull(lines);
        assertEquals(1, lines.size());
    }

    private static IChatComponent build(LostTalesChatMessagePacket packet) {
        return LostTalesChatPresentation.build(packet,
                LostTalesChatPresentation.fileUnder(packet), new int[0], false);
    }
}
