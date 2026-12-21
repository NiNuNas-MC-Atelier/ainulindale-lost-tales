package com.ninuna.losttales.network.packet;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatMessageValidator;
import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.chat.ChatNamedPlayer;
import com.ninuna.losttales.chat.ChatReactionSummary;
import com.ninuna.losttales.chat.ChatReplyReference;
import com.ninuna.losttales.chat.server.ChatMessageIdAllocator;
import com.ninuna.losttales.chat.share.ChatQuestCard;
import com.ninuna.losttales.chat.share.ChatShareKind;
import com.ninuna.losttales.chat.share.ChatShareReference;
import com.ninuna.losttales.chat.share.ChatShareTokenParser;
import com.ninuna.losttales.chat.share.ChatShowcase;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;
import static org.junit.Assert.assertTrue;

public final class LostTalesChatPacketTest {
    private static final UUID READER = new UUID(77L, 77L);

    private static final int IDENTITY_ID_TAIL_BYTES = 1 + 16;

    @Test
    public void sendRequestRoundTripsAndRejectsTrailingData() {
        java.util.UUID fellowship = java.util.UUID.randomUUID();
        LostTalesChatSendPacket original = ChatPacketFixtures.send(ChatChannel.FELLOWSHIP,
                "Meet at the western gate.").to(fellowship.toString()).build();
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        LostTalesChatSendPacket decoded =
                new LostTalesChatSendPacket();
        decoded.fromBytes(buffer);

        assertFalse(decoded.isMalformed());
        assertEquals(ChatChannel.FELLOWSHIP, decoded.getChannel());
        assertEquals("Meet at the western gate.", decoded.getMessage());
        assertEquals(fellowship, decoded.getFellowshipId());
        assertTrue(decoded.getReferences().isEmpty());

        ByteBuf trailing = Unpooled.buffer();
        original.toBytes(trailing);
        trailing.writeByte(1);
        LostTalesChatSendPacket rejected =
                new LostTalesChatSendPacket();
        rejected.fromBytes(trailing);
        assertTrue(rejected.isMalformed());
    }

    @Test
    public void sendRequestCarriesTheAskedForIdentity() {
        assertEquals(LostTalesChatSendPacket.IDENTITY_DEFAULT,
                ChatPacketFixtures.send(ChatChannel.GLOBAL, "hello").build()
                        .getIdentityKind());
        java.util.UUID characterId = java.util.UUID.randomUUID();
        LostTalesChatSendPacket original = ChatPacketFixtures.send(ChatChannel.OOC, "hello")
                .as(LostTalesChatSendPacket.IDENTITY_CHARACTER, characterId).build();
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        LostTalesChatSendPacket decoded = new LostTalesChatSendPacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertEquals(LostTalesChatSendPacket.IDENTITY_CHARACTER,
                decoded.getIdentityKind());
        assertEquals(characterId, decoded.getIdentityCharacterId());

        LostTalesChatSendPacket account = ChatPacketFixtures.send(ChatChannel.GLOBAL, "hello")
                .as(LostTalesChatSendPacket.IDENTITY_ACCOUNT, null).build();
        ByteBuf accountBuffer = Unpooled.buffer();
        account.toBytes(accountBuffer);
        LostTalesChatSendPacket decodedAccount =
                new LostTalesChatSendPacket();
        decodedAccount.fromBytes(accountBuffer);
        assertFalse(decodedAccount.isMalformed());
        assertEquals(LostTalesChatSendPacket.IDENTITY_ACCOUNT,
                decodedAccount.getIdentityKind());
        assertNull(decodedAccount.getIdentityCharacterId());

        ByteBuf badKind = Unpooled.buffer();
        account.toBytes(badKind);
        ByteBuf defaultKind = Unpooled.buffer();
        ChatPacketFixtures.send(ChatChannel.GLOBAL, "hello")
                .as(LostTalesChatSendPacket.IDENTITY_DEFAULT, null).build()
                .toBytes(defaultKind);
        badKind.setByte(onlyDifference(badKind, defaultKind), 9);
        LostTalesChatSendPacket rejected = new LostTalesChatSendPacket();
        rejected.fromBytes(badKind);
        assertTrue(rejected.isMalformed());
    }

    private static int onlyDifference(ByteBuf first, ByteBuf second) {
        assertEquals("the two encodings should be the same length",
                first.writerIndex(), second.writerIndex());
        int found = -1;
        for (int index = 0; index < first.writerIndex(); index++) {
            if (first.getByte(index) != second.getByte(index)) {
                assertEquals("exactly one byte should differ", -1, found);
                found = index;
            }
        }
        assertTrue("no byte differed", found >= 0);
        return found;
    }

    @Test
    public void sendRequestCarriesBoundedShareReferences() {
        LostTalesChatSendPacket original = ChatPacketFixtures.send(
                ChatChannel.GLOBAL, "see [i:Sword] [m:Bree] [q:Road Work]")
                .sharing(Arrays.asList(ChatShareReference.item(4),
                        ChatShareReference.marker("losttales:bree"),
                        ChatShareReference.quest("losttales:road_work")))
                .build();
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        LostTalesChatSendPacket decoded = new LostTalesChatSendPacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertEquals(3, decoded.getReferences().size());
        assertEquals(4, decoded.getReferences().get(0).getSlot());
        assertEquals("losttales:bree",
                decoded.getReferences().get(1).getMarkerId());
        assertEquals(ChatShareKind.MARKER,
                decoded.getReferences().get(1).getKind());
        assertEquals(ChatShareKind.QUEST,
                decoded.getReferences().get(2).getKind());
        assertEquals("losttales:road_work",
                decoded.getReferences().get(2).getQuestReference());

        boolean rejectedSlot = false;
        try {
            ChatShareReference.item(40);
        } catch (IllegalArgumentException expected) {
            rejectedSlot = true;
        }
        assertTrue(rejectedSlot);

        ByteBuf forged = Unpooled.buffer();
        ChatPacketFixtures.send(ChatChannel.GLOBAL, "[i:Sword]").build()
                .toBytes(forged);
        forged.writerIndex(forged.writerIndex() - 1);
        forged.writeByte(1);
        forged.writeByte('i');
        forged.writeByte(77);
        LostTalesChatSendPacket rejected = new LostTalesChatSendPacket();
        rejected.fromBytes(forged);
        assertTrue(rejected.isMalformed());
        assertTrue(rejected.getReferences().isEmpty());
    }

