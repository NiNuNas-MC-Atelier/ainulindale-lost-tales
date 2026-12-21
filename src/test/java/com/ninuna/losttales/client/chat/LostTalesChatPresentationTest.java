package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.TranslatorIsolation;
import com.ninuna.losttales.chat.ChatAccountRole;
import com.ninuna.losttales.chat.ChatRoleFixtures;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatConsoleEvent;
import com.ninuna.losttales.chat.ChatConsoleFixtures;
import com.ninuna.losttales.chat.ChatRoleCatalog;
import com.ninuna.losttales.chat.ChatEpithet;
import com.ninuna.losttales.compat.lotr.LotrCharacterAdapter;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.network.packet.ChatPacketFixtures;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import com.ninuna.losttales.chat.ChatNames;
import com.ninuna.losttales.chat.ChatNarrator;
import com.ninuna.losttales.util.LostTalesWords;
import java.io.ByteArrayInputStream;
import java.nio.charset.Charset;
import java.util.UUID;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.StringTranslate;
import org.junit.After;
import org.junit.Before;
import org.junit.ClassRule;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public final class LostTalesChatPresentationTest {

    @ClassRule
    public static final TranslatorIsolation TRANSLATOR =
            new TranslatorIsolation();

    @Before
    public void setUp() {
        ChatRoleCatalog.install(ChatRoleFixtures.catalogue());
    }

    @After
    public void tearDown() {
        ChatRoleCatalog.resetToBuiltIn();
    }

    @Test
    public void ownLinesAndReplayedOnesNeverChime() {
        ChatLayout.reset();
        try {
            ConversationPage whisper = ConversationPage.whisper("Bilbo", "");
            ConversationPage global = ConversationPage.of(ChatChannel.GLOBAL);
            assertTrue(LostTalesChatPresentation.lineChimes(whisper, false,
                    false, false));
            assertFalse(LostTalesChatPresentation.lineChimes(whisper, false,
                    true, false));
            assertFalse(LostTalesChatPresentation.lineChimes(whisper, true,
                    true, false));
            assertFalse(LostTalesChatPresentation.lineChimes(whisper, false,
                    false, true));
            assertFalse(LostTalesChatPresentation.lineChimes(global, false,
                    false, false));
            assertTrue(LostTalesChatPresentation.lineChimes(global, true,
                    false, false));
            assertFalse(LostTalesChatPresentation.lineChimes(global, true,
                    true, false));
            ChatLayout.setNotification(global, ChatLineChoice.EVERYTHING);
            assertTrue(LostTalesChatPresentation.lineChimes(global, false,
                    false, false));
            assertFalse(LostTalesChatPresentation.lineChimes(global, false,
                    true, false));
            ChatLayout.setNotification(global, ChatLineChoice.NOTHING);
            assertFalse(LostTalesChatPresentation.lineChimes(global, true,
                    false, false));
        } finally {
            ChatLayout.reset();
        }
    }

    @Test
    public void aNarratorLineWearsItsMarkAndItalicWords() {
        LostTalesChatMessagePacket packet = ChatPacketFixtures.line(
                ChatChannel.GLOBAL, ChatNarrator.NAME, "Steve", "the gate falls")
                .colors(0, ChatNarrator.color()).at(123456789L).skin(ChatNarrator.SKIN_ID).build();
        assertTrue(packet.isNarrator());
        IChatComponent message = build(packet);
        boolean marked = false;
        boolean italicWords = false;
        for (Object value : message) {
            IChatComponent part = (IChatComponent) value;
            ChatHeadMarker.Data head = ChatHeadMarker.decode(part);
            if (head != null) {
                marked = head.isNarrator()
                        && head.mark() == ChatHeadMarker.NARRATOR_MARK;
            }
            if ("the gate falls".equals(part.getUnformattedTextForChat())) {
                italicWords = part.getChatStyle().getItalic();
            }
        }
        assertTrue("the head slot holds the Narrator's mark", marked);
        assertTrue("the words are told in italics", italicWords);
    }

    private static Integer replyOf(IChatComponent part) {
        ClickEvent click = part.getChatStyle() == null ? null
                : part.getChatStyle().getChatClickEvent();
        return click != null
                && click.getAction() == ClickEvent.Action.SUGGEST_COMMAND
                && click.getValue() != null
                && click.getValue().startsWith("/msg ")
                ? Integer.valueOf(1) : null;
    }

    @Test
    public void theNameIsTheFirstPartToAnswerAfterTheHead() {
        IChatComponent message = build(
                ChatPacketFixtures.line(ChatChannel.GLOBAL, "Arathorn", "RangerOfTheNorth", "hello")
                        .colors(0x55AA55, 0x336633).at(123456789L).build());
        boolean afterHead = false;
        String firstBefore = null;
        String firstAfter = null;
        for (Object value : message) {
            IChatComponent part = (IChatComponent)value;
            if (ChatHeadMarker.decode(part) != null) {
                afterHead = true;
                continue;
            }
            if (replyOf(part) == null) {
                continue;
            }
            String text = part.getUnformattedTextForChat();
            if (!afterHead && firstBefore == null) {
                firstBefore = text;
            } else if (afterHead && firstAfter == null) {
                firstAfter = text;
            }
        }
        assertEquals("<", firstBefore);
        assertEquals("Arathorn", firstAfter);
    }

    @Test
    public void identityUsesBracketsSpacingAndVanillaReplyAction() {
        LostTalesChatMessagePacket packet =
                ChatPacketFixtures.line(
                        ChatChannel.GLOBAL, "Arathorn", "RangerOfTheNorth", "The road is clear.")
                        .title("Ranger").colors(0x55AA55, 0x336633).at(123456789L)
                        .skin("losttales:human_ranger_masculine_2").build();
        IChatComponent message = build(packet);

        StringBuilder plainText = new StringBuilder();
        ClickEvent reply = null;
        ChatHeadMarker.Data headMarker = null;
        EnumChatFormatting identityColor = null;
        EnumChatFormatting openingBracketColor = null;
        EnumChatFormatting closingBracketColor = null;
        Integer openingBracketRgb = null;
        Integer closingBracketRgb = null;
        for (Object value : message) {
            IChatComponent part = (IChatComponent)value;
            plainText.append(part.getUnformattedTextForChat());
            ChatHeadMarker.Data decoded = ChatHeadMarker.decode(part);
            if (decoded != null) {
                headMarker = decoded;
            }
            if ("Global Chat".equals(part.getUnformattedTextForChat())) {
                assertFalse(part.getChatStyle().getBold());
            }
            if ("Arathorn".equals(part.getUnformattedTextForChat())) {
                reply = part.getChatStyle().getChatClickEvent();
                identityColor = part.getChatStyle().getColor();
            } else if ("<".equals(
                    part.getUnformattedTextForChat())) {
                openingBracketColor = part.getChatStyle().getColor();
                openingBracketRgb = replyOf(part);
            } else if ("> ".equals(
                    part.getUnformattedTextForChat())) {
                closingBracketColor = part.getChatStyle().getColor();
                closingBracketRgb = replyOf(part);
            }
        }

        assertEquals("Global Chat: <  Arathorn, the Ranger> The road is clear.",
                plainText.toString());
        assertNotNull(reply);
        assertEquals(ClickEvent.Action.SUGGEST_COMMAND,
                reply.getAction());
        assertEquals("/msg RangerOfTheNorth ", reply.getValue());
        assertEquals(identityColor, openingBracketColor);
        assertEquals(identityColor, closingBracketColor);
        assertEquals(Integer.valueOf(1), openingBracketRgb);
        assertEquals(Integer.valueOf(1), closingBracketRgb);
        assertNotNull(headMarker);
        IChatComponent markerComponent = null;
        for (Object value : message) {
            IChatComponent part = (IChatComponent)value;
            if (ChatHeadMarker.decode(part) != null) {
                markerComponent = part;
                break;
            }
        }
        assertNotNull(markerComponent);
        assertEquals(Boolean.TRUE,
                markerComponent.getChatStyle().getBold());
        assertEquals("The road is clear.", headMarker.copyText);
        assertEquals("losttales:human_ranger_masculine_2",
                headMarker.skinId);
        assertEquals(0x55AA55, headMarker.titleColor);
        assertEquals(0x336633, headMarker.nameColor);
    }

    @Test
    public void titledNamesFollowLotrNpcNamingAndUntitledNamesAreBare() {
        StringTranslate.inject(new ByteArrayInputStream((
                "lotr.title.farmer=Farmer\n"
                + "lotr.faction.UNALIGNED.name=Unaligned\n").getBytes(
                        Charset.forName("UTF-8"))));
        LostTalesChatMessagePacket titled =
                ChatPacketFixtures.line(ChatChannel.GLOBAL, "Aldric", "Aldric123", "Good harvest.")
                        .title("lotr.title.farmer").colors(0x55AA55, 0x336633).at(123456789L)
                        .faction(LotrCharacterAdapter.UNALIGNED_FACTION_ID)
                        .build();
        ChatTitleMarker.Data marker = null;
        StringBuilder plainText = new StringBuilder();
        for (Object value : build(titled)) {
            IChatComponent part = (IChatComponent)value;
            plainText.append(part.getUnformattedTextForChat());
            ChatTitleMarker.Data decoded = ChatTitleMarker.decode(part);
            if (decoded != null) {
                marker = decoded;
            }
        }
        assertEquals("Global Chat: <  Aldric, the Unaligned Farmer> Good harvest.",
                plainText.toString());
        assertNotNull(marker);
        assertEquals("Unaligned Farmer", marker.epithet);
        assertEquals(0x55AA55, marker.color);

        LostTalesChatMessagePacket untitled =
                ChatPacketFixtures.line(ChatChannel.GLOBAL, "Aldric", "Aldric123", "Good harvest.")
                        .colors(0x55AA55, 0x336633).at(123456789L)
                        .faction(LotrCharacterAdapter.UNALIGNED_FACTION_ID).build();
        plainText.setLength(0);
        for (Object value : build(untitled)) {
            IChatComponent part = (IChatComponent)value;
            plainText.append(part.getUnformattedTextForChat());
            assertFalse(ChatTitleMarker.isMarker(part));
        }
        assertEquals("Global Chat: <  Aldric> Good harvest.",
                plainText.toString());
        assertEquals("Farmer", ChatEpithet.epithet("", "Farmer"));
        assertEquals("Gondor Farmer",
                ChatEpithet.epithet(" Gondor ", "Farmer "));
    }

    @Test
    public void aStrayLineIsAdoptedAsTheClients() {
        net.minecraft.util.ChatComponentText printed =
                new net.minecraft.util.ChatComponentText(
                        "Your game mode has been updated");
        ConversationPage console = ConversationPage.of(ChatChannel.CONSOLE);
        LostTalesChatMessagePacket packet = LostTalesChatPresentation
                .clientPacket(console, printed, 123456789L,
                        com.ninuna.losttales.chat.ChatReplyReference.NONE);
        assertEquals(LostTalesChatMessagePacket.CLIENT_SENDER_ID,
                packet.getSenderId());
        assertEquals("Your game mode has been updated", packet.getMessage());
        assertTrue(packet.isAccountLine());
        IChatComponent line = LostTalesChatPresentation.build(packet,
                console, new int[0], false, ChatBodyKind.ANSWER, printed);
        StringBuilder plainText = new StringBuilder();
        boolean anchor = false;
        boolean head = false;
        Integer prefixColor = null;
        for (Object value : line) {
            IChatComponent part = (IChatComponent)value;
            plainText.append(part.getUnformattedTextForChat());
            anchor |= ChatLayoutMarker.isAnchor(part);
            ChatHeadMarker.Data marker = ChatHeadMarker.decode(part);
            head |= marker != null && marker.isSystemSender()
                    && marker.mark() == com.ninuna.losttales.chat.emoji.ChatEmoji.CONSOLE;
            if (ChatChannel.CONSOLE.getDisplayName().equals(
                    part.getUnformattedTextForChat())) {
                prefixColor = ChatPrefixMarker.decode(part);
            }
        }
        String rendered = plainText.toString();
        assertTrue(rendered, rendered.startsWith(
                ChatChannel.CONSOLE.getDisplayName() + ": "));
        assertTrue(rendered, rendered.endsWith("Your game mode has been updated"));
        assertTrue(anchor);
        assertTrue("the Client wears the console mark for a head", head);
        assertEquals(Integer.valueOf(ChatChannel.CONSOLE.getDisplayColor()),
                prefixColor);
    }

    @Test
    public void theSenderFollowsTheChannelPrefix() {
        LostTalesChatMessagePacket packet =
                ChatPacketFixtures.line(
                        ChatChannel.PROXIMITY, "Arathorn", "RangerOfTheNorth", "Halt.")
                        .colors(0x55AA55, 0x336633).at(123456789L)
                        .skin("losttales:human_ranger_masculine_2").build();
        StringBuilder plainText = new StringBuilder();
        for (Object value : build(packet)) {
            plainText.append(((IChatComponent)value)
                    .getUnformattedTextForChat());
        }

        String rendered = plainText.toString();
        assertTrue(rendered, rendered.startsWith("Proximity Chat: <"));
        assertFalse(rendered.contains(" | "));
        assertTrue(rendered.endsWith(
                "Arathorn> Halt."));
    }

    @Test
    public void factionChannelUsesTheFactionSnapshotColor() {
        String prefix = ClientChatChannelState.displayName(ChatChannel.FACTION);
        assertNotEquals(ChatChannel.FACTION.getDisplayName(), prefix);
        IChatComponent message = build(
                ChatPacketFixtures.line(ChatChannel.FACTION, "Amdir", "Player", "Mae govannen.")
                        .colors(0x778899, 0x245A32).at(123456789L).skin("losttales:elf_high_masculine_0")
                        .build());
        for (Object value : message) {
            IChatComponent part = (IChatComponent)value;
            if (prefix.equals(part.getUnformattedTextForChat())) {
                assertEquals(Integer.valueOf(0x245A32),
                        ChatPrefixMarker.decode(part));
                return;
            }
        }
        throw new AssertionError("Faction channel component missing");
    }


    @Test
    public void shadowFormattingKeepsBoldAdvanceButDropsColors() {
        assertEquals("\u00a7l\u00a7o",
                LostTalesChatVisualStyle.styleCodesOnly(
                        "\u00a7f\u00a7l\u00a7a\u00a7o\u00a7r"));
        assertEquals("\u00a7lFarmer\u00a7o of Bree",
                LostTalesChatVisualStyle.removeColorCodes(
                        "\u00a7f\u00a7lFarmer\u00a7r\u00a7o of Bree\u00a7z"));
    }


    @Test
    public void theBackdropFadeHasNoCornerToRead() {
        float[] weights = LostTalesChatOverlayRenderer.BACKDROP_FADE_WEIGHTS;
        assertTrue("The fade needs steps to be drawn in",
                weights.length > 8);
        assertEquals(1.0F, weights[0], 0.0F);
        assertEquals(0.0F, weights[weights.length - 1], 0.0F);
        float steepest = 0.0F;
        float area = 0.0F;
        for (int step = 0; step + 1 < weights.length; step++) {
            float drop = weights[step] - weights[step + 1];
            assertTrue("The fade never brightens again", drop >= 0.0F);
            steepest = Math.max(steepest, drop);
            area += (weights[step] + weights[step + 1]) / 2.0F;
        }
        area /= weights.length - 1;
        assertEquals(2.0F / 3.0F + (1.0F / 3.0F) / 2.0F, area, 0.01F);
        assertTrue("The fade turns a corner somewhere: " + steepest,
                steepest < 0.2F);
    }


    @Test
    public void ampersandCodesStayLiteral() {
        LostTalesChatMessagePacket packet =
                ChatPacketFixtures.line(
                        ChatChannel.GLOBAL, "Arathorn", "RangerOfTheNorth", "&6gold words")
                        .colors(0x55AA55, 0x336633).at(123456789L)
                        .skin("losttales:human_ranger_masculine_2").build();
        IChatComponent message = build(packet);
        StringBuilder plainText = new StringBuilder();
        ChatHeadMarker.Data marker = null;
        for (Object value : message) {
            IChatComponent part = (IChatComponent)value;
            plainText.append(part.getUnformattedTextForChat());
            if (ChatHeadMarker.decode(part) != null) {
                marker = ChatHeadMarker.decode(part);
            }
        }
        assertTrue(plainText.toString().endsWith("&6gold words"));
        assertFalse(plainText.toString().indexOf('\u00a7') >= 0);
        assertNotNull(marker);
        assertEquals("&6gold words", marker.copyText);
    }

    @Test
    public void pingedLinesAreTrackedBoundedAndCleared() {
        LostTalesChatPresentation.clear();
        LostTalesChatPresentation.markPinged(7);
        assertTrue(LostTalesChatPresentation.isPingedLine(7));
        assertFalse(LostTalesChatPresentation.isPingedLine(8));
        int pinged = LostTalesChatHistoryHooks.MAX_CAPACITY + 50;
        for (int index = 0; index < pinged; index++) {
            LostTalesChatPresentation.markPinged(1000 + index);
        }
        assertFalse(LostTalesChatPresentation.isPingedLine(7));
        assertTrue(LostTalesChatPresentation.isPingedLine(1000 + pinged - 1));
        LostTalesChatPresentation.clear();
        assertFalse(LostTalesChatPresentation.isPingedLine(1000 + pinged - 1));
    }

    @Test
    public void accountLinesWearTheirRolesColourAndNoTag() {
        LostTalesChatMessagePacket tagged = ChatPacketFixtures.line(
                ChatChannel.OOC, "Steve", "Steve", "hello")
                .colors(0xFCECD1, ChatAccountRole.TEAM.getColor()).at(123456789L)
                .roles(ChatRoleFixtures.maskOf(ChatRoleFixtures.OPERATOR, ChatAccountRole.TEAM))
                .build();
        String operatorTag = "[" + ChatRoleFixtures.OPERATOR.getDisplayName() + "]";
        String developerTag = "[" + ChatAccountRole.TEAM.getDisplayName() + "]";
        StringBuilder plain = new StringBuilder();
        Integer openingBracketRgb = null;
        for (Object value : build(tagged)) {
            IChatComponent part = (IChatComponent)value;
            String text = part.getUnformattedTextForChat();
            plain.append(text);
            assertEquals(null, ChatMentionMarker.decode(part));
            if ("<".equals(text)) {
                openingBracketRgb = replyOf(part);
            }
        }
        assertFalse(plain.toString().contains(operatorTag));
        assertFalse(plain.toString().contains(developerTag));
        assertEquals(Integer.valueOf(1), openingBracketRgb);
        assertEquals(ChatAccountRole.TEAM.getColor(),
                markerOf(build(tagged)).nameColor);
    }

    @Test
    public void directMessagesFollowTheCommonIdentityRules() {
        int roles = ChatRoleFixtures.maskOf(ChatRoleFixtures.OPERATOR);
        LostTalesChatMessagePacket whisper =
                ChatPacketFixtures.line(ChatChannel.WHISPER, "Steve", "Steve", "hello")
                        .colors(0xFCECD1, ChatAccountRole.nameColor(roles)).at(123456789L)
                        .partner("Alex").roles(roles).accountLine(true).build();
        String operatorTag = "[" + ChatRoleFixtures.OPERATOR.getDisplayName() + "]";
        StringBuilder plain = new StringBuilder();
        for (Object value : build(whisper)) {
            plain.append(((IChatComponent)value).getUnformattedTextForChat());
        }
        assertFalse(plain.toString().contains(operatorTag));
        assertEquals(ChatRoleFixtures.OPERATOR.getColor(),
                markerOf(build(whisper))
                        .nameColor);

        LostTalesChatMessagePacket asCharacter =
                ChatPacketFixtures.line(ChatChannel.WHISPER, "Aldric", "Steve", "hello")
                        .colors(0xFCECD1, 0x55AA55).at(123456789L).skin("skin").partner("Alex")
                        .accountLine(false).build();
        StringBuilder character = new StringBuilder();
        for (Object value
                : build(asCharacter)) {
            character.append(((IChatComponent)value)
                    .getUnformattedTextForChat());
        }
        assertFalse(character.toString().contains(operatorTag));
        assertTrue(character.toString().contains("Aldric"));
        assertFalse(character.toString().contains("(Steve)"));
        assertEquals(0x55AA55,
                markerOf(build(asCharacter))
                        .nameColor);
    }

    @Test
    public void markupStylesTheBodyAndDropsItsMarkers() {
        IChatComponent message = build(
                ChatPacketFixtures.line(
                        ChatChannel.GLOBAL, "Aldric", "Steve", "a **bold** and `code` word")
                        .colors(0x55AA55, 0x336633).at(123456789L).build());
        StringBuilder body = new StringBuilder();
        boolean sawBold = false;
        boolean sawCode = false;
        boolean started = false;
        for (Object value : message) {
            IChatComponent part = (IChatComponent)value;
            String text = part.getUnformattedTextForChat();
            if ("> ".equals(text)) {
                started = true;
                continue;
            }
            if (!started) {
                continue;
            }
            body.append(text);
            if ("bold".equals(text)) {
                sawBold = Boolean.TRUE.equals(
                        part.getChatStyle().getBold());
            }
            if ("code".equals(text)) {
                sawCode = Boolean.TRUE.equals(
                        part.getChatStyle().getItalic())
                        && Integer.valueOf(
                                LostTalesChatVisualStyle.asideRgb())
                                .equals(ChatColorMarker.decode(part));
            }
        }
        assertEquals("a bold and code word", body.toString());
        assertTrue("bold run is not bold", sawBold);
        assertTrue("code run is not marked", sawCode);
    }

    @Test
    public void commandEchoesShareTheHeaderAndKeepTheBodyVerbatim() {
        boolean originalEmojis = LostTalesConfig.enableChatEmojis;
        LostTalesConfig.enableChatEmojis = true;
        try {
            String command = "/losttales hud **bold** :smile: @Arathorn";
            LostTalesChatMessagePacket packet =
                    ChatPacketFixtures.line(
                            ChatChannel.GLOBAL, "Arathorn", "RangerOfTheNorth", command)
                            .colors(0x55AA55, 0x336633).at(123456789L)
                            .skin("losttales:human_ranger_masculine_2").build();
            IChatComponent said = LostTalesChatPresentation.build(packet,
                    ConversationPage.of(ChatChannel.GLOBAL), new int[0], false,
                    ChatBodyKind.MESSAGE);
            IChatComponent used = LostTalesChatPresentation.build(packet,
                    ConversationPage.of(ChatChannel.GLOBAL), new int[0], false,
                    ChatBodyKind.COMMAND);

            assertEquals(headerOf(said), headerOf(used));
            assertEquals("Global Chat: <  Arathorn> ", headerOf(used));

            java.util.List<IChatComponent> body = bodyOf(used);
            assertEquals(1, body.size());
            assertEquals(command.substring(1),
                    body.get(0).getUnformattedTextForChat());
            assertTrue(body.get(0).getChatStyle().getItalic());
            assertEquals(Integer.valueOf(LostTalesChatVisualStyle.asideRgb()),
                    ChatColorMarker.decode(body.get(0)));
            assertTrue(bodyOf(said).size() > 1);

            IChatComponent grouped = LostTalesChatPresentation.build(
                    packet, ConversationPage.of(ChatChannel.GLOBAL), new int[0], true,
                    ChatBodyKind.COMMAND);
            assertEquals("", headerOf(grouped));
            assertEquals(1, bodyOf(grouped).size());
            assertEquals(command.substring(1),
                    bodyOf(grouped).get(0).getUnformattedTextForChat());
        } finally {
            LostTalesConfig.enableChatEmojis = originalEmojis;
        }
    }

    @Test
    public void aQuotedCommandIsInlineCode() {
        LostTalesChatMessagePacket answer = ChatPacketFixtures.line(
                ChatChannel.GLOBAL, "Arathorn", "RangerOfTheNorth", "Done.")
                .colors(0x55AA55, 0x336633).at(123456789L).skin("losttales:human_ranger_masculine_2")
                .build();
        IChatComponent command = quoteWordsOf(answer.withReply(
                com.ninuna.losttales.chat.ChatReplyReference.unanchored(
                        "Player125", "/clear", 0xAA5555)));
        assertEquals("clear", command.getUnformattedTextForChat());
        assertTrue(command.getChatStyle().getItalic());
        assertEquals(Integer.valueOf(LostTalesChatVisualStyle.asideRgb()),
                ChatReplyMarker.colorOf(command));

        IChatComponent words = quoteWordsOf(answer.withReply(
                com.ninuna.losttales.chat.ChatReplyReference.unanchored(
                        "Player125", "hello /there", 0xAA5555)));
        assertEquals("hello /there", words.getUnformattedTextForChat());
        assertFalse(words.getChatStyle().getItalic());
        assertEquals(Integer.valueOf(
                LostTalesColors.rgb(LostTalesColors.HUD_LABEL)),
                ChatReplyMarker.colorOf(words));
    }

    private static IChatComponent quoteWordsOf(
            LostTalesChatMessagePacket packet) {
        IChatComponent line = LostTalesChatPresentation.build(packet,
                ConversationPage.of(ChatChannel.GLOBAL), new int[0], false,
                ChatBodyKind.MESSAGE);
        IChatComponent words = null;
        for (Object value : line) {
            IChatComponent part = (IChatComponent)value;
            if (ChatLayoutMarker.isLineBreak(part)) {
                return words;
            }
            if (ChatReplyMarker.isMarker(part)) {
                words = part;
            }
        }
        return null;
    }

    @Test
    public void consoleEntriesEndWithAFullStop() {
        assertEquals("Server started.",
                LostTalesChatPresentation.asSentence("Server started"));
        assertEquals("changed server settings: [a, b].",
                LostTalesChatPresentation.asSentence(
                        "changed server settings: [a, b]"));
        assertEquals("Server stopped.",
                LostTalesChatPresentation.asSentence("Server stopped. "));
        assertEquals("Really?",
                LostTalesChatPresentation.asSentence("Really?"));
        assertEquals("", LostTalesChatPresentation.asSentence(""));
        assertEquals("", LostTalesChatPresentation.asSentence(null));
    }

    @Test
    public void theServersOwnWordsReadInTheJoinYellow() {
        for (ChatConsoleEvent.Kind kind : new ChatConsoleEvent.Kind[] {
                ChatConsoleEvent.Kind.SERVER, ChatConsoleEvent.Kind.MODERATION,
                ChatConsoleEvent.Kind.CONFIG}) {
            assertEquals(kind.name(), EnumChatFormatting.YELLOW,
                    LostTalesChatPresentation.consoleWordsColour(consoleEntry(
                            kind, ChatConsoleEvent.Severity.NOTICE)));
        }
        assertEquals(EnumChatFormatting.RED,
                LostTalesChatPresentation.consoleWordsColour(consoleEntry(
                        ChatConsoleEvent.Kind.WARNING,
                        ChatConsoleEvent.Severity.WARNING)));
        assertEquals(EnumChatFormatting.RED,
                LostTalesChatPresentation.consoleWordsColour(consoleEntry(
                        ChatConsoleEvent.Kind.CONFIG,
                        ChatConsoleEvent.Severity.WARNING)));
    }

    private static ChatConsoleEvent consoleEntry(ChatConsoleEvent.Kind kind,
                                                 ChatConsoleEvent.Severity severity) {
        return ChatConsoleFixtures.entry(1L, 0L, kind, severity, "Server", "Server started");
    }

    @Test
    public void aReplyToThisPlayersLinePingsThem() {
        UUID player = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        com.ninuna.losttales.chat.ChatReplyReference toPlayer =
                com.ninuna.losttales.chat.ChatReplyReference.of(1234L,
                        "Arathorn", "hello").withHead(player, true, "");
        assertTrue(LostTalesChatPresentation.repliesTo(toPlayer, player));
        com.ninuna.losttales.chat.ChatReplyReference toOther =
                com.ninuna.losttales.chat.ChatReplyReference.of(1234L,
                        "Legolas", "hello").withHead(other, true, "");
        assertFalse(LostTalesChatPresentation.repliesTo(toOther, player));
        assertTrue(LostTalesChatPresentation.repliesTo(toOther, other));
        assertFalse(LostTalesChatPresentation.repliesTo(
                com.ninuna.losttales.chat.ChatReplyReference.NONE, player));
        assertFalse(LostTalesChatPresentation.repliesTo(
                com.ninuna.losttales.chat.ChatReplyReference.of(99L,
                        "Arathorn", "hello"), player));
    }

    @Test
    public void aForwardPingsNobody() {
        UUID player = UUID.randomUUID();
        com.ninuna.losttales.chat.ChatReplyReference forward =
                com.ninuna.losttales.chat.ChatReplyReference.forward(1234L,
                        "Arathorn", 0, "#ooc/1234").withHead(player, true, "");
        assertFalse(LostTalesChatPresentation.repliesTo(forward, player));
    }

    @Test
    public void aConsoleEntrysActorIsAlwaysAMention() {
        boolean[] mentioned = new boolean[1];
        IChatComponent actor = LostTalesChatPresentation.actorMention(
                java.util.Collections.<String>emptyList(), "Player531",
                null, mentioned);
        assertEquals("@Player531", actor.getUnformattedTextForChat());
        ChatMentionMarker.Data marker = ChatMentionMarker.decode(actor);
        assertNotNull(marker);
        assertEquals("Player531", marker.account);
        assertFalse(mentioned[0]);
        IChatComponent own = LostTalesChatPresentation.actorMention(
                java.util.Arrays.asList("Player531"), "Player531", null,
                mentioned);
        assertEquals("@Player531", own.getUnformattedTextForChat());
        assertTrue(mentioned[0]);
        IChatComponent server = LostTalesChatPresentation.actorMention(
                java.util.Collections.<String>emptyList(), "Server", null,
                new boolean[1]);
        assertEquals("the Server in this game's words",
                ChatNames.server(LostTalesWords.LANG), server.getUnformattedTextForChat());
        assertNull(ChatMentionMarker.decode(server));
    }

    @Test
    public void aRecordedActorKeepsTheirCardInTheMentionColour() {
        UUID id = UUID.randomUUID();
        IChatComponent operator = LostTalesChatPresentation.actorMention(
                java.util.Collections.<String>emptyList(), "Player843",
                com.ninuna.losttales.chat.ChatNamedPlayer.account(id,
                        "Player843"), new boolean[1]);
        ChatMentionMarker.Data marker = ChatMentionMarker.decode(operator);
        assertNotNull(marker);
        assertNotNull(marker.recorded);
        assertEquals(id, marker.recorded.getPlayerId());
        assertEquals(ChatMentionColors.PLAYER_RGB, marker.color);
        assertEquals(LostTalesColors.rgb(LostTalesColors.SEAFOAM),
                ChatMentionColors.PLAYER_RGB);
    }

    @Test
    public void aNameFollowsItsChannelsPresentation() {
        com.ninuna.losttales.chat.ChatNamedPlayer steveAsAragorn =
                new com.ninuna.losttales.chat.ChatNamedPlayer(UUID.randomUUID(),
                        "Steve", UUID.randomUUID(), "Aragorn", "");
        IChatComponent actor = LostTalesChatPresentation.actorMention(
                java.util.Collections.<String>emptyList(), "Steve",
                steveAsAragorn, new boolean[1]);
        assertEquals("@Steve", actor.getUnformattedTextForChat());
        java.util.List<com.ninuna.losttales.chat.ChatNamedPlayer> named =
                java.util.Collections.singletonList(steveAsAragorn);
        assertEquals("@Steve", LostTalesChatPresentation.asMentionName("Steve",
                ChatChannel.OOC, java.util.Collections.<String>emptyList(),
                new boolean[1], named).getUnformattedTextForChat());
        assertEquals("@Aragorn", LostTalesChatPresentation.asMentionName("Aragorn",
                ChatChannel.GLOBAL, java.util.Collections.<String>emptyList(),
                new boolean[1], named).getUnformattedTextForChat());
        assertEquals("@Aragorn", LostTalesChatPresentation.asMentionName("Steve",
                ChatChannel.GLOBAL, java.util.Collections.<String>emptyList(),
                new boolean[1], named).getUnformattedTextForChat());
    }

    @Test
    public void anAchievementPingsTheCharacterNotTheAccount() {
        UUID account = UUID.randomUUID();
        UUID aragorn = UUID.randomUUID();
        UUID boromir = UUID.randomUUID();
        com.ninuna.losttales.chat.ChatNamedPlayer asAragorn =
                new com.ninuna.losttales.chat.ChatNamedPlayer(account,
                        "Steve", aragorn, "Aragorn", "");
        com.ninuna.losttales.chat.ChatNamedPlayer asAccount =
                com.ninuna.losttales.chat.ChatNamedPlayer.account(account,
                        "Steve");
        assertTrue(LostTalesChatPresentation.namesIdentity(asAragorn,
                ChatChannel.GLOBAL, account, aragorn, aragorn));
        assertTrue(LostTalesChatPresentation.namesIdentity(asAragorn,
                ChatChannel.GLOBAL, account, boromir, aragorn));
        assertFalse(LostTalesChatPresentation.namesIdentity(asAragorn,
                ChatChannel.GLOBAL, account, boromir, boromir));
        assertFalse(LostTalesChatPresentation.namesIdentity(asAccount,
                ChatChannel.GLOBAL, account, aragorn, aragorn));
        assertTrue(LostTalesChatPresentation.namesIdentity(asAccount,
                ChatChannel.GLOBAL, account, null, null));
        assertTrue(LostTalesChatPresentation.namesIdentity(asAragorn,
                ChatChannel.OOC, account, boromir, boromir));
        assertFalse(LostTalesChatPresentation.namesIdentity(asAragorn,
                ChatChannel.GLOBAL, UUID.randomUUID(), aragorn, aragorn));
    }

    @Test
    public void aRecordedMentionOutlivesItsPlayer() {
        boolean originalPings = LostTalesConfig.enableChatPings;
        LostTalesConfig.enableChatPings = true;
        try {
            UUID player = UUID.randomUUID();
            UUID character = UUID.randomUUID();
            LostTalesChatMessagePacket packet = ChatPacketFixtures.line(
                    ChatChannel.GLOBAL, "Arathorn", "RangerOfTheNorth", "hi @Aragorn and @Nobody")
                    .colors(0x55AA55, 0x336633).at(123456789L).skin("losttales:human_ranger_masculine_2")
                    .build().withNamedPlayers(
                            java.util.Collections.singletonList(
                                    new com.ninuna.losttales.chat
                                            .ChatNamedPlayer(player,
                                                    "Player531", character,
                                                    "Aragorn",
                                                    "human/male/3")));
            IChatComponent aragorn = null;
            IChatComponent nobody = null;
            for (IChatComponent part : bodyOf(LostTalesChatPresentation.build(
                    packet, ConversationPage.of(ChatChannel.GLOBAL), new int[0], false,
                    ChatBodyKind.MESSAGE))) {
                String text = part.getUnformattedTextForChat();
                if ("@Aragorn".equals(text)) {
                    aragorn = part;
                } else if (text.contains("@Nobody")) {
                    nobody = part;
                }
            }
            assertNotNull(aragorn);
            ChatMentionMarker.Data marker = ChatMentionMarker.decode(aragorn);
            assertNotNull(marker);
            assertEquals("Player531", marker.account);
            assertEquals(ChatMentionColors.PLAYER_RGB, marker.color);
            LostTalesChatCard.Target card =
                    LostTalesChatCard.recordedTarget(null,
                            marker.recorded);
            assertEquals(player, card.playerId);
            assertEquals(character, card.characterId);
            assertEquals("human/male/3", card.skinId);
            assertEquals("Aragorn", card.identityName);
            assertEquals("Player531", card.accountName);
            assertEquals(LostTalesColors.rgb(LostTalesColors.HUD_LABEL),
                    card.nameColor);
            assertNotNull(nobody);
            assertNull(ChatMentionMarker.decode(nobody));
        } finally {
            LostTalesConfig.enableChatPings = originalPings;
        }
    }

    private static String headerOf(IChatComponent message) {
        StringBuilder header = new StringBuilder();
        for (Object value : message) {
            IChatComponent part = (IChatComponent)value;
            if (ChatLayoutMarker.isBodyBreak(part)) {
                break;
            }
            header.append(part.getUnformattedTextForChat());
        }
        return header.toString();
    }

    private static java.util.List<IChatComponent> bodyOf(
            IChatComponent message) {
        java.util.List<IChatComponent> body =
                new java.util.ArrayList<IChatComponent>();
        boolean started = false;
        for (Object value : message) {
            IChatComponent part = (IChatComponent)value;
            if (ChatLayoutMarker.isBodyBreak(part)) {
                started = true;
                continue;
            }
            if (started) {
                body.add(part);
            }
        }
        return body;
    }

    private static ChatHeadMarker.Data markerOf(IChatComponent message) {
        for (Object value : message) {
            ChatHeadMarker.Data marker = ChatHeadMarker.decode(
                    (IChatComponent)value);
            if (marker != null) {
                return marker;
            }
        }
        return null;
    }

    private static IChatComponent build(LostTalesChatMessagePacket packet) {
        return LostTalesChatPresentation.build(packet,
                LostTalesChatPresentation.fileUnder(packet), new int[0], false);
    }
}
