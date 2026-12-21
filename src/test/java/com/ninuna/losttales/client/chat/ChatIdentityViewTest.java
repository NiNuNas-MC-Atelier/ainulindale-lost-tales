package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.character.sync.CharacterRosterSnapshot;
import com.ninuna.losttales.character.sync.CharacterSummary;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatFellowship;
import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.client.character.ClientCharacterRosterCache;
import com.ninuna.losttales.compat.lotr.LotrCharacterAdapter;
import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;
import java.util.UUID;
import org.junit.After;
import org.junit.Before;
import com.ninuna.losttales.network.packet.LostTalesChatIdentitySyncPacket;
import com.ninuna.losttales.network.packet.LostTalesChatTypingSyncPacket;
import com.ninuna.losttales.network.packet.ChatPacketFixtures;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public final class ChatIdentityViewTest {

    private static final UUID ALDRIC =
            UUID.fromString("00000000-0000-0000-0000-0000000000c1");
    private static final UUID BEREN =
            UUID.fromString("00000000-0000-0000-0000-0000000000c2");
    private static final String GONDOR = "lotr:gondor";
    private static final String ROHAN = "lotr:rohan";

    @Before
    public void setUp() {
        tearDown();
    }

    @After
    public void tearDown() {
        ClientChatIdentities.clear();
        ClientChatIdentitySelection.clear();
        ClientCharacterRosterCache.clear();
        ClientChatChannelViews.clear();
        ClientChatChannelState.clear();
        ClientChatTypingState.clear();
        ChatSpeechBubbles.clear();
        TwoWindowLayout.reset();
    }

    @Test
    public void fellowshipMembershipFollowsThePlayedCharacter() {
        roster();
        UUID firstFellowship = new UUID(1L, 1L);
        UUID secondFellowship = new UUID(2L, 2L);
        ConversationPage global = ConversationPage.of(ChatChannel.GLOBAL);
        ClientChatIdentitySelection.accept(sync(firstFellowship, 0x123456));
        assertEquals(firstFellowship.toString(),
                ClientChatChannelState.scopeKeyRead(ChatChannel.FELLOWSHIP, global));
        choose(global, BEREN);
        assertEquals("a copy speaking as Beren changes no fellowship",
                firstFellowship.toString(),
                ClientChatChannelState.scopeKeyRead(ChatChannel.FELLOWSHIP, global));
        assertTrue(ClientChatChannelState.canSend(ChatChannel.FELLOWSHIP));
        ClientChatIdentitySelection.accept(sync(secondFellowship, 0xABCDEF));
        assertEquals(secondFellowship.toString(), ClientChatChannelState.playedScopeKey(ChatChannel.FELLOWSHIP));
        assertEquals(0xABCDEF, ClientChatChannelState.displayColor(
                ConversationPage.of(ChatChannel.FELLOWSHIP, secondFellowship.toString())));
        assertFalse(ClientChatChannelState.isAvailable(ConversationPage.of(ChatChannel.FELLOWSHIP, firstFellowship.toString())));
        assertFalse(ClientChatChannelState.canSend(ConversationPage.of(ChatChannel.FELLOWSHIP, firstFellowship.toString())));
        assertTrue(ClientChatChannelState.isAvailable(ConversationPage.of(ChatChannel.FELLOWSHIP, secondFellowship.toString())));
        assertEquals(ALDRIC, ClientCharacterRosterCache.getSnapshot().getActiveCharacterId());
    }

    @Test
    public void accountFellowshipIsSeparateAndDisconnectDropsMembership() {
        UUID fellowship = new UUID(3L, 3L);
        ClientChatIdentitySelection.accept(sync(fellowship, 0x123456));
        assertEquals(fellowship.toString(), ClientChatChannelState.scopeOfIdentity(ChatChannel.FELLOWSHIP, ""));
        assertTrue(ClientChatChannelState.canSend(ChatChannel.FELLOWSHIP));
        ClientChatIdentitySelection.clear();
        assertFalse(ClientChatChannelState.canSend(ChatChannel.FELLOWSHIP));
    }

    @Test
    public void eachFellowshipsConversationIsNamedAfterIt() {
        roster();
        String plain = ChatChannel.FELLOWSHIP.getDisplayName();
        UUID grey = new UUID(4L, 4L);
        ConversationPage page = ConversationPage.of(ChatChannel.FELLOWSHIP, grey.toString());
        ClientChatIdentitySelection.accept(sync(grey, 0x123456));
        assertEquals(plain, ClientChatChannelState.displayName(ChatChannel.FELLOWSHIP));
        assertNotEquals(plain, ClientChatChannelState.displayName(page));
        assertTrue(ClientChatChannelState.isAvailable(page));
        assertFalse("the channel has no plain page",
                ClientChatChannelState.isAvailable(ConversationPage.of(ChatChannel.FELLOWSHIP)));
        choose(ConversationPage.of(ChatChannel.GLOBAL), BEREN);
        assertTrue(ClientChatChannelState.isAvailable(page));
    }

    @Test
    public void factionMessagesAndTypingAppearForEveryFactionRead() {
        roster();
        ConversationPage row = ConversationPage.of(ChatChannel.FACTION);
        ConversationPage gondor = ConversationPage.of(ChatChannel.FACTION, GONDOR);
        ConversationPage rohan = ConversationPage.of(ChatChannel.FACTION, ROHAN);
        assertTrue(ClientChatChannelState.isAvailable(gondor));
        assertFalse(ClientChatChannelState.isAvailable(rohan));
        choose(row, BEREN);
        assertTrue("the character played still reads Gondor",
                ClientChatChannelState.isAvailable(gondor));
        assertTrue(ClientChatChannelState.isAvailable(rohan));
        ClientChatTypingState.accept(new LostTalesChatTypingSyncPacket(ChatChannel.FACTION, "", "A friend", false, true,
                        GONDOR, ""));
        ClientChatTypingState.accept(new LostTalesChatTypingSyncPacket(ChatChannel.FACTION, "", "Beren's friend", false, true,
                        ROHAN, ""));
        assertEquals("the copy speaking as Beren shows Rohan's typing",
                Collections.singletonList("Beren's friend"),
                ClientChatTypingState.namesTyping(row));
        assertEquals(Collections.singletonList("A friend"),
                ClientChatTypingState.namesTyping(gondor));
    }

    @Test
    public void aWhisperCopyShowsTheConversationOfWhomItSpeaksAs() {
        roster();
        ConversationPage row = ChatLayout.openTab(ConversationPage.whisper("Steve", "Steve"), null);
        ConversationPage withAldric = ConversationPage.whisper("Steve", "Steve", keyOf(ALDRIC));
        ConversationPage withBeren = ConversationPage.whisper("Steve", "Steve", keyOf(BEREN));
        assertEquals(withAldric, ConversationPage.viewed(row));
        assertTrue(ChatLineFilter.of(row).accepts(withAldric));
        assertFalse(ChatLineFilter.of(row).accepts(withBeren));
        assertFalse(ClientChatChannelState.isAvailable(withBeren));
        choose(row, BEREN);
        assertEquals(withBeren, ConversationPage.viewed(row));
        assertTrue(ChatLineFilter.of(row).accepts(withBeren));
        assertFalse(ChatLineFilter.of(row).accepts(withAldric));
        assertEquals("a second copy follows the character played",
                withAldric.withInstance(2), ConversationPage.viewed(row.withInstance(2)));
        assertTrue(ClientChatChannelState.isAvailable(withBeren));
        assertTrue(ClientChatChannelState.isAvailable(withAldric));
    }

    @Test
    public void whisperTypingShowsWithTheCharacterItIsAddressedTo() {
        roster();
        ConversationPage row = ChatLayout.openTab(ConversationPage.whisper("Steve", "Friend"), null);
        ConversationPage beren = ConversationPage.whisper("Steve", "Friend", BEREN.toString());
        ClientChatTypingState.accept(new LostTalesChatTypingSyncPacket(ChatChannel.WHISPER,
                "Steve", "Friend", false, true, "", BEREN.toString()));
        assertTrue("nothing reads as Beren yet", ClientChatTypingState.namesTyping(beren).isEmpty());
        choose(row, BEREN);
        ClientChatTypingState.accept(new LostTalesChatTypingSyncPacket(ChatChannel.WHISPER,
                "Steve", "Friend", false, true, "", BEREN.toString()));
        assertEquals(Collections.singletonList("Friend"),
                ClientChatTypingState.namesTyping(beren));
        assertTrue(ClientChatTypingState.namesTyping(
                ConversationPage.whisper("Steve", "Another character", BEREN.toString())).isEmpty());
    }

    @Test
    public void theNarratorTypesUnderThisGamesName() {
        roster();
        choose(ChatLayout.openTab(ConversationPage.whisper("Steve", "Steve"), null), BEREN);
        ConversationPage told = ConversationPage.whisper("Steve",
                com.ninuna.losttales.chat.ChatNarrator.NAME, BEREN.toString());
        ClientChatTypingState.accept(new LostTalesChatTypingSyncPacket(ChatChannel.WHISPER,
                "Steve", com.ninuna.losttales.chat.ChatNarrator.NAME, true, true, "",
                BEREN.toString()));
        assertEquals(Collections.singletonList(
                com.ninuna.losttales.chat.ChatNames.narrator(
                        com.ninuna.losttales.util.LostTalesWords.LANG)),
                ClientChatTypingState.namesTyping(told));
        ClientChatTypingState.accept(new LostTalesChatTypingSyncPacket(ChatChannel.WHISPER,
                "Steve", com.ninuna.losttales.chat.ChatNarrator.NAME, true, false, "",
                BEREN.toString()));
        assertTrue(ClientChatTypingState.namesTyping(told).isEmpty());
    }

    @Test
    public void keepingTheLastChannelDoesNotDependOnWhoACopySpeaksAs() {
        roster();
        for (ChatChannel channel : new ChatChannel[] {ChatChannel.OOC, ChatChannel.PROXIMITY,
                ChatChannel.FACTION}) {
            ClientChatChannelState.select(ConversationPage.of(channel));
            ClientChatChannelState.ensureAvailable();
            assertEquals(channel, ClientChatChannelState.getSelected().getChannel());
            choose(ClientChatChannelState.getSelected(), BEREN);
            ClientChatChannelState.ensureAvailable();
            assertEquals(channel, ClientChatChannelState.getSelected().getChannel());
            choose(ClientChatChannelState.getSelected(), ALDRIC);
        }
        UUID fellowship = new UUID(5L, 5L);
        ClientChatIdentitySelection.accept(sync(fellowship, 0x123456));
        ConversationPage conversation = ConversationPage.of(ChatChannel.FELLOWSHIP, fellowship.toString());
        ChatLayout.openTab(conversation, null);
        ClientChatChannelState.select(conversation);
        choose(ConversationPage.of(ChatChannel.GLOBAL), BEREN);
        ClientChatChannelState.ensureAvailable();
        assertEquals(ChatChannel.FELLOWSHIP, ClientChatChannelState.getSelected().getChannel());
    }

    @Test
    public void bubblesNeverFloatForAFactionOrAnAccountChannel() {
        roster();
        UUID speaker = new UUID(10L, 20L);
        LostTalesChatMessagePacket packet =
                ChatPacketFixtures.line(ChatChannel.FACTION, "Friend", "Steve", "Hello")
                        .sender(speaker).colors(0, 0).build().withScope(ROHAN);
        choose(ConversationPage.of(ChatChannel.FACTION), BEREN);
        ChatSpeechBubbles.receive(packet);
        assertTrue(ChatSpeechBubbles.isEmpty());
        ChatSpeechBubbles.clear();
        for (ChatChannel channel : new ChatChannel[] {ChatChannel.OOC, ChatChannel.OPERATOR,
                ChatChannel.CONSOLE}) {
            ChatSpeechBubbles.receive(ChatPacketFixtures.line(channel, "Steve", "Steve", "Hello")
                    .sender(speaker).colors(0, 0).build());
        }
        assertTrue(ChatSpeechBubbles.isEmpty());
    }

    @Test
    public void onlyALineHeardNearbyProducesABubble() {
        roster();
        UUID fellowship = new UUID(1L, 2L);
        ClientChatIdentitySelection.accept(sync(fellowship, 0));
        for (ChatChannel channel : new ChatChannel[] {ChatChannel.GLOBAL, ChatChannel.PROXIMITY,
                ChatChannel.FACTION, ChatChannel.FELLOWSHIP, ChatChannel.WHISPER}) {
            ChatSpeechBubbles.clear();
            LostTalesChatMessagePacket packet = ChatPacketFixtures.line(
                    channel, "Friend", "Steve", "Hello").sender(new UUID(10L, 20L)).colors(0, 0)
                    .partner(channel == ChatChannel.WHISPER ? "Steve" : "").build()
                    .withScope(channel == ChatChannel.FACTION ? GONDOR
                            : channel == ChatChannel.FELLOWSHIP ? fellowship.toString() : "")
                    .withConversation(ALDRIC, null);
            ChatSpeechBubbles.receive(packet);
            assertEquals(channel.getId(), channel != ChatChannel.PROXIMITY,
                    ChatSpeechBubbles.isEmpty());
        }
        ChatSpeechBubbles.clear();
        ChatSpeechBubbles.receive(ChatPacketFixtures.line(ChatChannel.PROXIMITY,
                "Friend", "Steve", "Hello").sender(new UUID(10L, 20L)).colors(0, 0)
                .build().withConversation(ALDRIC, null));
        assertFalse(ChatSpeechBubbles.isEmpty());
        choose(ConversationPage.of(ChatChannel.GLOBAL), BEREN);
        assertFalse("a copy speaking as another touches nothing over the heads",
                ChatSpeechBubbles.isEmpty());
    }

    private static final UUID CIRION =
            UUID.fromString("00000000-0000-0000-0000-0000000000c3");

    private static void roster() {
        ClientCharacterRosterCache.acceptRoster(0, new CharacterRosterSnapshot(
                UUID.fromString("00000000-0000-0000-0000-0000000000a1"), 2,
                ALDRIC, 1L,
                Arrays.asList(summary(ALDRIC, "Aldric", GONDOR, 0),
                        summary(BEREN, "Beren", ROHAN, 1)),
                java.util.Collections.<com.ninuna.losttales.character.sync.DeletedCharacterSummary>emptyList()));
    }

    private static void rosterWithTwoInGondor() {
        ClientCharacterRosterCache.acceptRoster(0, new CharacterRosterSnapshot(
                UUID.fromString("00000000-0000-0000-0000-0000000000a1"), 3,
                ALDRIC, 1L,
                Arrays.asList(summary(ALDRIC, "Aldric", GONDOR, 0),
                        summary(BEREN, "Beren", ROHAN, 1),
                        summary(CIRION, "Cirion", GONDOR, 2)),
                java.util.Collections.<com.ninuna.losttales.character.sync.DeletedCharacterSummary>emptyList()));
    }

    private static CharacterSummary summary(UUID id, String name, String faction,
                                            int slot) {
        return new CharacterSummary(id, slot, name, "human", "male",
                "human_male_0", RoleplayCharacter.DEFAULT_SHOW_MINECRAFT_CAPE,
                RoleplayCharacter.DEFAULT_COSMETIC_CAPE_ID, 30, faction, "", "");
    }

    private static String keyOf(UUID characterId) {
        return characterId.toString().toLowerCase(Locale.ROOT);
    }

    private static void choose(ConversationPage copy, UUID characterId) {
        for (ClientChatIdentities.Identity identity
                : ClientChatIdentities.characterIdentities()) {
            if (characterId.equals(identity.characterId)) {
                ClientChatIdentities.select(copy, identity);
                return;
            }
        }
        throw new IllegalStateException("no such character on the roster");
    }

    @Test
    public void speakingAsAnotherIdentityNeverChangesWhoIsPlayed() {
        roster();
        ConversationPage global = ConversationPage.of(ChatChannel.GLOBAL);
        assertEquals(keyOf(ALDRIC), ClientChatIdentities.activeIdentityKey());
        assertEquals(keyOf(ALDRIC), ClientChatIdentities.viewIdentityKey(global));

        choose(global, BEREN);
        assertEquals("the copy speaks as Beren", keyOf(BEREN),
                ClientChatIdentities.viewIdentityKey(global));
        assertEquals("Aldric is still the one being played", keyOf(ALDRIC),
                ClientChatIdentities.activeIdentityKey());
        assertEquals(ALDRIC, ClientCharacterRosterCache.getSnapshot()
                .getActiveCharacter().getCharacterId());
    }

    @Test
    public void eachFactionCopyShowsTheFactionOfWhomItSpeaksAs() {
        roster();
        ConversationPage row = ConversationPage.of(ChatChannel.FACTION);
        ConversationPage gondor = ConversationPage.of(ChatChannel.FACTION, GONDOR);
        ConversationPage rohan = ConversationPage.of(ChatChannel.FACTION, ROHAN);
        assertNotEquals("the two conversations are two pages", gondor, rohan);

        assertEquals(gondor, ConversationPage.viewed(row));
        assertTrue(ChatLineFilter.of(row).accepts(gondor));
        assertFalse("Rohan's lines are not shown under it",
                ChatLineFilter.of(row).accepts(rohan));

        choose(row, BEREN);
        assertEquals(rohan, ConversationPage.viewed(row));
        assertTrue(ChatLineFilter.of(row).accepts(rohan));
        assertFalse("Gondor's lines are no longer shown under it",
                ChatLineFilter.of(row).accepts(gondor));
        assertEquals("a second copy still shows Gondor's",
                gondor.withInstance(2), ConversationPage.viewed(row.withInstance(2)));
    }

    @Test
    public void aScopedChannelsUnreadStateIsFoundByItsRow() {
        roster();
        ConversationPage row = ConversationPage.of(ChatChannel.FACTION);
        ConversationPage gondor = ConversationPage.of(ChatChannel.FACTION, GONDOR);
        assertNotEquals("the line's page is not the row's", gondor, row);

        ClientChatChannelViews.record(41, gondor,
                ConversationPage.of(ChatChannel.GLOBAL), false, ChatMessageIds.NONE, System.currentTimeMillis(), false);

        assertEquals(Integer.valueOf(41),
                ClientChatChannelViews.unreadDividerLine(row));
        assertEquals(1, ClientChatChannelViews.unreadCount(row));
        assertTrue(ClientChatChannelViews.hasUnread(row));
    }

    @Test
    public void aScopedChannelCountsWhatArrivedWhileItWasScrolledBack() {
        roster();
        ConversationPage row = ConversationPage.of(ChatChannel.FACTION);
        ConversationPage gondor = ConversationPage.of(ChatChannel.FACTION, GONDOR);
        scroll(row, 5, 100, 10.0D);
        assertTrue("the view is scrolled back",
                ClientChatChannelViews.getScroll(row, 100, 10.0D) > 0.0D);

        ClientChatChannelViews.record(42, gondor, row, false, ChatMessageIds.NONE, System.currentTimeMillis(), false);

        assertEquals(1, ClientChatChannelViews.waitingBelow(row));
        assertEquals(Integer.valueOf(42),
                ClientChatChannelViews.unreadDividerLine(row));
        assertEquals("it is not unread; it is waiting below",
                0, ClientChatChannelViews.unreadCount(row));
    }

    @Test
    public void eachConversationKeepsItsOwnUnreadState() {
        roster();
        ConversationPage row = ConversationPage.of(ChatChannel.FACTION);
        ClientChatChannelViews.record(43,
                ConversationPage.of(ChatChannel.FACTION, GONDOR),
                ConversationPage.of(ChatChannel.GLOBAL), false, ChatMessageIds.NONE, System.currentTimeMillis(), false);
        assertEquals(1, ClientChatChannelViews.unreadCount(row));

        choose(row, BEREN);
        assertEquals("Rohan's conversation has heard nothing",
                0, ClientChatChannelViews.unreadCount(row));

        choose(row, ALDRIC);
        assertEquals("Gondor's is still waiting to be read",
                1, ClientChatChannelViews.unreadCount(row));
    }

    @Test
    public void anUnscopedChannelIsOneConversationWhoeverReadsIt() {
        roster();
        ConversationPage global = ConversationPage.of(ChatChannel.GLOBAL);
        assertEquals(global, ConversationPage.viewed(global));
        choose(global, BEREN);
        assertEquals("still the one page, still its one conversation",
                global, ConversationPage.viewed(global));
        assertTrue(ChatLineFilter.of(global).accepts(global));
    }

    @Test
    public void aConversationIsShownOnlyWhileItsIdentityIsRead() {
        roster();
        ConversationPage row = ChatLayout.openTab(ConversationPage.whisper("Steve", "Faramir"), null);
        ConversationPage held = ConversationPage.whisper("Steve", "Faramir", keyOf(ALDRIC));
        ConversationPage berens = ConversationPage.whisper("Steve", "Faramir", keyOf(BEREN));
        assertTrue(ClientChatChannelState.isAvailable(held));
        assertFalse(ClientChatChannelState.isAvailable(berens));

        choose(row, BEREN);
        assertTrue("Aldric is played, so his conversation stays",
                ClientChatChannelState.isAvailable(held));
        assertTrue(ClientChatChannelState.isAvailable(berens));

        choose(row, ALDRIC);
        assertFalse("and Beren's goes once no copy speaks as him",
                ClientChatChannelState.isAvailable(berens));
    }

    @Test
    public void twoCharactersInOneFactionReadTheSameConversation() {
        rosterWithTwoInGondor();
        ConversationPage row = ConversationPage.of(ChatChannel.FACTION);
        ConversationPage gondor = ConversationPage.of(ChatChannel.FACTION, GONDOR);

        assertEquals("speaking as Aldric, the row is Gondor's talk",
                gondor, ConversationPage.viewed(row));
        assertTrue(ChatLineFilter.of(row).accepts(gondor));

        choose(row, CIRION);
        assertEquals("speaking as Cirion, the same conversation",
                gondor, ConversationPage.viewed(row));
        assertTrue("Gondor's lines are still shown",
                ChatLineFilter.of(row).accepts(gondor));
    }

    @Test
    public void theAccountReadsTheUnalignedConversation() {
        ConversationPage row = ConversationPage.of(ChatChannel.FACTION);
        ConversationPage unaligned = ConversationPage.of(ChatChannel.FACTION,
                LotrCharacterAdapter.UNALIGNED_FACTION_ID);
        assertEquals("the row stands for Unaligned's talk",
                unaligned, ConversationPage.viewed(row));
        assertTrue(ChatLineFilter.of(row).accepts(unaligned));
        assertFalse(ChatLineFilter.of(row).accepts(
                ConversationPage.of(ChatChannel.FACTION, GONDOR)));
    }

    @Test
    public void aLineInTheConversationOnScreenIsNotCountedUnread() {
        roster();
        ConversationPage row = ConversationPage.of(ChatChannel.FACTION);
        ConversationPage gondor = ConversationPage.of(ChatChannel.FACTION, GONDOR);
        ConversationPage rohan = ConversationPage.of(ChatChannel.FACTION, ROHAN);
        ClientChatChannelViews.record(-501, gondor, row, false, ChatMessageIds.NONE, System.currentTimeMillis(), false);
        assertEquals("speaking as Aldric, Gondor's talk is on screen",
                0, ClientChatChannelViews.unreadCount(row));

        ClientChatChannelViews.record(-502, rohan, row, false, ChatMessageIds.NONE, System.currentTimeMillis(), false);
        assertEquals(0, ClientChatChannelViews.unreadCount(row));
        choose(row, BEREN);
        assertEquals("and is waiting when a copy speaks as Beren",
                1, ClientChatChannelViews.unreadCount(row));
    }

    @Test
    public void aConversationBelongsToItsChannelsRowEntry() {
        ConversationPage row = ConversationPage.of(ChatChannel.FACTION);
        assertEquals(row, ConversationPage.row(ConversationPage.of(ChatChannel.FACTION, GONDOR)));
        assertEquals("an unscoped page is its own row",
                ConversationPage.of(ChatChannel.GLOBAL),
                ConversationPage.row(ConversationPage.of(ChatChannel.GLOBAL)));
        ConversationPage whisper = ConversationPage.whisper("Steve", "Faramir", keyOf(ALDRIC));
        assertEquals("a whisper conversation belongs to the person's row entry",
                ConversationPage.whisper("Steve", "Faramir"), ConversationPage.row(whisper));
        assertEquals("an NPC page is its own row", ConversationPage.npc("Gandalf"),
                ConversationPage.row(ConversationPage.npc("Gandalf")));
    }

    @Test
    public void aScopedPageRoundTripsThroughItsIdAndACharacterKeyedOneDoesNot() {
        ConversationPage rohan = ConversationPage.of(ChatChannel.FACTION, ROHAN);
        assertEquals("faction|in:" + ROHAN, rohan.id());
        assertEquals(rohan, ConversationPage.fromId(rohan.id()));
        ConversationPage plain = ConversationPage.of(ChatChannel.GLOBAL);
        assertEquals("global", plain.id());
        assertEquals(plain, ConversationPage.fromId(plain.id()));
        assertNull("a conversation named by a character names none now",
                ConversationPage.fromId("faction|own:" + keyOf(BEREN)));
    }

    @Test
    public void theFeedShowsWhatTheCharacterPlayedReads() {
        roster();
        choose(ConversationPage.of(ChatChannel.FACTION), BEREN);
        ConversationPage gondor = ConversationPage.of(ChatChannel.FACTION, GONDOR);
        ConversationPage rohan = ConversationPage.of(ChatChannel.FACTION, ROHAN);
        assertTrue(ChatLayout.feedPages().contains(gondor));
        assertFalse(ChatLayout.feedPages().contains(rohan));
        assertTrue(ChatLayout.feedFilter().accepts(gondor));
        assertFalse(ChatLayout.feedFilter().accepts(rohan));
    }

    private static void scroll(ConversationPage page, int lines, int totalLines, double roomLines) {
        double current = ClientChatChannelViews.getScroll(page, totalLines, roomLines);
        ClientChatChannelViews.scrollTo(page, current + lines, totalLines, roomLines);
    }

    private static LostTalesChatIdentitySyncPacket sync(UUID fellowship, int color) {
        return new LostTalesChatIdentitySyncPacket(Collections.<UUID>emptyList(),
                Collections.singletonList(new ChatFellowship(fellowship,
                        "Company " + fellowship.getLeastSignificantBits(), color)),
                Collections.singletonList(fellowship));
    }
}