    @Test
    public void presentationCarriesValidatedShowcasesAndRejectsBadOnes() {
        byte[] data = new byte[] {31, -117, 8, 0, 1, 2, 3, 4};
        LostTalesChatMessagePacket original = ChatPacketFixtures.line(
                ChatChannel.OOC, "Steve", "Steve",
                "look [i:Sword] near [m:Bree] [q:Road Work]").at(5L)
                .showcases(Arrays.asList(ChatShowcase.item(0, data),
                        ChatShowcase.marker(1, "losttales:bree",
                                "Bree", "town", "orange", 100,
                                512.5D, -384.0D),
                        ChatShowcase.quest(2, "losttales:road_work",
                                new ChatQuestCard(ChatQuestCard.Source.SERVER,
                                        "Road Work", "regional",
                                        Collections.singletonList(
                                                new ChatQuestCard.Objective(
                                                        "kill_orcs", "kill",
                                                        Collections.singletonMap(
                                                                "group", "hostile"),
                                                        4, 1, false,
                                                        "Defeat 4 orcs")),
                                        Collections.singletonMap(
                                                "experience", "20")),
                                true)))
                .build();
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        LostTalesChatMessagePacket decoded =
                new LostTalesChatMessagePacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertEquals(3, decoded.getShowcases().size());
        assertEquals(ChatShareKind.ITEM,
                decoded.getShowcases().get(0).getKind());
        assertTrue(Arrays.equals(data,
                decoded.getShowcases().get(0).getStackData()));
        ChatShowcase marker = decoded.getShowcases().get(1);
        assertEquals(ChatShareKind.MARKER, marker.getKind());
        assertEquals("losttales:bree", marker.getMarkerId());
        assertEquals("Bree", marker.getMarkerName());
        assertEquals("town", marker.getMarkerIcon());
        assertEquals(100, marker.getMarkerDimension());
        assertEquals(512.5D, marker.getMarkerX(), 0.0D);
        assertEquals(-384.0D, marker.getMarkerZ(), 0.0D);
        ChatShowcase quest = decoded.getShowcases().get(2);
        assertEquals(ChatShareKind.QUEST, quest.getKind());
        assertEquals("losttales:road_work", quest.getQuestReference());
        assertEquals(ChatQuestCard.Source.SERVER,
                quest.getQuestCard().getSource());
        assertEquals("Road Work", quest.getQuestCard().getTitle());
        assertEquals("regional", quest.getQuestCard().getCategory());
        ChatQuestCard.Objective objective =
                quest.getQuestCard().getObjectives().get(0);
        assertEquals("Defeat 4 orcs", objective.getText());
        assertEquals("hostile", objective.getTargets().get("group"));
        assertEquals(4, objective.getCount());
        assertEquals(1, objective.getProgress());
        assertEquals("20", quest.getQuestCard().getRewards().get("experience"));
        assertTrue(quest.isQuestJoinable());

        LostTalesQuestShareJoinPacket join =
                new LostTalesQuestShareJoinPacket(7L, 2);
        ByteBuf joinBytes = Unpooled.buffer();
        join.toBytes(joinBytes);
        LostTalesQuestShareJoinPacket decodedJoin =
                new LostTalesQuestShareJoinPacket();
        decodedJoin.fromBytes(joinBytes);
        ByteBuf encodedAgain = Unpooled.buffer();
        decodedJoin.toBytes(encodedAgain);
        assertEquals(9, encodedAgain.readableBytes());

        boolean rejectedKind = false;
        try {
            ChatPacketFixtures.line(ChatChannel.OOC, "Steve", "Steve", "only [m:Bree]").at(5L)
                    .showcases(Arrays.asList(ChatShowcase.item(0, data))).build();
        } catch (IllegalArgumentException expected) {
            rejectedKind = true;
        }
        assertTrue(rejectedKind);

        boolean rejectedIndex = false;
        try {
            ChatPacketFixtures.line(ChatChannel.OOC, "Steve", "Steve", "only [i:Sword]").at(5L)
                    .showcases(Arrays.asList(ChatShowcase.item(1, data))).build();
        } catch (IllegalArgumentException expected) {
            rejectedIndex = true;
        }
        assertTrue(rejectedIndex);

        boolean rejectedSize = false;
        try {
            ChatShowcase.item(0, new byte[ChatShowcase.MAX_STACK_BYTES + 1]);
        } catch (IllegalArgumentException expected) {
            rejectedSize = true;
        }
        assertTrue(rejectedSize);

        boolean rejectedCoordinate = false;
        try {
            ChatShowcase.marker(0, "id", "Name", "", "", 0,
                    Double.NaN, 0.0D);
        } catch (IllegalArgumentException expected) {
            rejectedCoordinate = true;
        }
        assertTrue(rejectedCoordinate);
    }

    @Test
    public void aMarkerCalledAfterALongNameInManyByteLettersIsShared() {
        StringBuilder placer = new StringBuilder();
        for (int index = 0; index < 64; index++) {
            placer.append('მ');
        }
        String namedAfter = "player:" + placer;
        LostTalesChatMessagePacket original = ChatPacketFixtures.line(
                ChatChannel.OOC, "Steve", "Steve", "near [m:Waystone]").at(5L)
                .showcases(Collections.singletonList(ChatShowcase.marker(0,
                        "losttales:player/lore", "", namedAfter, "shack",
                        "white", 100, 1.0D, 2.0D)))
                .build();
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        LostTalesChatMessagePacket decoded = new LostTalesChatMessagePacket();
        decoded.fromBytes(buffer);

        assertFalse(decoded.isMalformed());
        assertEquals(namedAfter,
                decoded.getShowcases().get(0).getMarkerNamedAfter());
    }

    @Test
    public void aMarkerWithTheLongestNameInManyByteLettersIsShared() {
        StringBuilder name = new StringBuilder();
        for (int index = 0;
             index < com.ninuna.losttales.mapmarker.LostTalesMapMarkerRecord.MAX_NAME_LENGTH;
             index++) {
            name.append('მ');
        }
        LostTalesChatMessagePacket original = ChatPacketFixtures.line(
                ChatChannel.OOC, "Steve", "Steve", "near [m:Waystone]").at(5L)
                .showcases(Collections.singletonList(ChatShowcase.marker(0,
                        "losttales:player/lore", name.toString(), "", "shack",
                        "white", 100, 1.0D, 2.0D)))
                .build();
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        LostTalesChatMessagePacket decoded = new LostTalesChatMessagePacket();
        decoded.fromBytes(buffer);

        assertFalse(decoded.isMalformed());
        assertEquals(name.toString(),
                decoded.getShowcases().get(0).getMarkerName());
    }

