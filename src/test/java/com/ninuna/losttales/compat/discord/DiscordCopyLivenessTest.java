package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatChannelGates;
import com.ninuna.losttales.chat.ChatCodeNames;
import com.ninuna.losttales.chat.ChatMessageIds;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public final class DiscordCopyLivenessTest {

    @Before
    public void factions() {
        ChatCodeNames.installFactions(Arrays.asList(
                "lotr:gondor", "lotr:rohan", "lotr:mordor"));
    }

    @After
    public void forgetFactions() {
        ChatCodeNames.installFactions(Collections.<String>emptyList());
        ChatChannelGates.install(ChatChannelGates.defaults());
    }
    private static final String HOOK_A = "https://discord.com/api/webhooks/1/a";
    private static final String HOOK_B = "https://discord.com/api/webhooks/2/b";
    private static final long MESSAGE = 1000L;
    private static final long OTHER = 2000L;
    private static final DiscordCopyLiveness.Crossing TO =
            DiscordCopyLiveness.Crossing.TO_DISCORD;
    private static final DiscordCopyLiveness.Crossing FROM =
            DiscordCopyLiveness.Crossing.FROM_DISCORD;
    private static final DiscordCopyLiveness.Webhooks NOTHING_KNOWN =
            DiscordCopyLiveness.NO_WEBHOOKS;

    private static final class Said implements DiscordCopyLiveness.Places {
        private final Map<Long, ChatChannel> channels = new HashMap<Long, ChatChannel>();
        private final Map<Long, String> factions = new HashMap<Long, String>();

        Said put(long messageId, ChatChannel channel, String faction) {
            this.channels.put(Long.valueOf(messageId), channel);
            this.factions.put(Long.valueOf(messageId), faction);
            return this;
        }

        @Override
        public ChatChannel channelOf(long messageId) {
            return this.channels.get(Long.valueOf(messageId));
        }

        @Override
        public String factionScopeOf(long messageId) {
            String faction = this.factions.get(Long.valueOf(messageId));
            return faction == null ? "" : faction;
        }
    }

    private static final class Hooks implements DiscordCopyLiveness.Webhooks {
        private final Map<String, String> channels = new HashMap<String, String>();
        private final Set<String> refused = new HashSet<String>();

        Hooks posting(String webhookUrl, String channelId) {
            this.channels.put(webhookUrl, channelId);
            return this;
        }

        Hooks refusing(String webhookUrl) {
            this.refused.add(webhookUrl);
            return this;
        }

        @Override
        public String channelOf(String webhookUrl) {
            String channel = this.channels.get(webhookUrl);
            return channel == null ? "" : channel;
        }

        @Override
        public boolean refused(String webhookUrl) {
            return this.refused.contains(webhookUrl);
        }
    }

    private static DiscordChannelLinks bound(String... entries) {
        return DiscordChannelLinks.parse(entries, true, null);
    }

    private static DiscordMessageLinks.Copy memberLine(String discordId, String channelId) {
        return new DiscordMessageLinks.Copy(discordId, "channel:" + channelId, "", "", "");
    }

    private static boolean live(DiscordChannelLinks channelLinks, ChatChannel channel,
                                String faction, DiscordMessageLinks.Copy copy,
                                DiscordCopyLiveness.Crossing crossing,
                                DiscordCopyLiveness.Webhooks webhooks) {
        return DiscordCopyLiveness.isLive(channelLinks, channel, faction, copy,
                crossing, webhooks);
    }

    @Test
    public void anAnnouncementIsLiveOnlyInItsOwnChannelsDiscordChannels() {
        DiscordChannelLinks channelLinks = bound(
                "ooc=BIDIRECTIONAL;channel=5;webhook=" + HOOK_A,
                "gondor=BIDIRECTIONAL;channel=6;webhook=" + HOOK_B);
        Hooks hooks = new Hooks().posting(HOOK_A, "5").posting(HOOK_B, "6");
        DiscordMessageLinks.Copy oocEmbed = new DiscordMessageLinks.Copy(
                "222", "channel:5", HOOK_A, "", "ooc");
        DiscordMessageLinks.Copy gondorEmbed = new DiscordMessageLinks.Copy(
                "333", "channel:6", HOOK_B, "", "gondor");
        assertTrue(live(channelLinks, ChatChannel.OOC, "", oocEmbed, TO, hooks));
        assertTrue(live(channelLinks, ChatChannel.OOC, "", oocEmbed, FROM, hooks));
        assertFalse(live(channelLinks, ChatChannel.OOC, "", gondorEmbed, TO, hooks));
        assertFalse(live(channelLinks, ChatChannel.OOC, "", gondorEmbed, FROM, hooks));
        assertEquals("", DiscordCopyLiveness.correctionWebhook(channelLinks,
                ChatChannel.OOC, "", gondorEmbed, hooks));

        DiscordMessageLinks links = new DiscordMessageLinks();
        links.link(MESSAGE, "333", "", "channel:6", HOOK_B, "gondor");
        assertEquals(ChatMessageIds.NONE, DiscordCopyLiveness.inboundTarget(links,
                channelLinks, new Said().put(MESSAGE, ChatChannel.OOC, ""), "333", "6"));
        assertTrue(DiscordCopyLiveness.liveCopies(links, channelLinks, MESSAGE,
                ChatChannel.OOC, "", TO, hooks).isEmpty());
    }

    @Test
    public void aBoundPairIsLiveBothWays() {
        DiscordChannelLinks channelLinks = bound(
                "ooc=BIDIRECTIONAL;channel=5;webhook=" + HOOK_A);
        DiscordMessageLinks.Copy line = memberLine("111", "5");
        assertTrue(live(channelLinks, ChatChannel.OOC, "", line, TO, NOTHING_KNOWN));
        assertTrue(live(channelLinks, ChatChannel.OOC, "", line, FROM, NOTHING_KNOWN));
        DiscordMessageLinks.Copy posted = new DiscordMessageLinks.Copy("222",
                "channel:5", HOOK_A, "", "ooc");
        assertTrue(live(channelLinks, ChatChannel.OOC, "", posted, TO,
                new Hooks().posting(HOOK_A, "5")));
    }

    @Test
    public void anUnboundPairIsLeftAloneBothWays() {
        Hooks hooks = new Hooks().posting(HOOK_A, "5").posting(HOOK_B, "6");
        DiscordMessageLinks.Copy line = memberLine("111", "5");
        DiscordMessageLinks.Copy posted = new DiscordMessageLinks.Copy("222",
                "channel:5", HOOK_A, "", "ooc");
        for (DiscordChannelLinks channelLinks : Arrays.asList(
                DiscordChannelLinks.EMPTY,
                bound("ooc=BIDIRECTIONAL;channel=6;webhook=" + HOOK_B),
                bound("global=BIDIRECTIONAL;channel=5;webhook=" + HOOK_B,
                        "ooc=BIDIRECTIONAL;channel=5;webhook=" + HOOK_A))) {
            assertFalse(live(channelLinks, ChatChannel.OOC, "", line, TO, hooks));
            assertFalse(live(channelLinks, ChatChannel.OOC, "", line, FROM, hooks));
            assertFalse(live(channelLinks, ChatChannel.OOC, "", posted, TO, hooks));
            assertEquals("", DiscordCopyLiveness.correctionWebhook(channelLinks,
                    ChatChannel.OOC, "", posted, hooks));
        }
    }

    @Test
    public void aDiscordChannelReboundToAnotherGameChannelLeavesTheOldMessagesAlone() {
        DiscordChannelLinks before = bound(
                "ooc=BIDIRECTIONAL;channel=5;webhook=" + HOOK_A);
        DiscordChannelLinks after = bound(
                "global=BIDIRECTIONAL;channel=5;webhook=" + HOOK_A);
        Hooks hooks = new Hooks().posting(HOOK_A, "5");
        DiscordMessageLinks links = new DiscordMessageLinks();
        links.link(MESSAGE, "111", "", "channel:5", "");
        links.link(OTHER, "222", "", "channel:5", HOOK_A, "global");
        Said said = new Said().put(MESSAGE, ChatChannel.OOC, "")
                .put(OTHER, ChatChannel.GLOBAL, "");

        assertEquals(MESSAGE, DiscordCopyLiveness.inboundTarget(links, before, said,
                "111", "5"));
        assertEquals(MESSAGE, DiscordCopyLiveness.quotedBy(links, before, said,
                "111", "5"));
        assertEquals(ChatMessageIds.NONE, DiscordCopyLiveness.inboundTarget(links,
                after, said, "111", "5"));
        assertEquals(ChatMessageIds.NONE, DiscordCopyLiveness.quotedBy(links, after,
                said, "111", "5"));
        assertFalse(live(after, ChatChannel.OOC, "", links.copiesOf(MESSAGE).get(0),
                TO, hooks));
        assertEquals(OTHER, DiscordCopyLiveness.inboundTarget(links, after, said,
                "222", "5"));
        assertEquals(HOOK_A, DiscordCopyLiveness.correctionWebhook(after,
                ChatChannel.GLOBAL, "", links.copiesOf(OTHER).get(0), hooks));

        assertEquals(MESSAGE, links.messageIdOf("111"));
        assertEquals(MESSAGE, DiscordCopyLiveness.inboundTarget(links, before, said,
                "111", "5"));
        assertTrue(live(before, ChatChannel.OOC, "", links.copiesOf(MESSAGE).get(0),
                TO, hooks));
    }

    @Test
    public void aClosedChannelsCopiesAreLeftAloneBothWays() {
        DiscordChannelLinks channelLinks = bound(
                "ooc=BIDIRECTIONAL;channel=5;webhook=" + HOOK_A);
        Hooks hooks = new Hooks().posting(HOOK_A, "5");
        DiscordMessageLinks links = new DiscordMessageLinks();
        links.link(MESSAGE, "111", "", "channel:5", "");
        links.link(OTHER, "222", "", "channel:5", HOOK_A, "ooc");
        Said said = new Said().put(MESSAGE, ChatChannel.OOC, "")
                .put(OTHER, ChatChannel.OOC, "");
        DiscordMessageLinks.Copy posted = links.copiesOf(OTHER).get(0);
        assertEquals(MESSAGE, DiscordCopyLiveness.inboundTarget(links, channelLinks, said,
                "111", "5"));
        assertEquals(HOOK_A, DiscordCopyLiveness.correctionWebhook(channelLinks,
                ChatChannel.OOC, "", posted, hooks));

        Map<ChatChannel, ChatChannelGates.Gate> gates =
                new HashMap<ChatChannel, ChatChannelGates.Gate>();
        gates.put(ChatChannel.OOC, new ChatChannelGates.Gate(
                Collections.singleton("mod"), Collections.<String>emptySet()));
        ChatChannelGates.install(ChatChannelGates.of(gates));
        assertEquals("a role to read leaves the link standing", MESSAGE,
                DiscordCopyLiveness.inboundTarget(links, channelLinks, said, "111", "5"));

        gates.put(ChatChannel.OOC, new ChatChannelGates.Gate(
                Collections.<String>emptySet(), Collections.<String>emptySet(),
                true, false));
        ChatChannelGates.install(ChatChannelGates.of(gates));

        assertFalse(live(channelLinks, ChatChannel.OOC, "", posted, TO, hooks));
        assertFalse(live(channelLinks, ChatChannel.OOC, "", posted, FROM, hooks));
        assertEquals("no edit or deletion goes out", "",
                DiscordCopyLiveness.correctionWebhook(channelLinks, ChatChannel.OOC, "",
                        posted, hooks));
        assertTrue("no reaction goes out", DiscordCopyLiveness.liveCopies(links,
                channelLinks, OTHER, ChatChannel.OOC, "", TO, hooks).isEmpty());
        assertEquals("no edit, deletion or reaction comes in", ChatMessageIds.NONE,
                DiscordCopyLiveness.inboundTarget(links, channelLinks, said, "111", "5"));
        assertEquals(ChatMessageIds.NONE, DiscordCopyLiveness.quotedBy(links, channelLinks,
                said, "111", "5"));

        ChatChannelGates.install(ChatChannelGates.defaults());
        assertEquals(MESSAGE, DiscordCopyLiveness.inboundTarget(links, channelLinks, said,
                "111", "5"));
        assertEquals(HOOK_A, DiscordCopyLiveness.correctionWebhook(channelLinks,
                ChatChannel.OOC, "", posted, hooks));
    }

    @Test
    public void wordFromDiscordNeedsTheReaderOfTheChannelItCameFrom() {
        DiscordMessageLinks links = new DiscordMessageLinks();
        links.link(MESSAGE, "111", "", "channel:5", "");
        Said said = new Said().put(MESSAGE, ChatChannel.OOC, "");
        DiscordChannelLinks channelLinks = bound(
                "ooc=BIDIRECTIONAL;channel=5;webhook=" + HOOK_A,
                "ooc=BIDIRECTIONAL;channel=6;webhook=" + HOOK_B);
        assertEquals(MESSAGE, DiscordCopyLiveness.inboundTarget(links, channelLinks, said,
                "111", "5"));
        assertEquals(MESSAGE, DiscordCopyLiveness.inboundTarget(links, channelLinks, said,
                "111", "6"));
        assertEquals(ChatMessageIds.NONE, DiscordCopyLiveness.quotedBy(links, channelLinks,
                said, "111", "6"));
        assertEquals(ChatMessageIds.NONE, DiscordCopyLiveness.inboundTarget(links,
                channelLinks, said, "999", "5"));
        assertEquals("a message the history no longer keeps", ChatMessageIds.NONE,
                DiscordCopyLiveness.inboundTarget(links, channelLinks, new Said(), "111", "5"));
    }

    @Test
    public void theDirectionDecidesWhichWayACopyIsLive() {
        DiscordMessageLinks.Copy line = memberLine("111", "5");
        DiscordChannelLinks posting = bound(
                "ooc=GAME_TO_DISCORD;channel=5;webhook=" + HOOK_A);
        assertTrue(live(posting, ChatChannel.OOC, "", line, TO, NOTHING_KNOWN));
        assertFalse(live(posting, ChatChannel.OOC, "", line, FROM, NOTHING_KNOWN));
        DiscordChannelLinks reading = bound(
                "ooc=DISCORD_TO_GAME;channel=5;webhook=" + HOOK_A);
        assertFalse("the game never writes into a channel it only reads, "
                        + "so the bot does not react there",
                live(reading, ChatChannel.OOC, "", line, TO, NOTHING_KNOWN));
        assertTrue(live(reading, ChatChannel.OOC, "", line, FROM, NOTHING_KNOWN));
    }

    @Test
    public void aFactionCopyIsLiveForItsOwnFactionOnly() {
        DiscordChannelLinks channelLinks = bound(
                "gondor=BIDIRECTIONAL;channel=5;webhook=" + HOOK_A);
        DiscordMessageLinks.Copy line = memberLine("111", "5");
        assertTrue(live(channelLinks, ChatChannel.FACTION, "lotr:gondor", line, FROM,
                NOTHING_KNOWN));
        assertTrue(live(channelLinks, ChatChannel.FACTION, "lotr:gondor", line, TO,
                NOTHING_KNOWN));
        assertTrue("faction ids compare case-insensitively",
                live(channelLinks, ChatChannel.FACTION, "LOTR:Gondor", line, FROM,
                        NOTHING_KNOWN));
        assertFalse(live(channelLinks, ChatChannel.FACTION, "lotr:rohan", line, FROM,
                NOTHING_KNOWN));
        assertFalse(live(channelLinks, ChatChannel.FACTION, "lotr:rohan", line, TO,
                NOTHING_KNOWN));
        assertFalse(live(channelLinks, ChatChannel.FACTION, "", line, FROM,
                NOTHING_KNOWN));
        assertFalse("another game channel in the same Discord channel",
                live(channelLinks, ChatChannel.OOC, "", line, FROM, NOTHING_KNOWN));
    }

    @Test
    public void reorderingTheEntriesKeepsEveryPairLive() {
        String first = "ooc=BIDIRECTIONAL;channel=5;webhook=" + HOOK_A;
        String second = "ooc=BIDIRECTIONAL;channel=6;webhook=" + HOOK_B;
        DiscordChannelLinks before = bound(first, second);
        DiscordChannelLinks after = bound(second, first);
        assertEquals("5", before.byId("ooc").getDiscordChannelId());
        assertEquals("6", after.byId("ooc").getDiscordChannelId());
        Hooks hooks = new Hooks().posting(HOOK_A, "5").posting(HOOK_B, "6");
        DiscordMessageLinks.Copy restored = new DiscordMessageLinks.Copy("111",
                "channel:5", "", "", "ooc");
        DiscordMessageLinks.Copy posted = new DiscordMessageLinks.Copy("222",
                "channel:5", HOOK_A, "", "ooc");
        for (DiscordChannelLinks channelLinks : Arrays.asList(before, after)) {
            assertTrue(live(channelLinks, ChatChannel.OOC, "", restored, TO, hooks));
            assertTrue(live(channelLinks, ChatChannel.OOC, "", restored, FROM, hooks));
            assertEquals(HOOK_A, DiscordCopyLiveness.correctionWebhook(channelLinks,
                    ChatChannel.OOC, "", restored, hooks));
            assertEquals(HOOK_A, DiscordCopyLiveness.correctionWebhook(channelLinks,
                    ChatChannel.OOC, "", posted, hooks));
        }
    }

    @Test
    public void aCopyKnownOnlyByItsWebhookGoesWithTheWebhook() {
        DiscordMessageLinks.Copy byWebhook = new DiscordMessageLinks.Copy("444",
                HOOK_A, HOOK_A, "", "global");
        DiscordChannelLinks channelLinks = bound(
                "global=GAME_TO_DISCORD;channel=5;webhook=" + HOOK_A);
        assertTrue(live(channelLinks, ChatChannel.GLOBAL, "", byWebhook, TO, NOTHING_KNOWN));
        assertEquals(HOOK_A, DiscordCopyLiveness.correctionWebhook(channelLinks,
                ChatChannel.GLOBAL, "", byWebhook, NOTHING_KNOWN));
        assertFalse("word from Discord always names its channel",
                live(channelLinks, ChatChannel.GLOBAL, "", byWebhook, FROM, NOTHING_KNOWN));
        DiscordChannelLinks moved = bound(
                "ooc=GAME_TO_DISCORD;channel=5;webhook=" + HOOK_A);
        assertFalse(live(moved, ChatChannel.GLOBAL, "", byWebhook, TO, NOTHING_KNOWN));
        assertEquals("", DiscordCopyLiveness.correctionWebhook(moved,
                ChatChannel.GLOBAL, "", byWebhook, NOTHING_KNOWN));
    }

    @Test
    public void aWebhookPostingElsewhereOrRefusedPostsNothingThere() {
        DiscordChannelLinks channelLinks = bound(
                "global=GAME_TO_DISCORD;channel=7;webhook=" + HOOK_A);
        DiscordMessageLinks.Copy inFive = new DiscordMessageLinks.Copy("222",
                "channel:5", HOOK_A, "", "global");
        assertTrue(live(channelLinks, ChatChannel.GLOBAL, "", inFive, TO,
                new Hooks().posting(HOOK_A, "5")));
        assertFalse("the webhook now posts into another channel",
                live(channelLinks, ChatChannel.GLOBAL, "", inFive, TO,
                        new Hooks().posting(HOOK_A, "6")));
        assertTrue("where nothing says, the webhook it went through places it",
                live(channelLinks, ChatChannel.GLOBAL, "", inFive, TO, NOTHING_KNOWN));
        assertFalse("a webhook Discord refused posts nowhere",
                live(channelLinks, ChatChannel.GLOBAL, "", inFive, TO,
                        new Hooks().posting(HOOK_A, "5").refusing(HOOK_A)));
    }

    @Test
    public void anEditOrDeletionGoesOnlyThroughTheWebhookThatMadeTheCopy() {
        DiscordChannelLinks channelLinks = bound(
                "ooc=BIDIRECTIONAL;channel=5;webhook=" + HOOK_A);
        Hooks hooks = new Hooks().posting(HOOK_A, "5");
        DiscordMessageLinks.Copy posted = new DiscordMessageLinks.Copy("222",
                "channel:5", HOOK_A, "", "ooc");
        assertEquals(HOOK_A, DiscordCopyLiveness.correctionWebhook(channelLinks,
                ChatChannel.OOC, "", posted, hooks));
        assertEquals("given another webhook", "",
                DiscordCopyLiveness.correctionWebhook(
                        bound("ooc=BIDIRECTIONAL;channel=5;webhook=" + HOOK_B),
                        ChatChannel.OOC, "", posted, new Hooks().posting(HOOK_B, "5")));
        assertEquals("reading only", "", DiscordCopyLiveness.correctionWebhook(
                bound("ooc=DISCORD_TO_GAME;channel=5;webhook=" + HOOK_A),
                ChatChannel.OOC, "", posted, hooks));
        assertEquals("another game channel's message", "",
                DiscordCopyLiveness.correctionWebhook(channelLinks, ChatChannel.GLOBAL, "",
                        posted, hooks));
        assertEquals("a Discord member's line was made by no webhook", "",
                DiscordCopyLiveness.correctionWebhook(channelLinks, ChatChannel.OOC, "",
                        memberLine("111", "5"), hooks));
        DiscordMessageLinks.Copy restored = new DiscordMessageLinks.Copy("333",
                "channel:5", "", "", "ooc");
        assertEquals(HOOK_A, DiscordCopyLiveness.correctionWebhook(channelLinks,
                ChatChannel.OOC, "", restored, hooks));
        assertEquals("Discord never said where the webhook posts", "",
                DiscordCopyLiveness.correctionWebhook(channelLinks, ChatChannel.OOC, "",
                        restored, NOTHING_KNOWN));
    }

    @Test
    public void aDiscordJumpLinkIsReadOnlyThroughTheMessagesOwnReader() {
        DiscordMessageLinks links = new DiscordMessageLinks();
        links.link(MESSAGE, "111", "", "channel:5", HOOK_A, "ooc");
        Said said = new Said().put(MESSAGE, ChatChannel.OOC, "");
        DiscordChannelLinks channelLinks = bound(
                "ooc=BIDIRECTIONAL;channel=5;webhook=" + HOOK_A);
        assertEquals("#ooc/1000", DiscordCopyLiveness.gameLink(links,
                channelLinks, said, "5", "111"));
        assertEquals("posted there but not read", "", DiscordCopyLiveness.gameLink(
                links, bound("ooc=GAME_TO_DISCORD;channel=5;webhook=" + HOOK_A),
                said, "5", "111"));
        assertEquals("read into another game channel", "",
                DiscordCopyLiveness.gameLink(links,
                        bound("global=DISCORD_TO_GAME;channel=5;webhook=" + HOOK_B),
                        said, "5", "111"));
        assertEquals("a message the history no longer keeps", "",
                DiscordCopyLiveness.gameLink(links, channelLinks, new Said(), "5", "111"));
        assertEquals("never carried", "", DiscordCopyLiveness.gameLink(links,
                channelLinks, said, "5", "999"));
        DiscordMessageLinks elsewhere = new DiscordMessageLinks();
        elsewhere.link(MESSAGE, "222", "", "channel:6", HOOK_B, "ooc#2");
        assertEquals("the message has no copy in the channel the link names", "",
                DiscordCopyLiveness.gameLink(elsewhere, channelLinks, said, "5", "222"));
        links.link(MESSAGE, "222", "", "channel:6", HOOK_B, "ooc#2");
        assertEquals("the linked copy is not the one in that channel", "",
                DiscordCopyLiveness.gameLink(links, channelLinks, said, "5", "222"));
        assertEquals("#ooc/1000", DiscordCopyLiveness.gameLink(links,
                channelLinks, said, "5", "111"));
    }

    @Test
    public void aGameJumpLinkPointsAtALiveCopyOnly() {
        DiscordMessageLinks links = new DiscordMessageLinks();
        links.link(MESSAGE, "111", "", "channel:5", HOOK_A, "ooc");
        links.link(MESSAGE, "222", "", "channel:6", HOOK_B, "ooc#2");
        Said said = new Said().put(MESSAGE, ChatChannel.OOC, "");
        Hooks hooks = new Hooks().posting(HOOK_A, "5").posting(HOOK_B, "6");
        DiscordChannelLinks both = bound(
                "ooc=GAME_TO_DISCORD;channel=5;webhook=" + HOOK_A,
                "ooc=GAME_TO_DISCORD;channel=6;webhook=" + HOOK_B);
        assertEquals("222", DiscordCopyLiveness.jumpTarget(links, both, said, MESSAGE,
                "channel:6", hooks).discordId);
        assertEquals("111", DiscordCopyLiveness.jumpTarget(links, both, said, MESSAGE,
                "channel:7", hooks).discordId);
        DiscordChannelLinks onlySix = bound(
                "ooc=GAME_TO_DISCORD;channel=6;webhook=" + HOOK_B);
        assertEquals("222", DiscordCopyLiveness.jumpTarget(links, onlySix, said,
                MESSAGE, "channel:5", hooks).discordId);
        assertNull(DiscordCopyLiveness.jumpTarget(links, DiscordChannelLinks.EMPTY,
                said, MESSAGE, "channel:5", hooks));
        assertNull("a message the history no longer keeps",
                DiscordCopyLiveness.jumpTarget(links, both, new Said(), MESSAGE,
                        "channel:5", hooks));
        assertEquals(2, links.copiesOf(MESSAGE).size());
    }

    @Test
    public void onlyTheReadingLinkAnswersForADiscordChannel() {
        DiscordChannelLinks channelLinks = bound(
                "ooc=GAME_TO_DISCORD;channel=5;webhook=" + HOOK_A,
                "global=DISCORD_TO_GAME;channel=6;webhook=" + HOOK_B);
        assertNull(channelLinks.readerOf("5"));
        assertEquals("global", channelLinks.readerOf("6").id());
        assertNull(channelLinks.readerOf(""));
        assertNull(channelLinks.readerOf(null));
    }
}
