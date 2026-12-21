package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatPresence;
import com.ninuna.losttales.network.packet.LostTalesChatMembersPacket;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.minecraft.util.StatCollector;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public final class ChatMemberListTest {

    private static LostTalesChatMembersPacket.Member member(String name,
                                                           String group,
                                                           boolean online) {
        return new LostTalesChatMembersPacket.Member(UUID.randomUUID(),
                name.toLowerCase(), UUID.randomUUID(), name, 0xFFFFFF,
                "human/male/1", "", 0xFFFFFF, group, group, 0, online);
    }

    @Test
    public void eachGroupStandsUnderItsOwnHeading() {
        List<ChatMemberList.Row> rows = ChatMemberList.layOut(Arrays.asList(
                member("Aldric", "gondor", true),
                member("Beren", "gondor", true),
                member("Gorbag", "mordor", true),
                member("Sam", "", false)), 0);
        assertEquals(7, rows.size());
        assertTrue(rows.get(0).heading != null);
        assertNull(rows.get(0).member);
        assertEquals("Aldric", rows.get(1).member.getName());
        assertEquals("Beren", rows.get(2).member.getName());
        assertTrue(rows.get(3).heading != null);
        assertEquals("Gorbag", rows.get(4).member.getName());
        assertTrue(rows.get(5).heading != null);
        assertEquals("Sam", rows.get(6).member.getName());
        assertEquals(ChatMemberList.PAD, rows.get(0).top);
        assertEquals(ChatMemberList.PAD + ChatMemberList.HEADER_HEIGHT,
                rows.get(1).top);
        assertEquals(rows.get(2).top + ChatMemberList.ROW_HEIGHT
                + ChatMemberList.GROUP_GAP, rows.get(3).top);
        assertEquals(rows.get(6).top + ChatMemberList.ROW_HEIGHT
                + ChatMemberList.PAD, ChatMemberList.heightOf(rows));
        assertTrue(ChatMemberList.layOut(null, 0).isEmpty());
    }

    @Test
    public void theServersGroupIsHeadedAsEveryOther() {
        LostTalesChatMembersPacket.Member server = member("Server",
                LostTalesChatMembersPacket.SERVER_GROUP, true);
        LostTalesChatMembersPacket.Member alike = member("Aldric",
                StatCollector.translateToLocal("chat.losttales.server.name"),
                true);
        assertEquals(ChatMemberList.headingOf(alike, 1),
                ChatMemberList.headingOf(server, 1));
    }

    @Test
    public void anAnswerTooLongToListCountsTheRestOnALineOfItsOwn() {
        List<ChatMemberList.Row> rows = ChatMemberList.layOut(Arrays.asList(
                member("Aldric", "gondor", true),
                member("Sam", "", false)), 5);
        assertEquals(5, rows.size());
        assertNull(rows.get(4).member);
        assertEquals(rows.get(3).top + ChatMemberList.ROW_HEIGHT,
                rows.get(4).top);
        rows = ChatMemberList.layOut(Arrays.asList(
                member("Aldric", "gondor", true)), 3);
        assertEquals(4, rows.size());
        assertNull(rows.get(2).member);
        assertNull(rows.get(3).member);
        assertEquals(rows.get(1).top + ChatMemberList.ROW_HEIGHT
                + ChatMemberList.GROUP_GAP, rows.get(2).top);
    }

    @Test
    public void theOnlineHeadingWearsTheGreenSphereInEveryList() {
        assertEquals(ChatMemberList.HeadingIcon.ONLINE,
                ChatMemberList.headingIconOf("", true));
        assertEquals(ChatMemberList.HeadingIcon.ONLINE,
                ChatMemberList.headingIconOf("", false));
        assertEquals(ChatMemberList.HeadingIcon.ONLINE,
                ChatMemberList.headingIconOf(null, true));
        assertEquals(ChatMemberList.HeadingIcon.FACTION,
                ChatMemberList.headingIconOf("lotr:gondor", true));
        assertEquals(ChatMemberList.HeadingIcon.ROLE,
                ChatMemberList.headingIconOf("operator", false));
        assertEquals(ChatMemberList.HeadingIcon.NPC,
                ChatMemberList.headingIconOf(
                        ChatMemberList.NPC_GROUP_PREFIX + "gondor", true));
        assertEquals(ChatMemberList.HeadingIcon.DISCORD,
                ChatMemberList.headingIconOf(
                        LostTalesChatMembersPacket.DISCORD_GROUP_PREFIX + "123",
                        true));
    }

    @Test
    public void anAbsentMembersHeadReadsOffline() {
        LostTalesChatMembersPacket.Member here = member("Aldric", "gondor", true);
        LostTalesChatMembersPacket.Member away = member("Sam", "", false);
        assertEquals(here.getCharacterId(),
                ChatMemberList.headOf(here).characterId);
        assertNull(ChatMemberList.headOf(away).characterId);
        assertEquals(ChatPresence.OFFLINE,
                ChatPresenceMark.presenceOf(ChatMemberList.headOf(away)));
    }

    @Test
    public void theListsWidthIsBoundedByItsHeadsAndAThirdOfTheWindow() {
        ChatMemberList.State state = new ChatMemberList.State();
        ChatMemberList.measure(state, 0.0D, 600.0F, 38.0F);
        assertEquals(ChatMemberList.DEFAULT_WIDTH, state.width, 0.001F);
        assertEquals(200.0F, state.maxWidth, 0.001F);
        ChatMemberList.measure(state, 150.5D, 600.0F, 38.0F);
        assertEquals(150.5F, state.width, 0.001F);
        ChatMemberList.measure(state, 150.5D, 300.0F, 38.0F);
        assertEquals(100.0F, state.width, 0.001F);
        ChatMemberList.measure(state, 1.0D, 600.0F, 38.0F);
        assertEquals(ChatMemberList.minWidth(), state.width, 0.001F);
    }

    @Test
    public void aNarrowerWindowNarrowsItsListDownToItsHeads() {
        ChatMemberList.State state = new ChatMemberList.State();
        double chosen = 150.0D;
        float messageX = 38.0F;
        float roomy = messageX + ChatMemberList.MIN_MESSAGE_WIDTH + 90.0F;
        ChatMemberList.measure(state, chosen, roomy, messageX);
        assertEquals(90.0F, state.width, 0.001F);
        ChatMemberList.measure(state, chosen, roomy - 30.0F, messageX);
        assertEquals(60.0F, state.width, 0.001F);
        ChatMemberList.measure(state, chosen, 120.0F, messageX);
        assertEquals(ChatMemberList.minWidth(), state.width, 0.001F);
        ChatMemberList.measure(state, chosen, 900.0F, messageX);
        assertEquals(150.0F, state.width, 0.001F);
    }

    @Test
    public void theAbsentAreFainterUntilThePointerLightsThem() {
        LostTalesChatMembersPacket.Member here = member("Aldric", "gondor", true);
        LostTalesChatMembersPacket.Member away = member("Sam", "", false);
        assertEquals(200, ChatMemberList.rowAlpha(here, 200, 0.0F));
        assertEquals(Math.round(200 * ChatMemberList.OFFLINE_OPACITY),
                ChatMemberList.rowAlpha(away, 200, 0.0F));
        assertEquals(200, ChatMemberList.rowAlpha(away, 200, 1.0F));
    }

    @Test
    public void aGhostStandsFaintInItsOwnGroup() {
        LostTalesChatMembersPacket.Member ghost =
                new LostTalesChatMembersPacket.Member(UUID.randomUUID(), "newcomer",
                        null, "newcomer", 0xFFFFFF, "", "", 0xFFFFFF,
                        LostTalesChatMembersPacket.GHOST_GROUP, "", 0, true);
        LostTalesChatMembersPacket.Member online = member("Aldric", "", true);
        LostTalesChatMembersPacket.Member discord = member("Bob",
                LostTalesChatMembersPacket.DISCORD_GROUP_PREFIX + "1", true);
        List<LostTalesChatMembersPacket.Member> members =
                new ArrayList<LostTalesChatMembersPacket.Member>(
                        Arrays.asList(discord, ghost, online));
        Collections.sort(members, LostTalesChatMembersPacket.ORDER);
        assertEquals(Arrays.asList(online, ghost, discord), members);
        assertEquals(Math.round(200 * ChatMemberList.OFFLINE_OPACITY),
                ChatMemberList.rowAlpha(ghost, 200, 0.0F));
        assertEquals(200, ChatMemberList.rowAlpha(ghost, 200, 1.0F));
        assertEquals(ChatMemberList.HeadingIcon.GHOST,
                ChatMemberList.headingIconOf(
                        LostTalesChatMembersPacket.GHOST_GROUP, false));
        assertEquals(StatCollector.translateToLocal("gui.losttales.character.ghost"),
                ChatMemberList.groupNameOf(ghost));
    }

    @Test
    public void anNpcStandsInItsConversationsListBesideThePlayer() {
        ConversationPage conversation = ConversationPage.npc("Barliman");
        UUID npcId = UUID.randomUUID();
        try {
            ChatChannelIcons.rememberNpc(conversation, npcId, "lotr:barliman");
            ChatChannelIcons.rememberNpcFaction(npcId, "Gondor");
            LostTalesChatMembersPacket.Member me = member("Aldric", "gondor",
                    true);
            List<LostTalesChatMembersPacket.Member> members =
                    ChatMemberList.membersOf(conversation, Arrays.asList(me));
            assertEquals(2, members.size());
            assertEquals("Aldric", members.get(0).getName());
            LostTalesChatMembersPacket.Member npc = members.get(1);
            assertTrue(npc.isNpc());
            assertEquals(npcId, npc.getPlayerId());
            assertEquals("the player's group of the same name", "gondor",
                    npc.getGroupKey());
            assertTrue(ChatMemberList.headOf(npc).npcIdentity);
            List<LostTalesChatMembersPacket.Member> answered = Arrays.asList(me);
            assertEquals(answered, ChatMemberList.membersOf(
                    ConversationPage.of(ChatChannel.GLOBAL), answered));
        } finally {
            ChatChannelIcons.forgetPortraits();
        }
    }

    @Test
    public void theListAsksAgainOnItsOwnClock() {
        long now = 100000L;
        assertTrue("never asked", ClientChatMembers.isDue(now, null, null, true));
        assertFalse("asked a moment ago", ClientChatMembers.isDue(now,
                Long.valueOf(now - 500L), null, true));
        assertTrue("asked, never answered", ClientChatMembers.isDue(now,
                Long.valueOf(now - 1500L), null, true));
        assertFalse("answered lately", ClientChatMembers.isDue(now,
                Long.valueOf(now - 2000L), Long.valueOf(now - 1900L), true));
        assertTrue("answered long ago", ClientChatMembers.isDue(now,
                Long.valueOf(now - 5000L), Long.valueOf(now
                        - ClientChatMembers.REFRESH_MILLIS), true));
        assertTrue("the chat is read as someone else now",
                ClientChatMembers.isDue(now, Long.valueOf(now - 2000L),
                        Long.valueOf(now - 1900L), false));
    }
}