    @Test
    public void whisperPacketsCarryTheirTargetAndPartner() {
        LostTalesChatSendPacket send = ChatPacketFixtures.send(ChatChannel.WHISPER, "psst")
                .to(" Steve ").build();
        ByteBuf buffer = Unpooled.buffer();
        send.toBytes(buffer);
        LostTalesChatSendPacket decodedSend = new LostTalesChatSendPacket();
        decodedSend.fromBytes(buffer);
        assertFalse(decodedSend.isMalformed());
        assertEquals("Steve", decodedSend.getTarget());
        assertEquals(ChatChannel.WHISPER, decodedSend.getChannel());
        boolean rejected = false;
        try {
            ChatPacketFixtures.send(ChatChannel.WHISPER, "psst").to("").build();
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }
        assertTrue(rejected);
        assertEquals("", ChatPacketFixtures.send(ChatChannel.OOC, "hi").build()
                .getTarget());

        LostTalesChatMessagePacket message = ChatPacketFixtures.line(
                ChatChannel.WHISPER, "Alex", "Alex", "psst").at(5L).partner("Steve").build();
        buffer = Unpooled.buffer();
        message.toBytes(buffer);
        LostTalesChatMessagePacket decoded = new LostTalesChatMessagePacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertEquals("Steve", decoded.getPartner());
        assertEquals("", ChatPacketFixtures.line(ChatChannel.OOC, "Alex", "Alex", "hi").at(5L)
                .build().getPartner());
    }


    @Test
    public void shareTokensCountAsOneVisibleCharacter() {
        StringBuilder filler = new StringBuilder();
        for (int index = 0;
             index < ChatMessageValidator.MAX_CHARACTERS - 1; index++) {
            filler.append('x');
        }
        String withToken = filler + "[m:Greenway Market]";
        assertEquals(ChatMessageValidator.MAX_CHARACTERS,
                ChatMessageValidator.visibleLength(withToken));
        assertTrue(ChatMessageValidator.isValid(withToken));
        assertFalse(ChatMessageValidator.isValid(withToken + "y"));
        assertTrue(withToken.length() > ChatMessageValidator.MAX_CHARACTERS);
        assertEquals(5, ChatMessageValidator.visibleLength("ab[i:Sword]cd"));

        LostTalesChatSendPacket packet = ChatPacketFixtures.send(ChatChannel.OOC, withToken)
                .sharing(Arrays.asList(ChatShareReference.marker("losttales:x"))).build();
        ByteBuf buffer = Unpooled.buffer();
        packet.toBytes(buffer);
        LostTalesChatSendPacket decoded = new LostTalesChatSendPacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertEquals(withToken, decoded.getMessage());
    }

    private static final int CLIENT_BOUND_PAYLOAD_LIMIT = 32767;

    private static String tokensFor(int count) {
        StringBuilder message = new StringBuilder();
        for (int index = 0; index < count; index++) {
            message.append(index % 2 == 0 ? "[i:item" : "[m:place")
                    .append(index).append("] ");
        }
        return message.toString().trim();
    }

    @Test
    public void messagesCarryAVariableNumberOfInsertions() {
        byte[] data = { 1, 2, 3 };
        for (int count : new int[] { 0, 1, 5,
                ChatShareTokenParser.MAX_TOKENS }) {
            String message = count == 0 ? "nothing shared"
                    : tokensFor(count);
            List<ChatShowcase> showcases = new ArrayList<ChatShowcase>();
            for (int index = 0; index < count; index++) {
                showcases.add(index % 2 == 0
                        ? ChatShowcase.item(index, data)
                        : ChatShowcase.marker(index, "losttales:m" + index,
                                "Place " + index, "star", "gold", 0,
                                index, -index));
            }
            LostTalesChatMessagePacket original =
                    ChatPacketFixtures.line(ChatChannel.GLOBAL, "Aldric", "Steve", message)
                            .showcases(showcases).build();
            ByteBuf buffer = Unpooled.buffer();
            original.toBytes(buffer);
            LostTalesChatMessagePacket decoded =
                    new LostTalesChatMessagePacket();
            decoded.fromBytes(buffer);
            assertFalse(decoded.isMalformed());
            assertEquals(count, decoded.getShowcases().size());
            for (int index = 0; index < count; index++) {
                assertEquals(index,
                        decoded.getShowcases().get(index).getTokenIndex());
                assertEquals(index % 2 == 0 ? ChatShareKind.ITEM
                                : ChatShareKind.MARKER,
                        decoded.getShowcases().get(index).getKind());
            }
        }
    }

    @Test
    public void theLargestRequestFitsTheClientBoundPayload() {
        StringBuilder markerId = new StringBuilder();
        while (markerId.length()
                < ChatShareReference.MAX_MARKER_ID_BYTES) {
            markerId.append('m');
        }
        List<ChatShareReference> references =
                new ArrayList<ChatShareReference>();
        for (int index = 0; index < ChatShareTokenParser.MAX_TOKENS;
                index++) {
            references.add(ChatShareReference.marker(markerId.toString()));
        }
        StringBuilder message =
                new StringBuilder(tokensFor(
                        ChatShareTokenParser.MAX_TOKENS));
        while (ChatMessageValidator.isValid(message.toString() + "x")) {
            message.append('x');
        }
        LostTalesChatSendPacket packet = ChatPacketFixtures.send(
                ChatChannel.OOC, message.toString()).sharing(references)
                .as(LostTalesChatSendPacket.IDENTITY_CHARACTER, UUID.randomUUID()).build();
        ByteBuf buffer = Unpooled.buffer();
        packet.toBytes(buffer);
        assertTrue("request of " + buffer.readableBytes()
                        + " bytes exceeds the payload limit",
                buffer.readableBytes() < CLIENT_BOUND_PAYLOAD_LIMIT);
        LostTalesChatSendPacket decoded = new LostTalesChatSendPacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertEquals(ChatShareTokenParser.MAX_TOKENS,
                decoded.getReferences().size());
    }

    @Test
    public void theDeliveredLineIsBoundedByItsShowcaseBudget() {
        byte[] stack = new byte[ChatShowcase.MAX_STACK_BYTES];
        Arrays.fill(stack, (byte)7);
        List<ChatShowcase> withinBudget = new ArrayList<ChatShowcase>();
        int index = 0;
        while (index < ChatShareTokenParser.MAX_TOKENS
                && ChatShowcase.serializedBytes(withinBudget)
                        + ChatShowcase.item(index, stack).serializedBytes()
                                <= ChatShowcase.MAX_TOTAL_BYTES) {
            withinBudget.add(ChatShowcase.item(index, stack));
            index += 2;
        }
        assertTrue(withinBudget.size() > 1);
        String message = tokensFor(ChatShareTokenParser.MAX_TOKENS);
        LostTalesChatMessagePacket packet = ChatPacketFixtures.line(
                ChatChannel.GLOBAL, "Aldric", "Steve", message).showcases(withinBudget).build();
        ByteBuf buffer = Unpooled.buffer();
        packet.toBytes(buffer);
        assertTrue("delivered line of " + buffer.readableBytes()
                        + " bytes is larger than budgeted",
                buffer.readableBytes() < 32 * 1024);
        LostTalesChatMessagePacket decoded =
                new LostTalesChatMessagePacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertEquals(withinBudget.size(), decoded.getShowcases().size());

        List<ChatShowcase> overBudget =
                new ArrayList<ChatShowcase>(withinBudget);
        overBudget.add(ChatShowcase.item(index, stack));
        try {
            ChatPacketFixtures.line(ChatChannel.GLOBAL, "Aldric", "Steve", message)
                    .showcases(overBudget).build();
            fail("a line over the showcase budget was accepted");
        } catch (IllegalArgumentException expected) {
            assertNotNull(expected);
        }
    }


