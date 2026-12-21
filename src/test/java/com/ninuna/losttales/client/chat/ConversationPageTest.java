package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.PageOption;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.client.window.Tearing;
import com.ninuna.losttales.client.window.WindowLayout;
import com.ninuna.losttales.client.window.WindowLayoutStore;
import com.ninuna.losttales.client.window.WindowPage;
import java.util.Arrays;
import java.util.List;
import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public final class ConversationPageTest {

    @After
    public void cleanUp() {
        TwoWindowLayout.reset();
        ClientChatChannelState.clear();
        ChatChannel.resetToBuiltIn();
    }

    @Test
    public void aChannelTheServerDefinesHasATab() {
        ChatChannel.installDefined(java.util.Collections.singletonList(
                tradeDescriptor()), null);
        ChatChannel trade = ChatChannel.fromId("trade");
        assertNotNull(trade);

        ConversationPage page = ConversationPage.of(trade);
        assertNotNull("a server's own channel is a page like any other", page);
        assertEquals("trade", page.id());
        assertSame(page, ConversationPage.of(trade));
        assertEquals(page, ConversationPage.fromId("trade"));
        assertEquals(ChatLineChoice.ONLY_MENTIONS, ChatLayout.notification(page));
        assertEquals(ChatLineChoice.EVERYTHING, ChatLayout.feedChoice(page));
    }

    @Test
    public void aConversationsOptionsPickBothChoices() {
        ClientChatChannelViews.clear();
        TwoWindowLayout.reset();
        ConversationPage ooc = ConversationPage.of(ChatChannel.OOC);
        List<String> ids = new java.util.ArrayList<String>();
        for (PageOption option : ooc.options()) {
            ids.add(option.id);
        }
        assertEquals(Arrays.asList("mark_read", "jump_unread", "feed",
                "notify", "inbox"), ids);
        assertFalse(ooc.options().get(0).isAvailable());
        assertFalse(ooc.options().get(1).isAvailable());
        assertFalse(ooc.options().get(1).group().equals(
                ooc.options().get(2).group()));
        assertEquals(ooc.options().get(3).group(), ooc.options().get(4).group());
        assertEquals(PageOption.Kind.OPENS, ooc.options().get(4).kind);
        assertEquals(ChatLineChoice.EVERYTHING.labelKey(),
                ooc.options().get(2).value);
        assertEquals(ChatLineChoice.ONLY_MENTIONS.labelKey(),
                ooc.options().get(3).value);
        PageOption notify = ooc.options().get(3);
        assertEquals(PageOption.Kind.PICK, notify.kind);
        List<String> words = new java.util.ArrayList<String>();
        for (PageOption word : notify.choices()) {
            words.add(word.id);
            assertEquals(word.id.equals("notify:mentions"), word.on);
        }
        assertEquals(Arrays.asList("notify:everything", "notify:mentions",
                "notify:nothing"), words);
        assertTrue(ooc.takeOption("feed:mentions"));
        assertEquals(ChatLineChoice.ONLY_MENTIONS, ChatLayout.feedChoice(ooc));
        assertTrue(ooc.takeOption("notify:everything"));
        assertEquals(ChatLineChoice.EVERYTHING, ChatLayout.notification(ooc));
        assertEquals(ChatLineChoice.ONLY_MENTIONS, ChatLayout.feedChoice(ooc));
        assertTrue(ooc.takeOption("notify:nothing"));
        assertTrue(ooc.isMuted());
    }

    @Test
    public void aPageSurvivesItsChannelBeingRegisteredAgain() {
        ChatChannel.installDefined(java.util.Collections.singletonList(
                tradeDescriptor()), null);
        ConversationPage before = ConversationPage.of(ChatChannel.fromId("trade"));

        ChatChannel.installDefined(java.util.Collections.singletonList(
                tradeDescriptor()), null);
        ConversationPage after = ConversationPage.of(ChatChannel.fromId("trade"));

        assertEquals("the same page, whichever object names the channel",
                before, after);
        assertEquals(before.hashCode(), after.hashCode());
    }

    private static com.ninuna.losttales.chat.ChatChannelDescriptor tradeDescriptor() {
        return new com.ninuna.losttales.chat.ChatChannelDescriptor("trade",
                "Trade", com.ninuna.losttales.chat.ChatPresentationMode.IN_CHARACTER,
                com.ninuna.losttales.chat.ChatRecipientRule.EVERYONE,
                com.ninuna.losttales.chat.ChatChannelAccess.NONE,
                0xC9A227, false,
                com.ninuna.losttales.chat.ChatChannelScope.NONE);
    }

    @Test
    public void plainPagesAreSharedAndWhispersCompareByPartner() {
        assertSame(ConversationPage.of(ChatChannel.OOC), ConversationPage.of(ChatChannel.OOC));
        assertFalse(ConversationPage.of(ChatChannel.OOC).isWhisper());
        assertEquals("ooc", ConversationPage.of(ChatChannel.OOC).id());
        assertSame(ConversationPage.of(ChatChannel.OOC), ConversationPage.fromId("ooc"));
        ConversationPage steve = ConversationPage.whisper("Steve", "");
        assertNotNull(steve);
        assertTrue(steve.isWhisper());
        assertEquals(ChatChannel.WHISPER, steve.getChannel());
        assertEquals("Steve", steve.getPartner());
        assertEquals(steve, ConversationPage.whisper("steve ", ""));
        assertEquals(steve.hashCode(), ConversationPage.whisper("STEVE", "").hashCode());
        assertFalse(steve.equals(ConversationPage.whisper("Alex", "")));
        assertEquals("whisper:Steve", steve.id());
        assertEquals(steve, ConversationPage.fromId("whisper:Steve"));
        assertNull(ConversationPage.whisper(" ", ""));
        assertNull(ConversationPage.fromId("whisper:"));
        assertNull(ConversationPage.fromId("whisper"));
        assertNull(ConversationPage.fromId("nope"));
        assertNull(ConversationPage.fromId(null));
        assertEquals("Steve", ClientChatChannelState.displayName(steve));
        ConversationPage npc = ConversationPage.npc("Steve");
        assertTrue(npc.isNpc());
        assertTrue(npc.isWhisper());
        assertFalse(npc.equals(steve));
        assertEquals("npc:Steve", npc.id());
        assertEquals(npc, ConversationPage.fromId("npc:steve"));
        assertFalse(steve.isNpc());
        assertEquals("Steve", ClientChatChannelState.displayName(npc));
        assertTrue(ClientChatChannelState.canSend(npc));
        assertTrue(ClientChatChannelState.isAvailable(steve));
        assertTrue(ClientChatChannelState.canSend(steve));
    }

    @Test
    public void whispersOpenOnceInTheAskingWindowAndPersist() {
        ConversationPage steve = ChatLayout.openWhisper("Steve", "", "w2");
        assertNotNull(steve);
        assertTrue(WindowLayout.window("w2").contains(steve));
        ConversationPage again = ChatLayout.openWhisper("steve", "", "w1");
        assertEquals(steve, again);
        assertEquals("Steve", again.getPartner());
        assertFalse(WindowLayout.window("w1").contains(steve));
        assertEquals(ConversationPage.of(ChatChannel.GLOBAL),
                WindowLayout.window("w2").getActiveTab());
        assertEquals(1, countWhispers());
        assertTrue(WindowLayout.setLocked("w1", true));
        ConversationPage alex = ChatLayout.openWhisper("Alex", "", "w1");
        assertFalse(WindowLayout.window("w1").contains(alex));
        assertTrue(WindowLayout.window("w2").contains(alex));
        ClientChatChannelState.select(steve);
        assertEquals(steve, ClientChatChannelState.getSelected());
        assertTrue(ChatLayout.closedChannels().isEmpty());
        ChatLayout.close(steve);
        assertTrue(ChatLayout.closedChannels().isEmpty());
        assertFalse(ChatLayout.isOpen(steve));
        assertNull(ChatLayout.openWhisper("", "", "w2"));
        ChatLayout.setNotification(alex, ChatLineChoice.NOTHING);
        assertTrue(ChatLayout.isMuted(alex));
        List<String> lines = WindowLayoutStore.describe();
        assertTrue(lines.contains("notify\tnothing\twhisper:Alex"));
        for (String line : lines) {
            assertFalse(line.startsWith("window ")
                    && line.contains("whisper:"));
        }
        lines.add("notify\tnothing\tnpc:Grey Wanderer");
        TwoWindowLayout.reset();
        WindowLayoutStore.load(lines);
        assertFalse(ChatLayout.isOpen(alex));
        assertTrue(ChatLayout.isMuted(alex));
        assertFalse(ChatLayout.isMuted(ConversationPage.npc("Grey Wanderer")));
        ChatLayout.setNotification(alex, ChatLineChoice.EVERYTHING);
        assertEquals(Arrays.asList(ChatChannel.GLOBAL, ChatChannel.PROXIMITY,
                ChatChannel.FACTION, ChatChannel.OOC,
                ChatChannel.FELLOWSHIP), ChatLayoutViews.channelsOf(WindowLayout.window("w2")));
        ConversationPage wanderer = ChatLayout.openTab(
                ConversationPage.npc("Grey Wanderer"), "w2");
        Tearing.off(wanderer, 0.0D, 0.0D);
        assertEquals(3, WindowLayout.windows().size());
        ChatLayout.closeConversations();
        assertEquals(2, WindowLayout.windows().size());
        assertFalse(ChatLayout.isOpen(wanderer));
        assertEquals(Arrays.asList(ChatChannel.GLOBAL, ChatChannel.PROXIMITY,
                ChatChannel.FACTION, ChatChannel.OOC,
                ChatChannel.FELLOWSHIP), ChatLayoutViews.channelsOf(WindowLayout.window("w2")));
    }

    private static int countWhispers() {
        int count = 0;
        for (WindowPage each : WindowLayout.order()) {
            ConversationPage page = ConversationPage.from(each);
            if (page != null && page.isWhisper()) {
                count++;
            }
        }
        return count;
    }

    @Test
    public void eachIdentityIsItsOwnConversation() {
        ConversationPage account = ConversationPage.whisper("Steve", "");
        ConversationPage aldric = ConversationPage.whisper("Steve", "Aldric");
        ConversationPage beren = ConversationPage.whisper("Steve", "Beren");
        assertFalse(account.equals(aldric));
        assertFalse(aldric.equals(beren));
        assertEquals("Steve", aldric.getPartner());
        assertEquals("Aldric", aldric.getPartnerIdentity());
        assertEquals(account, ConversationPage.whisper("Steve", "Steve"));
        assertEquals(account, ConversationPage.whisper("Steve", ""));
        assertEquals("Steve", account.getPartnerIdentity());
    }

    @Test
    public void identityIdsRoundTripAndOlderIdsStillRead() {
        ConversationPage aldric = ConversationPage.whisper("Steve", "Aldric");
        assertEquals(aldric, ConversationPage.fromId(aldric.id()));
        assertEquals(ConversationPage.whisper("Steve", ""),
                ConversationPage.fromId("whisper:Steve"));
        ConversationPage odd = ConversationPage.whisper("Steve", "A|B");
        assertEquals(odd, ConversationPage.fromId(odd.id()));
        assertEquals("A|B", ConversationPage.fromId(odd.id()).getPartnerIdentity());
    }

    @Test
    public void eachOwnIdentityHoldsItsOwnConversations() {
        java.util.UUID mine = java.util.UUID.fromString(
                "d0000000-0000-0000-0000-00000000000d");
        ConversationPage asAccount = ConversationPage.whisper("Steve", "Aldric");
        ConversationPage asMine = ConversationPage.whisper("Steve", "Aldric", ConversationPage.ownerKeyOf(mine));
        assertFalse(asAccount.equals(asMine));
        assertEquals("", asAccount.getOwnerKey());
        assertEquals(mine.toString(), asMine.getOwnerKey());
        assertEquals(asMine, ConversationPage.whisper("steve", "aldric",
                mine.toString().toUpperCase(java.util.Locale.ROOT)));
        assertEquals("whisper:Steve|Aldric|own:" + mine, asMine.id());
        assertEquals(asMine, ConversationPage.fromId(asMine.id()));
        ConversationPage accountAsMine = ConversationPage.whisper("Steve", "", ConversationPage.ownerKeyOf(mine));
        assertEquals("Steve", accountAsMine.getPartnerIdentity());
        assertEquals("whisper:Steve|Steve|own:" + mine, accountAsMine.id());
        assertEquals(accountAsMine, ConversationPage.fromId(accountAsMine.id()));
        assertEquals("", ConversationPage.ownerKeyOf(null));
        assertEquals("", ConversationPage.whisper("Steve", "Aldric", null).getOwnerKey());
        ConversationPage odd = ConversationPage.whisper("Steve", "own:x", ConversationPage.ownerKeyOf(mine));
        assertEquals(odd, ConversationPage.fromId(odd.id()));
        assertEquals("own:x", ConversationPage.fromId(odd.id()).getPartnerIdentity());
        assertEquals(mine.toString(), ConversationPage.fromId(odd.id()).getOwnerKey());
    }
}
