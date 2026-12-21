package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatChannelAccess;
import com.ninuna.losttales.chat.ChatChannelDescriptor;
import com.ninuna.losttales.chat.ChatChannelScope;
import com.ninuna.losttales.chat.ChatPresentationMode;
import com.ninuna.losttales.chat.ChatRecipientRule;
import com.ninuna.losttales.client.window.PageCategory;
import com.ninuna.losttales.client.window.Tearing;
import com.ninuna.losttales.client.window.View;
import com.ninuna.losttales.client.window.Views;
import com.ninuna.losttales.client.window.Window;
import com.ninuna.losttales.client.window.WindowLayout;
import com.ninuna.losttales.client.window.WindowLayoutStore;
import com.ninuna.losttales.client.window.WindowPlacement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public final class ChatLayoutTest {
    private int changes;

    @Before
    public void reset() {
        TwoWindowLayout.reset();
        this.changes = 0;
        WindowLayout.setChangeListener(new Runnable() {
            @Override
            public void run() {
                changes++;
            }
        });
    }

    @After
    public void cleanUp() {
        WindowLayout.setChangeListener(null);
        ChatLayout.reset();
    }

    @Test
    public void whisperPagesAreRememberedPerPlaceAndClosedOnesStayClosed() {
        ChatLayout.restoreConversations("server:a");
        ConversationPage steve = ConversationPage.whisper("Steve", "Aldric");
        ConversationPage bob = ConversationPage.whisper("Bob", "Bob");
        assertNotNull(WindowLayout.openTab(steve, "w2"));
        assertNotNull(WindowLayout.openTab(bob, "w2"));
        assertTrue(ChatLayout.close(bob));
        assertFalse("closed by hand: a replay may not reopen it",
                ChatLayout.opensByItself(bob));
        ChatLayout.closeConversations();
        assertFalse(WindowLayout.isOpen(steve));
        assertTrue(ChatLayout.opensByItself(bob));
        ChatLayout.restoreConversations("server:b");
        assertFalse("another place has no such page", WindowLayout.isOpen(steve));
        ChatLayout.closeConversations();
        ChatLayout.restoreConversations("server:a");
        assertTrue(WindowLayout.isOpen(steve));
        assertEquals("w2", WindowLayout.windowOf(steve).getId());
        assertFalse(WindowLayout.isOpen(bob));
        assertFalse(ChatLayout.opensByItself(bob));
        assertNotNull(ChatLayout.reopenConversation(bob, "w2"));
        assertTrue(WindowLayout.isOpen(bob));
        assertTrue(ChatLayout.opensByItself(bob));
    }

    @Test
    public void aNewPlayerStartsWithOneWindowOfGlobalAndOoc() {
        ChatLayout.reset();
        assertEquals(1, WindowLayout.windows().size());
        Window window = WindowLayout.windows().get(0);
        assertEquals(Arrays.asList(ChatChannel.GLOBAL, ChatChannel.OOC),
                ChatLayoutViews.channelsOf(window));
        assertEquals(ChatChannel.GLOBAL, ChatLayoutViews.frontChannelOf(window));
        assertEquals(Window.ScreenFill.NONE, window.getFill());
        assertTrue("its own box the default place's",
                WindowPlacement.atDefaultPlace(window));
        assertTrue(window.isLocked());
        assertEquals(Arrays.asList(ChatChannel.PROXIMITY, ChatChannel.FACTION,
                ChatChannel.FELLOWSHIP, ChatChannel.OPERATOR,
                ChatChannel.CONSOLE, ChatChannel.SERVER_LOG),
                ChatLayout.closedChannels());
        assertTrue(ChatLayout.opensByItself(ConversationPage.of(ChatChannel.PROXIMITY)));
        assertTrue(ChatLayout.opensByItself(ConversationPage.of(ChatChannel.FACTION)));
        assertTrue(ChatLayout.opensByItself(ConversationPage.of(ChatChannel.FELLOWSHIP)));
        assertFalse(ChatLayout.opensByItself(ConversationPage.of(ChatChannel.OPERATOR)));
        assertFalse(ChatLayout.opensByItself(ConversationPage.of(ChatChannel.CONSOLE)));
        assertFalse(ChatLayout.opensByItself(ConversationPage.of(ChatChannel.SERVER_LOG)));
        assertFalse(ChatLayout.isFeedPlaced());
        for (String line : WindowLayoutStore.describe()) {
            assertFalse(line, line.startsWith("feed "));
        }

        List<String> written = WindowLayoutStore.describe();
        WindowLayoutStore.load(written);
        assertEquals(1, WindowLayout.windows().size());
        assertEquals(Arrays.asList(ChatChannel.GLOBAL, ChatChannel.OOC),
                ChatLayoutViews.channelsOf(WindowLayout.windows().get(0)));
        assertTrue(WindowPlacement.atDefaultPlace(WindowLayout.windows().get(0)));
        assertTrue(WindowLayout.windows().get(0).isLocked());
        assertFalse(ChatLayout.opensByItself(ConversationPage.of(ChatChannel.SERVER_LOG)));
        assertFalse(ChatLayout.isOpen(ChatChannel.PROXIMITY));
        assertEquals(written, WindowLayoutStore.describe());
    }

    @Test
    public void theTestsTwoWindowsHoldEveryChannel() {
        assertEquals(2, WindowLayout.windows().size());
        Window console = WindowLayout.windows().get(0);
        assertEquals("w1", console.getId());
        assertEquals(Arrays.asList(ChatChannel.CONSOLE,
                ChatChannel.SERVER_LOG, ChatChannel.OPERATOR),
                ChatLayoutViews.channelsOf(console));
        Window conversation = WindowLayout.windows().get(1);
        assertEquals("w2", conversation.getId());
        assertEquals(Arrays.asList(ChatChannel.GLOBAL, ChatChannel.PROXIMITY,
                ChatChannel.FACTION, ChatChannel.OOC,
                ChatChannel.FELLOWSHIP), ChatLayoutViews.channelsOf(conversation));
        assertEquals(ChatChannel.GLOBAL, ChatLayoutViews.frontChannelOf(conversation));
        assertTrue(ChatLayout.closedChannels().isEmpty());
        ChatLayout.setFeedPosition(40.0D, -3.0D, true);
        assertEquals(40.0D, ChatLayout.feedOffsetX(), 0.0D);
        assertEquals(0.0D, ChatLayout.feedOffsetY(), 0.0D);
    }

    @Test
    public void closeRestoreAndMuteKeepIdentityAndNotifyTheStore() {
        assertTrue(ChatLayout.close(ConversationPage.of(ChatChannel.OPERATOR)));
        assertFalse(ChatLayout.isOpen(ChatChannel.OPERATOR));
        assertNull(WindowLayout.windowOf(ConversationPage.of(ChatChannel.OPERATOR)));
        assertEquals(Collections.singletonList(ChatChannel.OPERATOR),
                ChatLayout.closedChannels());
        assertEquals(1, this.changes);
        assertFalse(ChatLayout.close(ConversationPage.of(ChatChannel.OPERATOR)));
        assertTrue(ChatLayoutViews.reopen(ChatChannel.OPERATOR));
        Window channels = WindowLayout.windows().get(1);
        List<ChatChannel> pages = ChatLayoutViews.channelsOf(channels);
        assertEquals(ChatChannel.OPERATOR, pages.get(pages.size() - 1));
        assertEquals("the front page is left alone", ChatChannel.GLOBAL,
                ChatLayoutViews.frontChannelOf(channels));
        assertFalse(ChatLayoutViews.reopen(ChatChannel.OPERATOR));
        assertEquals(2, this.changes);

        ChatLayout.setNotification(ConversationPage.of(ChatChannel.OOC), ChatLineChoice.NOTHING);
        assertTrue(ChatLayout.isMuted(ConversationPage.of(ChatChannel.OOC)));
        assertTrue(ChatLayout.isOpen(ChatChannel.OOC));
        ChatLayout.setNotification(ConversationPage.of(ChatChannel.OOC),
                ChatLineChoice.EVERYTHING);
        assertFalse(ChatLayout.isMuted(ConversationPage.of(ChatChannel.OOC)));
        assertEquals(4, this.changes);
    }

    @Test
    public void closingNeverTouchesTheChoiceAndItSurvivesRestore() {
        ChatLayout.setNotification(ConversationPage.of(ChatChannel.FELLOWSHIP), ChatLineChoice.NOTHING);
        assertTrue(ChatLayout.close(ConversationPage.of(ChatChannel.FELLOWSHIP)));
        assertEquals(ChatLineChoice.NOTHING,
                ChatLayout.notification(ConversationPage.of(ChatChannel.FELLOWSHIP)));
        assertFalse(ChatLayout.isOpen(ChatChannel.FELLOWSHIP));
        assertTrue(ChatLayoutViews.reopen(ChatChannel.FELLOWSHIP));
        assertEquals(ChatLineChoice.NOTHING,
                ChatLayout.notification(ConversationPage.of(ChatChannel.FELLOWSHIP)));
        assertTrue(ChatLayout.close(ConversationPage.of(ChatChannel.OOC)));
        assertEquals(ChatLineChoice.ONLY_MENTIONS,
                ChatLayout.notification(ConversationPage.of(ChatChannel.OOC)));
        assertTrue(ChatLayoutViews.reopen(ChatChannel.OOC));
        assertEquals(ChatLineChoice.ONLY_MENTIONS,
                ChatLayout.notification(ConversationPage.of(ChatChannel.OOC)));
        assertTrue(ChatLayout.close(ConversationPage.of(ChatChannel.OOC)));
        ChatLayout.setNotification(ConversationPage.of(ChatChannel.OOC),
                ChatLineChoice.EVERYTHING);
        ChatLayout.setFeedChoice(ConversationPage.of(ChatChannel.OOC),
                ChatLineChoice.NOTHING);
        assertTrue(ChatLayoutViews.reopen(ChatChannel.OOC));
        assertEquals(ChatLineChoice.EVERYTHING,
                ChatLayout.notification(ConversationPage.of(ChatChannel.OOC)));
        assertEquals(ChatLineChoice.NOTHING,
                ChatLayout.feedChoice(ConversationPage.of(ChatChannel.OOC)));
    }

    @Test
    public void movingTheFeedLeavesEveryWindowAlone() {
        Window console = WindowLayout.window("w1");
        Window conversation = WindowLayout.window("w2");
        double consoleX = console.getOffsetX();
        double consoleY = console.getOffsetY();
        double conversationX = conversation.getOffsetX();
        double conversationY = conversation.getOffsetY();
        this.changes = 0;

        ChatLayout.setFeedPosition(35.0D, 60.0D, false);
        assertEquals(0, this.changes);
        ChatLayout.setFeedPosition(40.0D, 55.0D, true);
        assertEquals(1, this.changes);

        assertEquals(40.0D, ChatLayout.feedOffsetX(), 0.0D);
        assertEquals(55.0D, ChatLayout.feedOffsetY(), 0.0D);
        assertEquals(2, WindowLayout.windows().size());
        assertEquals(consoleX, console.getOffsetX(), 0.0D);
        assertEquals(consoleY, console.getOffsetY(), 0.0D);
        assertEquals(conversationX, conversation.getOffsetX(), 0.0D);
        assertEquals(conversationY, conversation.getOffsetY(), 0.0D);
    }

    @Test
    public void eachKindOfConversationStartsWithItsOwnNotifications() {
        for (ChatChannel channel : ChatChannel.presentationOrder()) {
            ConversationPage page = ConversationPage.of(channel);
            assertEquals(channel.getId(), ChatLineChoice.ONLY_MENTIONS,
                    ChatLayout.notification(page));
            assertEquals(channel.getId(), ChatLineChoice.EVERYTHING,
                    ChatLayout.feedChoice(page));
        }
        ConversationPage whisper = ConversationPage.whisper("Bilbo", "");
        ConversationPage asCharacter = ConversationPage.whisper("Bilbo", "", "aldric");
        ConversationPage npc = ConversationPage.npc("Grey Wanderer");
        assertEquals(ChatLineChoice.EVERYTHING, ChatLayout.notification(whisper));
        assertEquals(ChatLineChoice.EVERYTHING,
                ChatLayout.notification(asCharacter));
        assertEquals(ChatLineChoice.EVERYTHING, ChatLayout.notification(npc));
        assertEquals(ChatLineChoice.EVERYTHING, ChatLayout.feedChoice(whisper));
        assertEquals(ChatLineChoice.EVERYTHING, ChatLayout.feedChoice(npc));
        assertTrue(ChatLayout.chimes(whisper, false));
        assertTrue(ChatLayout.chimes(npc, false));
        assertTrue(ChatLayout.chimes(npc, true));
        assertFalse(ChatLayout.chimes(ConversationPage.of(ChatChannel.GLOBAL), false));
        assertTrue(ChatLayout.chimes(ConversationPage.of(ChatChannel.GLOBAL), true));
        assertTrue(ChatLayout.notificationPages().isEmpty());
        assertTrue(ChatLayout.feedChoicePages().isEmpty());
    }

    @Test
    public void notificationsDecideWhichLinesChime() {
        ConversationPage fellowship = ConversationPage.of(ChatChannel.FELLOWSHIP);
        ConversationPage ooc = ConversationPage.of(ChatChannel.OOC);
        ChatLayout.setNotification(fellowship, ChatLineChoice.NOTHING);
        assertTrue(ChatLayout.isMuted(fellowship));
        assertFalse(ChatLayout.chimes(fellowship, true));
        assertEquals(ChatLineChoice.EVERYTHING, ChatLayout.feedChoice(fellowship));
        ChatLayout.setNotification(ooc, ChatLineChoice.EVERYTHING);
        assertFalse(ChatLayout.isMuted(ooc));
        assertTrue(ChatLayout.chimes(ooc, true));
        assertTrue(ChatLayout.chimes(ooc, false));
        assertEquals(2, this.changes);
        ChatLayout.setNotification(fellowship, ChatLineChoice.NOTHING);
        assertEquals(2, this.changes);
        assertTrue(ChatLayout.close(ConversationPage.of(ChatChannel.FELLOWSHIP)));
        assertEquals(ChatLineChoice.NOTHING, ChatLayout.notification(fellowship));
        assertEquals(Arrays.asList(fellowship, ooc), ChatLayout.notificationPages());
        ChatLayout.setNotification(ooc, ChatLineChoice.ONLY_MENTIONS);
        assertEquals(Collections.singletonList(fellowship),
                ChatLayout.notificationPages());
        ChatLayout.setNotification(ooc, ChatLineChoice.EVERYTHING);
        ConversationPage whisper = ChatLayout.openWhisper("Bilbo", "", null);
        ChatLayout.setNotification(whisper, ChatLineChoice.ONLY_MENTIONS);
        assertFalse(ChatLayout.chimes(whisper, false));
        assertTrue(ChatLayout.chimes(whisper, true));
        ConversationPage wanderer = ChatLayout.openTab(ConversationPage.npc("Grey Wanderer"),
                "w2");
        ChatLayout.setNotification(wanderer, ChatLineChoice.NOTHING);
        ChatLayout.setFeedChoice(wanderer, ChatLineChoice.NOTHING);
        assertTrue(ChatLayout.isMuted(wanderer));
        assertFalse(ChatLayout.notificationPages().contains(wanderer));
        assertFalse(ChatLayout.feedChoicePages().contains(wanderer));
        ChatLayout.closeConversations();
        assertEquals(ChatLineChoice.ONLY_MENTIONS,
                ChatLayout.notification(whisper));
        assertEquals(ChatLineChoice.EVERYTHING,
                ChatLayout.notification(wanderer));
        assertEquals(ChatLineChoice.EVERYTHING, ChatLayout.feedChoice(wanderer));
        assertEquals(ChatLineChoice.NOTHING, ChatLayout.notification(fellowship));
    }

    @Test
    public void showInFeedIsItsOwnChoice() {
        ConversationPage ooc = ConversationPage.of(ChatChannel.OOC);
        ChatLayout.setFeedChoice(ooc, ChatLineChoice.NOTHING);
        assertEquals(ChatLineChoice.NOTHING, ChatLayout.feedChoice(ooc));
        assertFalse(ChatLayout.isMuted(ooc));
        assertEquals(ChatLineChoice.ONLY_MENTIONS, ChatLayout.notification(ooc));
        assertTrue(ChatLayout.chimes(ooc, true));
        ChatLayout.setNotification(ooc, ChatLineChoice.NOTHING);
        assertEquals(ChatLineChoice.NOTHING, ChatLayout.feedChoice(ooc));
        assertEquals(2, this.changes);
        ChatLayout.setFeedChoice(ooc, ChatLineChoice.NOTHING);
        assertEquals(2, this.changes);
        ChatLayout.setFeedChoice(ooc, ChatLineChoice.EVERYTHING);
        assertTrue(ChatLayout.feedChoicePages().isEmpty());
        ChatLayout.setFeedChoice(ooc, ChatLineChoice.ONLY_MENTIONS);
        assertEquals(Collections.singletonList(ooc), ChatLayout.feedChoicePages());
        assertEquals(ChatLineChoice.NOTHING, ChatLayout.notification(ooc));
    }

    @Test
    public void onlyChoicesAwayFromTheDefaultAreWritten() {
        ConversationPage alex = ChatLayout.openWhisper("Alex", "", "w2");
        ConversationPage bob = ChatLayout.openWhisper("Bob", "", "w2");
        ConversationPage wanderer = ChatLayout.openTab(ConversationPage.npc("Grey Wanderer"),
                "w2");
        ChatLayout.setNotification(alex, ChatLineChoice.ONLY_MENTIONS);
        ChatLayout.setNotification(bob, ChatLineChoice.EVERYTHING);
        ChatLayout.setNotification(ConversationPage.of(ChatChannel.GLOBAL),
                ChatLineChoice.EVERYTHING);
        ChatLayout.setNotification(ConversationPage.of(ChatChannel.OOC),
                ChatLineChoice.ONLY_MENTIONS);
        ChatLayout.setFeedChoice(ConversationPage.of(ChatChannel.SERVER_LOG),
                ChatLineChoice.NOTHING);
        ChatLayout.setFeedChoice(alex, ChatLineChoice.ONLY_MENTIONS);
        ChatLayout.setFeedChoice(ConversationPage.of(ChatChannel.FELLOWSHIP),
                ChatLineChoice.EVERYTHING);
        ChatLayout.setNotification(wanderer, ChatLineChoice.NOTHING);
        ChatLayout.setFeedChoice(wanderer, ChatLineChoice.NOTHING);
        List<String> lines = WindowLayoutStore.describe();
        List<String> choices = new ArrayList<String>();
        for (String line : lines) {
            if (line.startsWith("notify\t") || line.startsWith("feedchoice\t")) {
                choices.add(line);
            }
        }
        assertEquals(Arrays.asList(
                "notify\teverything\tglobal",
                "notify\tmentions\twhisper:Alex",
                "feedchoice\tnothing\tserver_log",
                "feedchoice\tmentions\twhisper:Alex"), choices);
        lines.add("notify\tnothing\tnpc:Grey Wanderer");
        lines.add("feedchoice\tnothing\tnpc:Grey Wanderer");
        TwoWindowLayout.reset();
        WindowLayoutStore.load(lines);
        assertEquals(ChatLineChoice.ONLY_MENTIONS, ChatLayout.notification(alex));
        assertEquals(ChatLineChoice.ONLY_MENTIONS, ChatLayout.feedChoice(alex));
        assertEquals(ChatLineChoice.EVERYTHING, ChatLayout.notification(bob));
        assertEquals(ChatLineChoice.EVERYTHING,
                ChatLayout.notification(ConversationPage.of(ChatChannel.GLOBAL)));
        assertEquals(ChatLineChoice.NOTHING,
                ChatLayout.feedChoice(ConversationPage.of(ChatChannel.SERVER_LOG)));
        assertEquals(ChatLineChoice.EVERYTHING,
                ChatLayout.notification(wanderer));
        assertEquals(ChatLineChoice.EVERYTHING, ChatLayout.feedChoice(wanderer));
        assertEquals(choices.size(), ChatLayout.notificationPages().size()
                + ChatLayout.feedChoicePages().size());
    }

    @Test
    public void theNpcPagesQuietLongestCloseFirst() {
        ConversationPage bilbo = ConversationPage.npc("Bilbo");
        ConversationPage frodo = ConversationPage.npc("Frodo");
        ConversationPage sam = ConversationPage.npc("Sam");
        ConversationPage merry = ConversationPage.npc("Merry");
        java.util.Map<ConversationPage, Long> open =
                new java.util.LinkedHashMap<ConversationPage, Long>();
        open.put(sam, Long.valueOf(3L));
        open.put(bilbo, Long.valueOf(1L));
        open.put(merry, Long.valueOf(4L));
        open.put(frodo, Long.valueOf(2L));
        java.util.Set<ConversationPage> none = Collections.<ConversationPage>emptySet();
        assertEquals(Arrays.asList(bilbo, frodo),
                ChatLayout.npcPagesToClose(open, none, 2));
        assertEquals(Collections.singletonList(bilbo),
                ChatLayout.npcPagesToClose(open, none, 3));
        assertTrue(ChatLayout.npcPagesToClose(open, none, 4).isEmpty());
        assertTrue(ChatLayout.npcPagesToClose(open, none, 10).isEmpty());
        java.util.Set<ConversationPage> exempt = new java.util.HashSet<ConversationPage>(
                Arrays.asList(bilbo, merry));
        assertEquals(Arrays.asList(frodo, sam),
                ChatLayout.npcPagesToClose(open, exempt, 2));
        assertEquals(Arrays.asList(frodo, sam),
                ChatLayout.npcPagesToClose(open, exempt, 1));
    }

    @Test
    public void onlyTheLastNpcConversationsStayOpenByThemselves() {
        List<ConversationPage> npcs = new ArrayList<ConversationPage>();
        for (String name : Arrays.asList("Bilbo", "Frodo", "Sam", "Merry",
                "Pippin")) {
            ConversationPage npc = ConversationPage.npc(name);
            npcs.add(npc);
            ChatLayout.noteNpcSpoke(npc);
            assertNotNull(ChatLayout.openTab(npc, "w2"));
        }
        assertTrue(ChatLayout.npcConversations(true).isEmpty());
        assertTrue(WindowLayout.moveTab(npcs.get(1), "w1", 0));
        WindowLayout.setActiveTab(ConversationPage.of(ChatChannel.CONSOLE));
        WindowLayout.setActiveTab(ConversationPage.of(ChatChannel.GLOBAL));
        assertTrue(WindowLayout.setLocked("w1", true));
        ChatLayout.closeQuietNpcConversations(npcs.get(4), 3);
        assertFalse(ChatLayout.isOpen(npcs.get(0)));
        assertFalse(ChatLayout.isOpen(npcs.get(1)));
        assertTrue(ChatLayout.isOpen(npcs.get(2)));
        assertTrue(ChatLayout.isOpen(npcs.get(4)));
        assertEquals(Arrays.asList(npcs.get(1), npcs.get(0)),
                ChatLayout.npcConversations(true));
        assertFalse(ChatLayout.npcConversations(true).isEmpty());
        WindowLayout.setActiveTab(npcs.get(2));
        ClientChatChannelState.setDraft(npcs.get(3), "Well met");
        try {
            ChatLayout.closeQuietNpcConversations(npcs.get(4), 1);
        } finally {
            ClientChatChannelState.setDraft(npcs.get(3), "");
        }
        assertTrue(ChatLayout.isOpen(npcs.get(2)));
        assertTrue(ChatLayout.isOpen(npcs.get(3)));
        assertTrue(ChatLayout.isOpen(npcs.get(4)));
        ChatLayout.noteNpcSpoke(npcs.get(0));
        assertEquals(Arrays.asList(npcs.get(0), npcs.get(1)),
                ChatLayout.npcConversations(true));
        ChatLayout.openWhisper("Alex", "", "w2");
        ChatLayout.closeQuietNpcConversations(npcs.get(4), 1);
        assertTrue(ChatLayout.isOpen(ConversationPage.whisper("Alex", "")));
        ChatLayout.closeConversations();
        assertTrue(ChatLayout.npcConversations(true).isEmpty());
        assertTrue(ChatLayout.npcConversations(true).isEmpty());
    }

    @Test
    public void theSessionRemembersTheLatestNpcConversationsOnly() {
        for (int index = 0; index < ChatLayout.MAX_NPC_CONVERSATIONS + 6;
                index++) {
            ChatLayout.noteNpcSpoke(ConversationPage.npc("Orc " + index));
        }
        ChatLayout.noteNpcSpoke(ConversationPage.whisper("Alex", ""));
        List<ConversationPage> closed = ChatLayout.npcConversations(true);
        assertEquals(ChatLayout.MAX_NPC_CONVERSATIONS, closed.size());
        assertEquals(ConversationPage.npc("Orc " + (ChatLayout.MAX_NPC_CONVERSATIONS + 5)),
                closed.get(0));
        assertEquals(ConversationPage.npc("Orc 6"), closed.get(closed.size() - 1));
        ChatLayout.reset();
        assertTrue(ChatLayout.npcConversations(true).isEmpty());
    }

    @Test
    public void staffTalkAndTheConsolesOpenOnlyByHand() {
        ConversationPage operator = ConversationPage.of(ChatChannel.OPERATOR);
        assertTrue(ChatLayout.close(operator));
        assertFalse(ChatLayout.opensByItself(operator));
        assertTrue(ChatLayoutViews.reopen(ChatChannel.OPERATOR));
        assertTrue(ChatLayout.close(operator));
        assertFalse(ChatLayout.opensByItself(operator));
        assertFalse(ChatLayout.opensByItself(
                ConversationPage.of(ChatChannel.CONSOLE)));
        ConversationPage fellowship = ConversationPage.of(ChatChannel.FELLOWSHIP);
        assertTrue(ChatLayout.close(fellowship));
        assertTrue(ChatLayout.opensByItself(fellowship));
        assertEquals(ChatLineChoice.ONLY_MENTIONS,
                ChatLayout.notification(fellowship));
    }

    @Test
    public void raisingAWindowBringsItToTheFrontOfTheStack() {
        Window w1 = WindowLayout.window("w1");
        Window w2 = WindowLayout.window("w2");
        assertEquals(Arrays.asList(w1, w2), WindowLayout.stacked());
        WindowLayout.raise("w1");
        assertEquals(Arrays.asList(w2, w1), WindowLayout.stacked());
        WindowLayout.raise("w2");
        assertEquals(Arrays.asList(w1, w2), WindowLayout.stacked());
        WindowLayout.raise("nope");
        assertEquals(Arrays.asList(w1, w2), WindowLayout.stacked());
        assertEquals(0, this.changes);
        Window w3 = Tearing.off(ConversationPage.of(ChatChannel.FELLOWSHIP), 50.0D,
                50.0D);
        assertNotNull(w3);
        assertEquals(Arrays.asList(w3, w1, w2), WindowLayout.stacked());
        WindowLayout.raise(w3.getId());
        assertEquals(Arrays.asList(w1, w2, w3), WindowLayout.stacked());
        assertTrue(WindowLayout.moveTab(ConversationPage.of(ChatChannel.FELLOWSHIP), "w2", 0));
        assertEquals(Arrays.asList(w1, w2), WindowLayout.stacked());
        ChatLayout.reset();
        assertEquals(WindowLayout.windows(), WindowLayout.stacked());
    }

    @Test
    public void everyPageClosesAndTheEmptyLayoutIsValid() {
        assertEquals(8, WindowLayout.order().size());
        List<ChatChannel> order = new ArrayList<ChatChannel>(
                ChatLayoutViews.orderChannels());
        for (int index = 0; index < order.size(); index++) {
            assertTrue(WindowLayout.isClosable(ConversationPage.of(order.get(index))));
            assertTrue(ChatLayout.close(ConversationPage.of(order.get(index))));
        }
        assertEquals(0, WindowLayout.order().size());
        assertTrue(WindowLayout.isEmpty());
        assertTrue(WindowLayout.windows().isEmpty());
        assertEquals(order.size(),
                ChatLayout.closedChannels().size());
        assertFalse(WindowLayout.isClosable(ConversationPage.of(order.get(0))));
        assertFalse(ChatLayout.close(ConversationPage.of(order.get(0))));
        assertFalse(ChatLayoutViews.reopen(order.get(0)));
        assertNull(ChatLayout.openTab(ConversationPage.whisper("Someone", ""),
                null));
        assertTrue(WindowLayout.isEmpty());
        assertNotNull(WindowLayout.openByHand(
                ConversationPage.of(order.get(0)), null));
        assertTrue(WindowLayout.isClosable(ConversationPage.of(order.get(0))));
        assertEquals(1, WindowLayout.windows().size());
        assertEquals(Collections.singletonList(order.get(0)),
                ChatLayoutViews.orderChannels());
        assertEquals(order.get(0),
                ChatLayoutViews.frontChannelOf(WindowLayout.windows().get(0)));
        for (int round = 0; round < 5; round++) {
            assertTrue(ChatLayout.close(ConversationPage.of(order.get(0))));
            assertTrue(WindowLayout.isEmpty());
            assertNotNull(WindowLayout.openByHand(
                    ConversationPage.of(order.get(0)), null));
        }
        assertEquals(1, WindowLayout.order().size());
    }

    @Test
    public void closingAWindowKeepsItsChannels() {
        assertFalse(WindowLayout.closeWindow("nope"));
        assertTrue(WindowLayout.setLocked("w1", true));
        List<ChatChannel> held = ChatLayoutViews.channelsOf(
                WindowLayout.window("w1"));
        assertFalse("a locked window stays", WindowLayout.closeWindow("w1"));
        assertEquals(held, ChatLayoutViews.channelsOf(WindowLayout.window("w1")));
        assertTrue(WindowLayout.setLocked("w1", false));
        assertTrue(WindowLayout.closeWindow("w1"));
        assertNull(WindowLayout.window("w1"));
        assertEquals(1, WindowLayout.windows().size());
        assertTrue(ChatLayout.closedChannels().contains(ChatChannel.CONSOLE));
        assertTrue(ChatLayoutViews.reopen(ChatChannel.CONSOLE, "w2"));
        assertTrue(WindowLayout.closeWindow("w2"));
        assertTrue(WindowLayout.isEmpty());
    }

    @Test
    public void groupsOfTabsMoveTogetherAndKeepTheirOrder() {
        List<ChatChannel> start = ChatLayoutViews.channelsOf(WindowLayout.window("w2"));
        List<ConversationPage> group = Arrays.asList(
                ConversationPage.of(start.get(3)), ConversationPage.of(start.get(1)));
        assertTrue(WindowLayout.moveTabs(group, "w2", 0));
        List<ChatChannel> moved = ChatLayoutViews.channelsOf(WindowLayout.window("w2"));
        assertEquals(start.size(), moved.size());
        assertEquals(start.get(1), moved.get(0));
        assertEquals(start.get(3), moved.get(1));
        assertEquals(start.get(0), moved.get(2));
        assertTrue(WindowLayout.moveTabs(group, "w1", 0));
        assertEquals(Arrays.asList(start.get(1), start.get(3),
                ChatChannel.CONSOLE, ChatChannel.SERVER_LOG,
                ChatChannel.OPERATOR),
                ChatLayoutViews.channelsOf(WindowLayout.window("w1")));
        assertEquals(start.get(3),
                ChatLayoutViews.frontChannelOf(WindowLayout.window("w1")));
        assertFalse(WindowLayout.window("w2").contains(ConversationPage.of(start.get(1))));
        Window detached = Tearing.off(group, 20.0D, 30.0D);
        assertNotNull(detached);
        assertEquals(Arrays.asList(start.get(1), start.get(3)),
                ChatLayoutViews.channelsOf(detached));
        assertEquals(Arrays.asList(ChatChannel.CONSOLE,
                ChatChannel.SERVER_LOG, ChatChannel.OPERATOR),
                ChatLayoutViews.channelsOf(WindowLayout.window("w1")));
        assertFalse(WindowLayout.moveTabs(Arrays.asList(
                ConversationPage.of(start.get(1)), ConversationPage.of(ChatChannel.CONSOLE)),
                "w1", 0));
        assertEquals(Arrays.asList(start.get(1), start.get(3)),
                ChatLayoutViews.channelsOf(detached));
    }

    @Test
    public void aTornOffWindowStandsWhereItWasDroppedAndUnlocked() {
        Window source = WindowLayout.window("w1");
        Window detached = Tearing.off(ConversationPage.of(ChatChannel.CONSOLE),
                20.0D, 30.0D);
        assertNotNull(detached);
        assertTrue(detached != source);
        assertEquals(Tearing.HEIGHT, detached.getOwnHeight(), 0.0D);
        assertEquals(Tearing.WIDTH, detached.getOwnWidth());
        assertEquals(20.0D, detached.getOffsetX(), 0.0D);
        assertFalse(detached.isLocked());
    }

    @Test
    public void everyWindowIsEqualAndTheLastOneIsNoDifferent() {
        assertTrue(WindowLayout.moveTab(ConversationPage.of(ChatChannel.CONSOLE), "w2", 0));
        assertTrue(WindowLayout.moveTab(ConversationPage.of(ChatChannel.SERVER_LOG),
                "w2", 99));
        assertTrue(WindowLayout.moveTab(ConversationPage.of(ChatChannel.OPERATOR), "w2", 99));
        assertNull(WindowLayout.window("w1"));
        assertEquals(1, WindowLayout.windows().size());
        assertEquals(ChatChannel.CONSOLE,
                ChatLayoutViews.channelsOf(WindowLayout.windows().get(0)).get(0));
        for (ChatChannel channel : ChatChannel.presentationOrder()) {
            if (channel != ChatChannel.CONSOLE) {
                ChatLayout.close(ConversationPage.of(channel));
            }
        }
        assertEquals(1, ChatLayoutViews.channelsOf(WindowLayout.windows().get(0)).size());
        ChatChannel last = ChatLayoutViews.channelsOf(WindowLayout.windows().get(0)).get(0);
        WindowLayout.setLocked(WindowLayout.windows().get(0).getId(), true);
        assertNull(Tearing.off(ConversationPage.of(last), 10.0D, 20.0D));
        WindowLayout.setLocked(WindowLayout.windows().get(0).getId(), false);
        assertSame(WindowLayout.windows().get(0),
                Tearing.off(ConversationPage.of(last), 10.0D, 20.0D));
        assertEquals(1, WindowLayout.windows().size());
        assertEquals(10.0D, WindowLayout.windows().get(0).getOffsetX(), 0.0D);
        assertEquals(20.0D, WindowLayout.windows().get(0).getOffsetY(), 0.0D);
        assertTrue(WindowLayout.setPosition(
                WindowLayout.windows().get(0).getId(), 1.0D, 2.0D, true));
        assertEquals(1.0D, WindowLayout.windows().get(0).getOffsetX(), 0.0D);
    }

    @Test
    public void reorderDetachDockAndEmptyWindowLifecycle() {
        assertTrue(WindowLayout.moveTab(ConversationPage.of(ChatChannel.OOC), "w2", 0));
        assertEquals(ChatChannel.OOC,
                ChatLayoutViews.channelsOf(WindowLayout.window("w2")).get(0));
        assertFalse(WindowLayout.moveTab(ConversationPage.of(ChatChannel.OOC), "w2", 0));

        Window fellowship = Tearing.off(ConversationPage.of(ChatChannel.FELLOWSHIP),
                60.0D, 120.0D);
        assertNotNull(fellowship);
        assertEquals("w3", fellowship.getId());
        assertEquals(Collections.singletonList(ChatChannel.FELLOWSHIP),
                ChatLayoutViews.channelsOf(fellowship));
        assertEquals(ChatChannel.FELLOWSHIP, ChatLayoutViews.frontChannelOf(fellowship));
        assertEquals(60.0D, fellowship.getOffsetX(), 0.0D);
        assertEquals(120.0D, fellowship.getOffsetY(), 0.0D);
        assertEquals(3, WindowLayout.windows().size());
        assertSame(fellowship, WindowLayout.windowOf(ConversationPage.of(ChatChannel.FELLOWSHIP)));
        assertFalse(WindowLayout.window("w2").contains(ConversationPage.of(ChatChannel.FELLOWSHIP)));
        List<ChatChannel> order = ChatLayoutViews.orderChannels();
        assertEquals(ChatChannel.FELLOWSHIP, order.get(order.size() - 1));

        assertTrue(WindowLayout.moveTab(ConversationPage.of(ChatChannel.FACTION), "w3", 0));
        assertEquals(Arrays.asList(ChatChannel.FACTION, ChatChannel.FELLOWSHIP),
                ChatLayoutViews.channelsOf(fellowship));
        assertEquals(ChatChannel.FACTION, ChatLayoutViews.frontChannelOf(fellowship));

        Window moved = Tearing.off(ConversationPage.of(ChatChannel.FACTION),
                5.0D, 5.0D);
        assertNotNull(moved);
        assertEquals("w4", moved.getId());
        assertEquals(4, WindowLayout.windows().size());
        assertSame(fellowship, Tearing.off(ConversationPage.of(ChatChannel.FELLOWSHIP),
                1.0D, 2.0D));
        assertEquals(1.0D, fellowship.getOffsetX(), 0.0D);
        assertEquals(4, WindowLayout.windows().size());

        assertTrue(WindowLayout.moveTab(ConversationPage.of(ChatChannel.FELLOWSHIP), "w2", 99));
        assertNull(WindowLayout.window("w3"));
        assertEquals(3, WindowLayout.windows().size());
        List<ChatChannel> pages = ChatLayoutViews.channelsOf(WindowLayout.window("w2"));
        assertEquals(ChatChannel.FELLOWSHIP, pages.get(pages.size() - 1));
        assertTrue(ChatLayout.close(ConversationPage.of(ChatChannel.FACTION)));
        assertNull(WindowLayout.window("w4"));
        assertEquals(Collections.singletonList(ChatChannel.FACTION),
                ChatLayout.closedChannels());
    }

    @Test
    public void aLockedWindowKeepsItsPlaceItsSizeAndItsPages() {
        ConversationPage global = ConversationPage.of(ChatChannel.GLOBAL);
        ConversationPage ooc = ConversationPage.of(ChatChannel.OOC);
        ConversationPage operator = ConversationPage.of(ChatChannel.OPERATOR);
        assertTrue(WindowLayout.setLocked("w2", true));
        assertFalse(WindowLayout.setLocked("w2", true));
        List<ChatChannel> held = ChatLayoutViews.channelsOf(
                WindowLayout.window("w2"));
        assertFalse(WindowLayout.isClosable(global));
        assertFalse(ChatLayout.close(global));
        assertFalse("no reorder", WindowLayout.moveTab(ooc, "w2", 0));
        assertFalse("none leaves", WindowLayout.moveTab(ooc, "w1", 0));
        assertFalse("none arrives", WindowLayout.moveTab(operator, "w2", 0));
        assertFalse(WindowLayout.addTab("w2", ConversationPage.whisper("Bilbo", "")));
        assertNull(Tearing.off(ooc, 1.0D, 1.0D));
        assertFalse(WindowLayout.resetWindow("w2"));
        assertFalse(WindowLayout.closeWindow("w2"));
        assertEquals(held, ChatLayoutViews.channelsOf(WindowLayout.window("w2")));
        ChatLayout.setNotification(ooc, ChatLineChoice.NOTHING);
        assertTrue(ChatLayout.isMuted(ConversationPage.of(ChatChannel.OOC)));
        assertTrue(WindowLayout.setLocked("w2", false));
        assertTrue(ChatLayout.close(global));
        assertFalse(WindowLayout.setPosition("nope", 1.0D, 1.0D, true));
    }

    @Test
    public void aPageOpeningPassesLockedWindowsBy() {
        Window w3 = Tearing.off(ConversationPage.of(ChatChannel.OOC), 10.0D,
                10.0D);
        WindowLayout.setLocked("w2", true);
        ConversationPage bilbo = ConversationPage.whisper("Bilbo", "");
        assertNotNull(WindowLayout.openTab(bilbo, "w2"));
        assertEquals(w3, WindowLayout.windowOf(bilbo));
        WindowLayout.setLocked(w3.getId(), true);
        WindowLayout.raise("w2");
        int before = WindowLayout.windows().size();
        ConversationPage frodo = ChatLayout.openTab(ConversationPage.whisper("Frodo", ""),
                "w2");
        assertNotNull(frodo);
        assertEquals(before + 1, WindowLayout.windows().size());
        Window own = WindowLayout.windowOf(frodo);
        assertEquals(1, own.getTabs().size());
        assertFalse(own.isLocked());
        assertFalse("a step on from the window asked for",
                WindowPlacement.atDefaultPlace(own));
        List<Window> stacked = WindowLayout.stacked();
        assertSame("it opens in front of the window asked for", own,
                stacked.get(stacked.size() - 1));
        ConversationPage sam = ChatLayout.openTab(ConversationPage.whisper("Sam", ""), null);
        assertEquals(before + 1, WindowLayout.windows().size());
        assertSame(own, WindowLayout.windowOf(sam));
        assertNull("nothing waits unread there yet",
                ChatLayout.waitingInOwnWindow());
        ChatLayout.closeConversations();
        assertNull(ChatLayout.waitingInOwnWindow());
    }

    @Test
    public void aPageThatEndsByItselfLeavesALockedWindowAndComesBackToIt() {
        ChatLayout.restoreConversations("server:a");
        ConversationPage whisper = ChatLayout.openWhisper("Bilbo", "", "w2");
        assertEquals("w2", WindowLayout.windowOf(whisper).getId());
        WindowLayout.setLocked("w2", true);
        assertFalse(ChatLayout.close(whisper));
        ChatLayout.closeConversations();
        assertFalse(WindowLayout.isOpen(whisper));
        ChatLayout.restoreConversations("server:a");
        assertEquals("w2", WindowLayout.windowOf(whisper).getId());
        assertTrue(WindowLayout.window("w2").isLocked());
    }

    @Test
    public void aConversationOpeningByItselfJoinsAnUnlockedConversationWindow() {
        Window w3 = Tearing.off(ConversationPage.of(ChatChannel.OOC), 10.0D,
                10.0D);
        int before = WindowLayout.windows().size();
        WindowLayout.raise("w2");
        ConversationPage whisper = ChatLayout.openWhisper("Bilbo", "", null);
        assertNotNull(whisper);
        assertEquals("w2", WindowLayout.windowOf(whisper).getId());
        WindowLayout.setLocked("w2", true);
        ConversationPage frodo = ChatLayout.openWhisper("Frodo", "", null);
        assertEquals("the front one locked, the other takes it", w3,
                WindowLayout.windowOf(frodo));
        assertEquals(before, WindowLayout.windows().size());
    }

    @Test
    public void withNoChatWindowAConversationWaitsForTheChatView() {
        assertTrue(WindowLayout.closeWindow("w1"));
        assertTrue(WindowLayout.closeWindow("w2"));
        View chat = Views.of(PageCategory.CHANNELS);
        assertFalse(WindowLayout.hasWindowIn(chat));
        assertNull(ChatLayout.openTab(ConversationPage.of(ChatChannel.PROXIMITY), null));
        assertTrue(WindowLayout.buildView(chat));
        Window first = WindowLayout.windowOf(ConversationPage.of(ChatChannel.GLOBAL));
        assertNotNull(first);
        assertEquals(Arrays.asList(ChatChannel.GLOBAL, ChatChannel.OOC,
                ChatChannel.PROXIMITY), ChatLayoutViews.channelsOf(first));
        assertEquals(ChatChannel.GLOBAL, ChatLayoutViews.frontChannelOf(first));
        assertEquals(Window.ScreenFill.NONE, first.getFill());
        assertTrue(first.isLocked());
        assertFalse("built once", WindowLayout.buildView(chat));
        WindowLayout.setLocked(first.getId(), false);
        assertTrue(WindowLayout.closeWindow(first.getId()));
        ConversationPage whisper = ChatLayout.openWhisper("Frodo", "", null);
        assertNotNull("asked for, it opens a window of its own", whisper);
        assertEquals(chat, WindowLayout.viewOf(WindowLayout.windowOf(whisper)));
    }

    @Test
    public void anArrivingConversationPrefersTheWindowLastBroughtToTheFront() {
        Window w3 = Tearing.off(ConversationPage.of(ChatChannel.OOC), 10.0D,
                10.0D);
        WindowLayout.raise(w3.getId());
        assertEquals(w3, WindowLayout.windowOf(
                ChatLayout.openWhisper("Bilbo", "", null)));
        WindowLayout.raise("w2");
        assertEquals("w2", WindowLayout.windowOf(
                ChatLayout.openWhisper("Frodo", "", null)).getId());
        assertEquals(w3, WindowLayout.windowOf(
                ChatLayout.openWhisper("Sam", "", w3.getId())));
        assertEquals("the consoles' window is another view's", "w2",
                WindowLayout.windowOf(ChatLayout.openWhisper("Pippin", "",
                        "w1")).getId());
        assertTrue(WindowLayout.setLocked(w3.getId(), true));
        assertEquals("w2", WindowLayout.windowOf(
                ChatLayout.openWhisper("Merry", "", w3.getId())).getId());
    }

    @Test
    public void aNewWindowStandsInFrontAStepOnFromTheFrontWindow() {
        WindowLayout.setWindowHeight("w2", 150.0D, true);
        WindowLayout.setWindowWidth("w2", 200, true);
        WindowLayout.raise("w2");
        assertTrue(WindowLayout.setLocked("w2", true));
        ConversationPage plus = ConversationPage.whisper("Frodo", "");
        assertNotNull(WindowLayout.openByHand(plus, null));
        Window opened = WindowLayout.windowOf(plus);
        java.util.List<Window> order = WindowLayout.stacked();
        assertSame(opened, order.get(order.size() - 1));
        assertFalse(opened.isLocked());
        assertEquals(150.0D, opened.getOwnHeight(), 0.0D);
        assertEquals(200, opened.getOwnWidth());
    }

    @Test
    public void onlyThePagesBoundHowManyWindowsStand() {
        List<ChatChannel> order = ChatChannel.presentationOrder();
        for (ChatChannel channel : order) {
            Window source = WindowLayout.windowOf(ConversationPage.of(channel));
            if (ChatLayoutViews.channelsOf(source).size() > 1) {
                assertNotNull(Tearing.off(ConversationPage.of(channel), 0.0D, 0.0D));
            }
        }
        for (Window window : WindowLayout.windows()) {
            assertEquals(1, ChatLayoutViews.channelsOf(window).size());
        }
        int before = WindowLayout.windows().size();
        for (int index = 0; index < 12; index++) {
            ConversationPage friend = ChatLayout.openTab(
                    ConversationPage.whisper("Friend" + index, ""), "w2");
            assertNotNull(Tearing.off(friend, 0.0D, 0.0D));
        }
        assertEquals(before + 12, WindowLayout.windows().size());
        assertTrue(WindowLayout.windows().size() <= WindowLayout.order().size());
    }

    @Test
    public void aWindowAddedWithAnOpenPageLeavesItWhereItIs() {
        ConversationPage global = ConversationPage.of(ChatChannel.GLOBAL);
        Window holding = WindowLayout.windowOf(global);
        assertNull("nothing new to hold", WindowLayout.addWindow(
                Collections.singletonList(global), global));
        assertSame(holding, WindowLayout.windowOf(global));
    }

    @Test
    public void loadRepairsStaleDuplicateAndMissingEntries() {
        WindowLayoutStore.load(Arrays.asList(
                "window w3 locked=true x=250 y=-5 active=ooc tabs=fellowship,ooc",
                "window w8 locked=false x=0 y=100 active=fellowship tabs=global,fellowship,proximity",
                "window bogus x=0 y=0 tabs=faction",
                "window w7 x=0 y=0 tabs=",
                "window w3 x=0 y=0 tabs=faction",
                "closed global",
                "notify\tnothing\tooc",
                "notify\teverything\toperator",
                "feedchoice\tmentions\tglobal",
                "muted fellowship",
                "feed x=120 y=33"));
        assertEquals(100.0D, ChatLayout.feedOffsetX(), 0.0D);
        assertEquals(33.0D, ChatLayout.feedOffsetY(), 0.0D);

        assertEquals(2, WindowLayout.windows().size());
        Window w3 = WindowLayout.windows().get(0);
        assertEquals("w3", w3.getId());
        assertEquals(Arrays.asList(ChatChannel.FELLOWSHIP, ChatChannel.OOC),
                ChatLayoutViews.channelsOf(w3));
        assertFalse(ChatLayout.opensByItself(ConversationPage.of(ChatChannel.CONSOLE)));
        assertFalse(ChatLayout.opensByItself(ConversationPage.of(ChatChannel.SERVER_LOG)));
        assertEquals(ChatChannel.OOC, ChatLayoutViews.frontChannelOf(w3));
        assertTrue(w3.isLocked());
        assertEquals(200.0D, w3.getOffsetX(), 0.0D);
        assertEquals(-5.0D, w3.getOffsetY(), 0.0D);
        Window second = WindowLayout.windows().get(1);
        assertEquals("w8", second.getId());
        assertEquals(Arrays.asList(ChatChannel.GLOBAL, ChatChannel.PROXIMITY),
                ChatLayoutViews.channelsOf(second));
        assertEquals(ChatChannel.GLOBAL, ChatLayoutViews.frontChannelOf(second));
        assertEquals(100.0D, second.getOffsetY(), 0.0D);
        assertEquals(Arrays.asList(ChatChannel.FACTION, ChatChannel.OPERATOR,
                ChatChannel.CONSOLE, ChatChannel.SERVER_LOG),
                ChatLayout.closedChannels());
        assertTrue(ChatLayout.opensByItself(ConversationPage.of(ChatChannel.FACTION)));
        assertEquals(ChatLineChoice.NOTHING,
                ChatLayout.notification(ConversationPage.of(ChatChannel.OOC)));
        assertEquals(ChatLineChoice.EVERYTHING,
                ChatLayout.notification(ConversationPage.of(ChatChannel.OPERATOR)));
        assertEquals(ChatLineChoice.ONLY_MENTIONS,
                ChatLayout.feedChoice(ConversationPage.of(ChatChannel.GLOBAL)));
        assertEquals(ChatLineChoice.ONLY_MENTIONS,
                ChatLayout.notification(ConversationPage.of(ChatChannel.FELLOWSHIP)));
        assertEquals("w9", Tearing.off(ConversationPage.of(ChatChannel.PROXIMITY),
                0.0D, 0.0D).getId());
        assertEquals(1, this.changes);
    }

    @Test
    public void aFileWithNoWindowLoadsAsTheEmptyLayout() {
        WindowLayoutStore.load(Arrays.asList("toolbar collapsed=false"));
        assertTrue(WindowLayout.isEmpty());
        assertFalse(ChatLayout.isFeedPlaced());
        assertEquals(ChatChannel.presentationOrder(), ChatLayout.closedChannels());
        assertTrue(ChatLayout.opensByItself(ConversationPage.of(ChatChannel.GLOBAL)));
        assertFalse(ChatLayout.opensByItself(ConversationPage.of(ChatChannel.CONSOLE)));
    }

    @Test
    public void aServersOwnChannelTheFileNeverNamedStaysClosed() {
        try {
            WindowLayoutStore.load(Arrays.asList(
                    "window w1 view=channels locked=true x=50.00 y=50.00"
                            + " active=global tabs=global,ooc"));
            ChatChannel.installDefined(Collections.singletonList(
                    new ChatChannelDescriptor("trade", "Trade",
                            ChatPresentationMode.IN_CHARACTER,
                            ChatRecipientRule.EVERYONE, ChatChannelAccess.NONE,
                            0xC9A227, false, ChatChannelScope.NONE)), null);
            WindowLayoutStore.reload();
            ChatChannel trade = ChatChannel.fromId("trade");
            assertNotNull(trade);
            Window first = WindowLayout.windows().get(0);
            assertTrue(first.isLocked());
            assertEquals(Arrays.asList(ChatChannel.GLOBAL, ChatChannel.OOC),
                    ChatLayoutViews.channelsOf(first));
            assertFalse(ChatLayout.isOpen(trade));
            assertTrue(ChatLayout.closedChannels().contains(trade));
            assertTrue(ChatLayout.opensByItself(ConversationPage.of(trade)));
        } finally {
            ChatChannel.resetToBuiltIn();
        }
    }
}