    @Test
    public void theMessageIdRoundTripsAndIsSharedByBothWhisperCopies() {
        long id = ChatMessageIdAllocator.next();
        LostTalesChatMessagePacket original = ChatPacketFixtures.line(
                ChatChannel.WHISPER, "Steve", "Steve", "hello").partner("Alex").accountLine(true)
                .messageId(id).build();
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        LostTalesChatMessagePacket decoded =
                new LostTalesChatMessagePacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertEquals(id, decoded.getMessageId());

        LostTalesChatMessagePacket other = new LostTalesChatMessagePacket(
                decoded.getChannel(), decoded.getSenderId(),
                decoded.getIdentityName(), decoded.getAccountName(),
                decoded.getTitle(), decoded.getTitleColor(),
                decoded.getNameColor(), decoded.getMessage(),
                decoded.getTimestampMillis(), decoded.getSkinId(),
                decoded.getShowcases(), decoded.getFactionId(), "Steve",
                decoded.getRoles(), decoded.isAccountLine(),
                decoded.getMessageId(), decoded.getReply());
        assertEquals(id, other.getMessageId());
    }

    @Test
    public void anUnnamedLineTravelsWithoutAnId() {
        LostTalesChatMessagePacket original = ChatPacketFixtures.line(
                ChatChannel.GLOBAL, "Aldric", "Steve", "hello").build();
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        LostTalesChatMessagePacket decoded =
                new LostTalesChatMessagePacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertEquals(ChatMessageIds.NONE, decoded.getMessageId());
    }

    @Test
    public void aNegativeIdOffTheWireIsMalformed() {
        LostTalesChatMessagePacket original = ChatPacketFixtures.line(
                ChatChannel.GLOBAL, "Aldric", "Steve", "hello").accountLine(false).messageId(-7L)
                .build();
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        LostTalesChatMessagePacket decoded =
                new LostTalesChatMessagePacket();
        decoded.fromBytes(buffer);
        assertTrue(decoded.isMalformed());
        assertEquals(0, buffer.readableBytes());
    }

    @Test
    public void aReplyCarriesItsQuoteOverTheWire() {
        long original = ChatMessageIdAllocator.next();
        ChatReplyReference reply = ChatReplyReference.of(original, "Aldric",
                "meet me at the gate");
        LostTalesChatMessagePacket packet = new LostTalesChatMessagePacket(
                ChatChannel.GLOBAL, UUID.randomUUID(), "Beren", "Steve", "",
                0xFFFFFF, 0xFFFFFF, "on my way", 1L, "", null, "", "", 0,
                false, ChatMessageIdAllocator.next(), reply);
        ByteBuf buffer = Unpooled.buffer();
        packet.toBytes(buffer);
        LostTalesChatMessagePacket decoded =
                new LostTalesChatMessagePacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertTrue(decoded.getReply().exists());
        assertEquals(original, decoded.getReply().getMessageId());
        assertEquals("Aldric", decoded.getReply().getAuthor());
        assertEquals("meet me at the gate",
                decoded.getReply().getExcerpt());
        assertEquals("a quote told no colour keeps saying so",
                ChatReplyReference.NO_COLOR,
                decoded.getReply().getAuthorColor());
    }

    // A client only holds name colours for accounts. An in-character author is a character, so
    // without this the quote would be the one place that name shows grey.
    @Test
    public void aQuoteCarriesTheAuthorsNameColour() {
        long original = ChatMessageIdAllocator.next();
        ChatReplyReference reply = ChatReplyReference.of(original, "Aldric",
                "meet me at the gate", 0x4A90D9);
        LostTalesChatMessagePacket packet = new LostTalesChatMessagePacket(
                ChatChannel.GLOBAL, UUID.randomUUID(), "Beren", "Steve", "",
                0xFFFFFF, 0xFFFFFF, "on my way", 1L, "", null, "", "", 0,
                false, ChatMessageIdAllocator.next(), reply);
        ByteBuf buffer = Unpooled.buffer();
        packet.toBytes(buffer);
        LostTalesChatMessagePacket decoded =
                new LostTalesChatMessagePacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertEquals(0x4A90D9, decoded.getReply().getAuthorColor());
        assertEquals("Aldric", decoded.getReply().getAuthor());
    }

    @Test
    public void aForwardCarriesItsLinkOverTheWire() {
        long original = ChatMessageIdAllocator.next();
        UUID quoted = UUID.randomUUID();
        ChatReplyReference forward = ChatReplyReference.forward(original,
                "Aldric", 0x4A90D9, "#ooc/" + original)
                .withHead(quoted, false, "skin-7");
        LostTalesChatMessagePacket packet = new LostTalesChatMessagePacket(
                ChatChannel.GLOBAL, UUID.randomUUID(), "Beren", "Steve", "",
                0xFFFFFF, 0xFFFFFF, "meet me at the gate", 1L, "", null, "",
                "", 0, false, ChatMessageIdAllocator.next(), forward);
        ByteBuf buffer = Unpooled.buffer();
        packet.toBytes(buffer);
        LostTalesChatMessagePacket decoded =
                new LostTalesChatMessagePacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertTrue(decoded.getReply().isForward());
        assertEquals("#ooc/" + original, decoded.getReply().getForwardedFrom());
        assertEquals(original, decoded.getReply().getMessageId());
        assertEquals("Aldric", decoded.getReply().getAuthor());
        assertEquals("", decoded.getReply().getExcerpt());
        assertEquals(quoted, decoded.getReply().getSenderId());
        assertTrue(decoded.withMessage("changed").getReply().isForward());
        assertFalse("a forward names a message",
                ChatReplyReference.forward(ChatMessageIds.NONE, "Aldric",
                        0, "#ooc/1").exists());
        assertFalse("a reply is no forward", ChatReplyReference.of(original,
                "Aldric", "hi").isForward());
    }

    @Test
    public void aQuoteCarriesTheQuotedSendersHead() {
        long original = ChatMessageIdAllocator.next();
        UUID quoted = UUID.randomUUID();
        ChatReplyReference reply = ChatReplyReference.of(original, "Aldric",
                "meet me at the gate", 0x4A90D9)
                .withHead(quoted, false, "skin-7");
        LostTalesChatMessagePacket packet = new LostTalesChatMessagePacket(
                ChatChannel.GLOBAL, UUID.randomUUID(), "Beren", "Steve", "",
                0xFFFFFF, 0xFFFFFF, "on my way", 1L, "", null, "", "", 0,
                false, ChatMessageIdAllocator.next(), reply);
        ByteBuf buffer = Unpooled.buffer();
        packet.toBytes(buffer);
        LostTalesChatMessagePacket decoded =
                new LostTalesChatMessagePacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertTrue(decoded.getReply().hasHead());
        assertEquals(quoted, decoded.getReply().getSenderId());
        assertFalse(decoded.getReply().isAccountLine());
        assertEquals("skin-7", decoded.getReply().getSkinId());
        assertEquals(0x4A90D9, decoded.getReply().getAuthorColor());
        assertTrue(decoded.withMessage("changed").getReply().hasHead());
        assertFalse(ChatReplyReference.NONE.withHead(quoted, true, "")
                .hasHead());
    }

    @Test
    public void aServerLineCarriesItsComponentAndNamedPlayers() {
        String json = "{\"translate\":\"chat.type.achievement\","
                + "\"with\":[\"Steve\",{\"translate\":\"achievement.openInventory\","
                + "\"color\":\"green\"}]}";
        UUID steve = UUID.randomUUID();
        UUID aldric = UUID.randomUUID();
        List<ChatNamedPlayer> named = Arrays.asList(
                new ChatNamedPlayer(steve, "Steve", aldric, "Aldric",
                        "human/male/2"),
                new ChatNamedPlayer(UUID.randomUUID(), "Alex", null, "", ""));
        LostTalesChatMessagePacket packet = new LostTalesChatMessagePacket(
                ChatChannel.GLOBAL, LostTalesChatMessagePacket.SERVER_SENDER_ID,
                "Server", "Server", "", 0xFFFFFF, 0xFFFFFF,
                "Steve has just earned the achievement [Taking Inventory]",
                1L, "", null, "", "", 0, true, ChatMessageIdAllocator.next(),
                ChatReplyReference.NONE).withServerBody(json, named);
        ByteBuf buffer = Unpooled.buffer();
        packet.toBytes(buffer);
        LostTalesChatMessagePacket decoded =
                new LostTalesChatMessagePacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertEquals(json, decoded.getBodyJson());
        assertEquals(2, decoded.getNamedPlayers().size());
        assertEquals(new ChatNamedPlayer(steve, "Steve", aldric, "Aldric",
                "human/male/2"), decoded.getNamedPlayers().get(0));
        assertEquals("a nameless identity is the account",
                "Alex", decoded.getNamedPlayers().get(1).getIdentityName());
        assertEquals(json, decoded.withNameColor(0x123456).getBodyJson());
        assertEquals(2, decoded.withScope("").getNamedPlayers().size());

        LostTalesChatMessagePacket player = ChatPacketFixtures.line(
                ChatChannel.GLOBAL, "Beren", "Steve", "hello").build().withServerBody(json, named);
        assertEquals("", player.getBodyJson());
        assertEquals(2, player.getNamedPlayers().size());
        ByteBuf playerBuffer = Unpooled.buffer();
        player.toBytes(playerBuffer);
        LostTalesChatMessagePacket playerDecoded =
                new LostTalesChatMessagePacket();
        playerDecoded.fromBytes(playerBuffer);
        assertFalse(playerDecoded.isMalformed());
        assertEquals("", playerDecoded.getBodyJson());

        StringBuilder huge = new StringBuilder();
        while (huge.length() <= LostTalesChatMessagePacket.MAX_BODY_BYTES) {
            huge.append("{\"text\":\"x\"},");
        }
        assertEquals("", packet.withServerBody(huge.toString(), null)
                .getBodyJson());
    }

    @Test
    public void aLineEndingBeforeItsLastPartsIsMalformed() {
        LostTalesChatMessagePacket packet = ChatPacketFixtures.line(
                ChatChannel.GLOBAL, "Beren", "Steve", "hello").build();
        ByteBuf buffer = Unpooled.buffer();
        packet.toBytes(buffer);
        int tail = 17 + 1 + 1 + 1 + 4 + 4 + 1;
        int quoteBlock = 1 + 1 + 4;
        int[] shortBy = {tail + quoteBlock, tail, 4 + 1, 1};
        for (int cut : shortBy) {
            LostTalesChatMessagePacket decoded =
                    new LostTalesChatMessagePacket();
            decoded.fromBytes(buffer.slice(0, buffer.readableBytes() - cut));
            assertTrue(cut + " bytes short", decoded.isMalformed());
            assertTrue(decoded.getNamedPlayers().isEmpty());
        }
    }

    @Test
    public void aLineCarriesItsReactionsAsItsReaderSeesThem() {
        ChatReactionSummary reactions = new ChatReactionSummary(Arrays.asList(
                new ChatReactionSummary.Reaction("smile", 3, Collections.singletonList(READER),
                        Arrays.asList("Aldric", "Beren")),
                new ChatReactionSummary.Reaction("joy", 1, Collections.<UUID>emptyList(),
                        Arrays.asList("Nori"))));
        LostTalesChatMessagePacket packet = new LostTalesChatMessagePacket(
                ChatChannel.GLOBAL, UUID.randomUUID(), "Beren", "Steve", "",
                0xFFFFFF, 0xFFFFFF, "hello", 1L, "", null, "", "", 0, false,
                ChatMessageIdAllocator.next(), ChatReplyReference.NONE)
                .withReactions(reactions);
        ByteBuf buffer = Unpooled.buffer();
        packet.toBytes(buffer);
        LostTalesChatMessagePacket decoded = new LostTalesChatMessagePacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertEquals(2, decoded.getReactions().getReactions().size());
        ChatReactionSummary.Reaction smile = decoded.getReactions().find("smile");
        assertEquals(3, smile.count);
        assertTrue(smile.mineAs.contains(READER));
        assertEquals(Arrays.asList("Aldric", "Beren"), smile.names);
        assertEquals(1, decoded.withMessage("edited").getReactions()
                .find("joy").count);
    }

    @Test
    public void aReactionRequestNamesAKnownEmojiAndAServerMessage() {
        long id = ChatMessageIdAllocator.next();
        LostTalesChatReactPacket request = new LostTalesChatReactPacket(id,
                "smile", true, LostTalesChatSendPacket.IDENTITY_CHARACTER, READER);
        ByteBuf buffer = Unpooled.buffer();
        request.toBytes(buffer);
        LostTalesChatReactPacket decoded = new LostTalesChatReactPacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertEquals(id, decoded.getMessageId());
        assertEquals("smile", decoded.getEmoji());
        assertTrue(decoded.isAdd());
        assertEquals(LostTalesChatSendPacket.IDENTITY_CHARACTER, decoded.getIdentityKind());
        assertEquals(READER, decoded.getIdentityCharacterId());

        ByteBuf forged = Unpooled.buffer();
        forged.writeLong(id);
        LostTalesPacketCodec.writeUtf8String(forged, "not_an_emoji", 64);
        forged.writeBoolean(true);
        forged.writeByte(LostTalesChatSendPacket.IDENTITY_DEFAULT);
        LostTalesChatReactPacket refused = new LostTalesChatReactPacket();
        refused.fromBytes(forged);
        assertTrue(refused.isMalformed());

        ByteBuf unnamed = Unpooled.buffer();
        unnamed.writeLong(id);
        LostTalesPacketCodec.writeUtf8String(unnamed, "smile", 64);
        unnamed.writeBoolean(true);
        unnamed.writeByte(9);
        LostTalesChatReactPacket wrongKind = new LostTalesChatReactPacket();
        wrongKind.fromBytes(unnamed);
        assertTrue(wrongKind.isMalformed());
    }

    @Test
    public void aReactionSyncRoundTripsAndRefusesAnEmojiTwice() {
        long id = ChatMessageIdAllocator.next();
        ChatReactionSummary reactions = new ChatReactionSummary(Arrays.asList(
                new ChatReactionSummary.Reaction("smile", 2, Collections.<UUID>emptyList(),
                        Arrays.asList("Aldric"))));
        ByteBuf buffer = Unpooled.buffer();
        new LostTalesChatReactionSyncPacket(id, reactions).toBytes(buffer);
        LostTalesChatReactionSyncPacket decoded =
                new LostTalesChatReactionSyncPacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertEquals(id, decoded.getMessageId());
        assertEquals(2, decoded.getReactions().find("smile").count);

        ByteBuf twice = Unpooled.buffer();
        twice.writeLong(id);
        twice.writeInt(2);
        for (int index = 0; index < 2; index++) {
            LostTalesPacketCodec.writeUtf8String(twice, "smile", 64);
            twice.writeInt(1);
            twice.writeBoolean(false);
            twice.writeInt(0);
        }
        LostTalesChatReactionSyncPacket refused =
                new LostTalesChatReactionSyncPacket();
        refused.fromBytes(twice);
        assertTrue(refused.isMalformed());
        assertTrue(refused.getReactions().isEmpty());
    }

    @Test
    public void aForeignEmojiRidesTheReactionWireAsItsKey() {
        long id = ChatMessageIdAllocator.next();
        String parrot = "Party_Parrot:123456789012345678";
        String family = "👨‍👩‍👧";
        ChatReactionSummary reactions = new ChatReactionSummary(Arrays.asList(
                new ChatReactionSummary.Reaction(parrot, 2, Collections.singletonList(READER),
                        Arrays.asList("Nori", "Aldric")),
                new ChatReactionSummary.Reaction(family, 1, Collections.<UUID>emptyList(),
                        Arrays.asList("Nori"))));
        ByteBuf buffer = Unpooled.buffer();
        new LostTalesChatReactionSyncPacket(id, reactions).toBytes(buffer);
        LostTalesChatReactionSyncPacket decoded =
                new LostTalesChatReactionSyncPacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertEquals(2, decoded.getReactions().find(parrot).count);
        assertTrue(decoded.getReactions().find(parrot).mineAs.contains(READER));
        assertEquals(Arrays.asList("Nori"),
                decoded.getReactions().find(family).names);

        LostTalesChatMessagePacket line = new LostTalesChatMessagePacket(
                ChatChannel.GLOBAL, UUID.randomUUID(), "Beren", "Steve", "",
                0xFFFFFF, 0xFFFFFF, "hello", 1L, "", null, "", "", 0, false,
                ChatMessageIdAllocator.next(), ChatReplyReference.NONE)
                .withReactions(reactions);
        ByteBuf lineBuffer = Unpooled.buffer();
        line.toBytes(lineBuffer);
        LostTalesChatMessagePacket decodedLine = new LostTalesChatMessagePacket();
        decodedLine.fromBytes(lineBuffer);
        assertFalse(decodedLine.isMalformed());
        assertNotNull(decodedLine.getReactions().find(family));

        ByteBuf forged = Unpooled.buffer();
        forged.writeLong(id);
        forged.writeInt(1);
        LostTalesPacketCodec.writeUtf8String(forged, "partyparrot", 64);
        forged.writeInt(1);
        forged.writeBoolean(false);
        forged.writeInt(0);
        LostTalesChatReactionSyncPacket refused =
                new LostTalesChatReactionSyncPacket();
        refused.fromBytes(forged);
        assertTrue("a bare custom name is no key", refused.isMalformed());
    }

    @Test
    public void aReactionRequestMayNameAForeignKeyAndNothingElse() {
        long id = ChatMessageIdAllocator.next();
        LostTalesChatReactPacket request = new LostTalesChatReactPacket(id,
                "partyparrot:556", true, LostTalesChatSendPacket.IDENTITY_DEFAULT, null);
        ByteBuf buffer = Unpooled.buffer();
        request.toBytes(buffer);
        LostTalesChatReactPacket decoded = new LostTalesChatReactPacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertEquals("partyparrot:556", decoded.getEmoji());

        String[] forgeries = {"partyparrot:0556", "😄",
                "partyparrot", "🦄 "};
        for (String forgery : forgeries) {
            ByteBuf forged = Unpooled.buffer();
            forged.writeLong(id);
            LostTalesPacketCodec.writeUtf8String(forged, forgery, 64);
            forged.writeBoolean(true);
            forged.writeByte(LostTalesChatSendPacket.IDENTITY_DEFAULT);
            LostTalesChatReactPacket refused = new LostTalesChatReactPacket();
            refused.fromBytes(forged);
            assertTrue(forgery, refused.isMalformed());
        }
    }

    @Test
    public void anOrdinaryLineCarriesNoQuote() {
        LostTalesChatMessagePacket packet = ChatPacketFixtures.line(
                ChatChannel.GLOBAL, "Beren", "Steve", "hello").build();
        ByteBuf buffer = Unpooled.buffer();
        packet.toBytes(buffer);
        int size = buffer.readableBytes();
        LostTalesChatMessagePacket decoded =
                new LostTalesChatMessagePacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertFalse(decoded.getReply().exists());
        assertEquals(ChatMessageIds.NONE,
                decoded.getReply().getMessageId());
        assertEquals("", decoded.getReply().getAuthor());

        ByteBuf quoted = Unpooled.buffer();
        new LostTalesChatMessagePacket(ChatChannel.GLOBAL, UUID.randomUUID(),
                "Beren", "Steve", "", 0xFFFFFF, 0xFFFFFF, "hello", 1L, "",
                null, "", "", 0, false, ChatMessageIds.NONE,
                ChatReplyReference.of(ChatMessageIdAllocator.next(),
                        "Aldric", "hi")).toBytes(quoted);
        assertTrue(quoted.readableBytes() > size);
    }

    @Test
    public void aLineNoRecordHoldsIsQuotedAsNoLongerKept() {
        LostTalesChatSendPacket request = ChatPacketFixtures.send(ChatChannel.GLOBAL, "well done")
                .quotingUnkept().build();
        ByteBuf buffer = Unpooled.buffer();
        request.toBytes(buffer);
        LostTalesChatSendPacket decodedRequest = new LostTalesChatSendPacket();
        decodedRequest.fromBytes(buffer);
        assertFalse(decodedRequest.isMalformed());
        assertEquals(ChatMessageIds.NONE, decodedRequest.getReplyToMessageId());
        assertTrue(decodedRequest.quotesUnkept());
        ByteBuf plain = Unpooled.buffer();
        ChatPacketFixtures.send(ChatChannel.GLOBAL, "hello").build().toBytes(plain);
        LostTalesChatSendPacket decodedPlain = new LostTalesChatSendPacket();
        decodedPlain.fromBytes(plain);
        assertFalse(decodedPlain.isMalformed());
        assertFalse(decodedPlain.quotesUnkept());
        try {
            ChatPacketFixtures.send(ChatChannel.GLOBAL, "hello")
                    .replyingTo(ChatMessageIdAllocator.next()).quotingUnkept().build();
            fail("an unkept quote and an id were both accepted");
        } catch (IllegalArgumentException expected) {
            assertNotNull(expected);
        }

        assertTrue(ChatReplyReference.UNKEPT.exists());
        assertTrue(ChatReplyReference.UNKEPT.isUnkept());
        assertFalse(ChatReplyReference.UNKEPT.isAnchored());
        assertEquals("", ChatReplyReference.UNKEPT.getAuthor());
        assertEquals(ChatReplyReference.NONE,
                ChatReplyReference.unanchored("  ", "x", 0));
        ChatReplyReference seen = ChatReplyReference.unanchored("System",
                "Bilbo has just earned the achievement [Taking Inventory]",
                0x4A90D9).withHead(UUID.randomUUID(), true, "");
        for (ChatReplyReference reply : new ChatReplyReference[] {
                seen, ChatReplyReference.UNKEPT}) {
            LostTalesChatMessagePacket packet = new LostTalesChatMessagePacket(
                    ChatChannel.GLOBAL, UUID.randomUUID(), "Beren", "Steve", "",
                    0xFFFFFF, 0xFFFFFF, "well done", 1L, "", null, "", "", 0,
                    false, ChatMessageIdAllocator.next(), reply);
            ByteBuf line = Unpooled.buffer();
            packet.toBytes(line);
            LostTalesChatMessagePacket decoded = new LostTalesChatMessagePacket();
            decoded.fromBytes(line);
            assertFalse(decoded.isMalformed());
            assertTrue(decoded.getReply().isUnkept());
            assertFalse(decoded.getReply().isAnchored());
            assertEquals(ChatMessageIds.NONE, decoded.getReply().getMessageId());
            assertEquals("", decoded.getReply().getAuthor());
            assertEquals("", decoded.getReply().getExcerpt());
            assertFalse(decoded.getReply().hasHead());
        }
    }

    @Test
    public void aRequestCannotNameALocalId() {
        try {
            ChatPacketFixtures.send(ChatChannel.GLOBAL, "hello").replyingTo(-7L).build();
            fail("a client-local id was accepted as a reply target");
        } catch (IllegalArgumentException expected) {
            assertNotNull(expected);
        }
    }

    @Test
    public void aReplyRequestRoundTrips() {
        long target = ChatMessageIdAllocator.next();
        LostTalesChatSendPacket original = ChatPacketFixtures.send(ChatChannel.GLOBAL, "on my way")
                .replyingTo(target).build();
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        LostTalesChatSendPacket decoded = new LostTalesChatSendPacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertEquals(target, decoded.getReplyToMessageId());

        LostTalesChatSendPacket plain = ChatPacketFixtures.send(ChatChannel.GLOBAL, "hello").build();
        ByteBuf plainBuffer = Unpooled.buffer();
        plain.toBytes(plainBuffer);
        LostTalesChatSendPacket plainDecoded = new LostTalesChatSendPacket();
        plainDecoded.fromBytes(plainBuffer);
        assertFalse(plainDecoded.isMalformed());
        assertEquals(ChatMessageIds.NONE,
                plainDecoded.getReplyToMessageId());
    }

    @Test
    public void theWornCharactersIdRoundTrips() {
        UUID character = UUID.randomUUID();
        LostTalesChatMessagePacket worn = new LostTalesChatMessagePacket(
                ChatChannel.GLOBAL, UUID.randomUUID(), "Aragorn", "Steve", "",
                0xFFFFFF, 0xFFFFFF, "hello", 1L, "skin", null, "", "", 0,
                false, ChatMessageIds.NONE, null, "", 0L, character);
        ByteBuf buffer = Unpooled.buffer();
        worn.toBytes(buffer);
        LostTalesChatMessagePacket decoded = new LostTalesChatMessagePacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertEquals(character, decoded.getIdentityCharacterId());
        assertEquals(character, decoded.withMessage("edited").getIdentityCharacterId());
        assertEquals(character,
                decoded.withPartner("Beren", "Beren").getIdentityCharacterId());

        LostTalesChatMessagePacket account = new LostTalesChatMessagePacket(
                ChatChannel.OOC, UUID.randomUUID(), "Steve", "Steve", "",
                0xFFFFFF, 0xFFFFFF, "hello", 1L, "", null, "", "", 0,
                true, ChatMessageIds.NONE, null, "", 0L, character);
        assertNull(account.getIdentityCharacterId());
        buffer = Unpooled.buffer();
        account.toBytes(buffer);
        buffer.setBoolean(buffer.writerIndex() - scopeTailBytes("")
                - 3 * IDENTITY_ID_TAIL_BYTES, true);
        LostTalesChatMessagePacket forged = new LostTalesChatMessagePacket();
        forged.fromBytes(buffer);
        assertTrue(forged.isMalformed());
    }

    @Test
    public void whispersCarryTheirConversationIds() {
        UUID own = UUID.randomUUID();
        UUID partner = UUID.randomUUID();
        LostTalesChatMessagePacket whisper = new LostTalesChatMessagePacket(
                ChatChannel.WHISPER, UUID.randomUUID(), "Aragorn", "Steve", "",
                0xFFFFFF, 0xFFFFFF, "psst", 1L, "skin", null, "", "Alex", 0,
                false, ChatMessageIds.NONE, null, "Beren", 7L, own)
                .withConversation(own, partner);
        assertEquals(own, whisper.getOwnCharacterId());
        assertEquals(partner, whisper.getPartnerCharacterId());
        ByteBuf buffer = Unpooled.buffer();
        whisper.toBytes(buffer);
        LostTalesChatMessagePacket decoded = new LostTalesChatMessagePacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertEquals(own, decoded.getOwnCharacterId());
        assertEquals(partner, decoded.getPartnerCharacterId());
        assertEquals(own, decoded.getIdentityCharacterId());
        assertEquals(partner, decoded.withMessage("edited").getPartnerCharacterId());
        assertEquals(own, decoded.withoutEcho().getOwnCharacterId());
        LostTalesChatMessagePacket theirs = decoded.withPartner("Steve", "Aragorn")
                .withConversation(partner, own);
        assertEquals(partner, theirs.getOwnCharacterId());
        assertEquals(own, theirs.getPartnerCharacterId());
        assertEquals("Aragorn", theirs.getPartnerIdentity());
        buffer = Unpooled.buffer();
        whisper.toBytes(buffer);
        LostTalesChatMessagePacket cut = new LostTalesChatMessagePacket();
        cut.fromBytes(buffer.slice(0,
                buffer.readableBytes() - scopeTailBytes("") - 5));
        assertTrue(cut.isMalformed());
        LostTalesChatMessagePacket shortened = new LostTalesChatMessagePacket();
        shortened.fromBytes(buffer.slice(0, buffer.readableBytes() - scopeTailBytes("")
                - 2 * IDENTITY_ID_TAIL_BYTES));
        assertTrue(shortened.isMalformed());
        assertNull(shortened.getOwnCharacterId());
        assertNull(shortened.getPartnerCharacterId());
        LostTalesChatMessagePacket plain = ChatPacketFixtures.line(
                ChatChannel.GLOBAL, "Aragorn", "Steve", "hello").skin("skin").accountLine(false)
                .character(own).build().withConversation(own, partner);
        assertNull(plain.getOwnCharacterId());
        assertNull(plain.getPartnerCharacterId());
        buffer = Unpooled.buffer();
        plain.toBytes(buffer);
        buffer.setBoolean(buffer.writerIndex() - scopeTailBytes("")
                - IDENTITY_ID_TAIL_BYTES, true);
        LostTalesChatMessagePacket forged = new LostTalesChatMessagePacket();
        forged.fromBytes(buffer);
        assertTrue(forged.isMalformed());
    }

    @Test
    public void aScopedLineSaysWhichConversationItIsIn() {
        LostTalesChatMessagePacket faction = new LostTalesChatMessagePacket(
                ChatChannel.FACTION, UUID.randomUUID(), "Aldric", "Steve", "",
                0xFFFFFF, 0xFFFFFF, "for Gondor", 1L, "skin", null, "Gondor", "", 0,
                false, ChatMessageIds.NONE, null, "", 0L, UUID.randomUUID())
                .withScope("lotr:gondor");
        assertEquals("lotr:gondor", faction.getScopeValue());
        ByteBuf buffer = Unpooled.buffer();
        faction.toBytes(buffer);
        LostTalesChatMessagePacket decoded = new LostTalesChatMessagePacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertEquals("lotr:gondor", decoded.getScopeValue());
        assertEquals("lotr:gondor", decoded.withMessage("edited").getScopeValue());
        assertEquals("lotr:gondor", decoded.withoutEcho().getScopeValue());

        LostTalesChatMessagePacket global = new LostTalesChatMessagePacket(
                ChatChannel.GLOBAL, UUID.randomUUID(), "Aldric", "Steve", "",
                0xFFFFFF, 0xFFFFFF, "hello", 1L, "skin", null, "", "", 0,
                false, ChatMessageIds.NONE, null, "", 0L, UUID.randomUUID())
                .withScope("lotr:gondor");
        assertEquals("", global.getScopeValue());
        buffer = Unpooled.buffer();
        faction.toBytes(buffer);
        int behindScope = scopeTailBytes("") - 1;
        ByteBuf forged = Unpooled.buffer();
        forged.writeBytes(buffer.slice(0, buffer.readableBytes()
                - scopeTailBytes("lotr:gondor")));
        LostTalesPacketCodec.writeUtf8String(forged, "", 128);
        forged.writeBytes(buffer.slice(buffer.readableBytes() - behindScope,
                behindScope));
        LostTalesChatMessagePacket unscoped = new LostTalesChatMessagePacket();
        unscoped.fromBytes(forged);
        assertFalse("a faction line may name no conversation at all",
                unscoped.isMalformed());
        assertEquals("", unscoped.getScopeValue());
    }

    @Test
    public void whisperRequestsAddressTheCharacterById() {
        UUID target = UUID.randomUUID();
        LostTalesChatSendPacket send = ChatPacketFixtures.send(ChatChannel.WHISPER, "psst")
                .to("Steve").toCharacter("Aldric", target).echoNonce(3L).build();
        assertEquals(target, send.getTargetCharacterId());
        ByteBuf buffer = Unpooled.buffer();
        send.toBytes(buffer);
        LostTalesChatSendPacket decoded = new LostTalesChatSendPacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertEquals(target, decoded.getTargetCharacterId());
        assertEquals("Aldric", decoded.getTargetIdentity());
        assertEquals(3L, decoded.getEchoNonce());
        buffer = Unpooled.buffer();
        send.toBytes(buffer);
        LostTalesChatSendPacket cut = new LostTalesChatSendPacket();
        cut.fromBytes(buffer.slice(0, buffer.readableBytes() - 3));
        assertTrue(cut.isMalformed());
        LostTalesChatSendPacket shortened = new LostTalesChatSendPacket();
        shortened.fromBytes(buffer.slice(0, buffer.readableBytes() - (1 + 16)));
        assertTrue(shortened.isMalformed());
        assertNull(shortened.getTargetCharacterId());
        assertNull(ChatPacketFixtures.send(ChatChannel.OOC, "hi").build()
                .getTargetCharacterId());
    }

    static int scopeTailBytes(String scopeValue) {
        ByteBuf probe = Unpooled.buffer();
        LostTalesPacketCodec.writeUtf8String(probe, scopeValue, 128);
        probe.writeBoolean(false);
        probe.writeBoolean(false);
        probe.writeLong(0L);
        probe.writeLong(0L);
        probe.writeBoolean(false);
        LostTalesPacketCodec.writeUtf8String(probe, "", 128);
        probe.writeBoolean(false);
        LostTalesPacketCodec.writeUtf8String(probe, "", 128);
        LostTalesPacketCodec.writeUtf8String(probe, "", 8192);
        probe.writeInt(0);
        probe.writeInt(0);
        LostTalesPacketCodec.writeUtf8String(probe, "", 384);
        probe.writeInt(0);
        probe.writeBoolean(false);
        LostTalesPacketCodec.writeUtf8String(probe, "", 4096);
        probe.writeBoolean(false);
        probe.writeBoolean(false);
        probe.writeByte(0);
        probe.writeByte(0);
        return probe.readableBytes();
    }
}
