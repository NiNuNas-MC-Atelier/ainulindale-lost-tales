package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.chat.ChatMessageIds;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class DiscordMessageLinksTest {

    @Test
    public void linksAnswerInBothDirections() {
        DiscordMessageLinks links = new DiscordMessageLinks();
        links.link(1000L, "111", "", "", "");
        links.link(2000L, "222", "", "", "");
        assertEquals("111", firstDiscordIdOf(links, 1000L));
        assertEquals("222", firstDiscordIdOf(links, 2000L));
        assertEquals(1000L, links.messageIdOf("111"));
        assertEquals(2000L, links.messageIdOf("222"));
        assertEquals("", firstDiscordIdOf(links, 3000L));
        assertEquals(ChatMessageIds.NONE, links.messageIdOf("333"));
        assertEquals(ChatMessageIds.NONE, links.messageIdOf(null));
    }

    @Test
    public void headersAreKeptForTheEditThatSaysThemAgain() {
        DiscordMessageLinks links = new DiscordMessageLinks();
        links.link(1000L, "111", "-# reply header\n", "", "");
        links.link(2000L, "222", "", "", "");
        assertEquals("-# reply header\n", firstHeaderOf(links, 1000L));
        assertEquals("", firstHeaderOf(links, 2000L));
        assertEquals("", firstHeaderOf(links, 3000L));
        links.link(1000L, "111", null, "", "");
        assertEquals("", firstHeaderOf(links, 1000L));
    }

    @Test
    public void copiesRememberTheDestinationTheyLiveIn() {
        DiscordMessageLinks links = new DiscordMessageLinks();
        links.link(1000L, "111", "", "channel:5", "");
        links.link(2000L, "222", "-# header\n", "channel:6", "");
        links.link(3000L, "333", "", "", "");
        assertEquals("channel:5", firstDestinationOf(links, 1000L));
        assertEquals("channel:6", firstDestinationOf(links, 2000L));
        assertEquals("", firstDestinationOf(links, 3000L));
        assertEquals("", firstDestinationOf(links, 4000L));
        assertTrue(links.hasCopyIn(1000L, "channel:5"));
        assertFalse(links.hasCopyIn(1000L, "channel:6"));
        assertFalse(links.hasCopyIn(1000L, null));
        assertEquals("111", links.discordIdOf(1000L, "channel:5"));
        assertEquals("", links.discordIdOf(1000L, "channel:6"));
        assertEquals("111", firstDiscordIdOf(links, 1000L));
        assertEquals(1000L, links.messageIdOf("111"));
    }

    @Test
    public void aMessageMayHaveACopyPerDestination() {
        DiscordMessageLinks links = new DiscordMessageLinks();
        links.link(1000L, "111", "", "channel:5", "hookA");
        links.link(1000L, "222", "-# h\n", "channel:6", "hookB");
        assertEquals("one message in the save", 1, links.snapshot().links.size());
        List<DiscordMessageLinks.Copy> copies = links.copiesOf(1000L);
        assertEquals(2, copies.size());
        assertEquals("111", copies.get(0).discordId);
        assertEquals("hookA", copies.get(0).webhookUrl);
        assertEquals("", copies.get(0).header);
        assertEquals("222", copies.get(1).discordId);
        assertEquals("channel:6", copies.get(1).destination);
        assertEquals("-# h\n", copies.get(1).header);
        assertEquals("111", firstDiscordIdOf(links, 1000L));
        assertEquals("222", links.discordIdOf(1000L, "channel:6"));
        assertEquals(1000L, links.messageIdOf("111"));
        assertEquals(1000L, links.messageIdOf("222"));
        assertTrue(links.copiesOf(2000L).isEmpty());
        assertEquals("hookB", copies.get(1).webhookUrl);
        links.link(1000L, "333", "", "channel:5", "hookA");
        assertEquals(2, links.copiesOf(1000L).size());
        assertEquals("333", links.discordIdOf(1000L, "channel:5"));
        assertEquals(ChatMessageIds.NONE, links.messageIdOf("111"));
        assertEquals(1000L, links.messageIdOf("333"));
        assertEquals(1000L, links.messageIdOf("222"));
    }

    @Test
    public void halfALinkIsNoLink() {
        DiscordMessageLinks links = new DiscordMessageLinks();
        long start = links.revision();
        links.link(ChatMessageIds.NONE, "111", "", "channel:5", "");
        links.link(1000L, "", "", "channel:5", "");
        links.link(1000L, null, "", "channel:5", "");
        assertEquals(ChatMessageIds.NONE, links.messageIdOf("111"));
        assertEquals(ChatMessageIds.NONE, links.messageIdOf(""));
        assertTrue(links.copiesOf(1000L).isEmpty());
        assertTrue(links.copiesOf(ChatMessageIds.NONE).isEmpty());
        assertTrue(links.snapshot().links.isEmpty());
        assertEquals("nothing changed", start, links.revision());
    }

    @Test
    public void theOldestMessagesGoFirst() {
        DiscordMessageLinks links = new DiscordMessageLinks();
        int max = DiscordMessageLinks.MAX_LINKS;
        int newest = max + 87;
        for (int index = 0; index <= newest; index++) {
            links.link(1000L + index, "d" + index, "", "", "");
        }
        assertEquals("", firstDiscordIdOf(links, 1000L));
        assertEquals(ChatMessageIds.NONE, links.messageIdOf("d0"));
        assertEquals("", firstDiscordIdOf(links, 1087L));
        assertEquals(ChatMessageIds.NONE, links.messageIdOf("d87"));
        assertEquals("d88", firstDiscordIdOf(links, 1088L));
        assertEquals(1088L, links.messageIdOf("d88"));
        assertEquals("d" + newest, firstDiscordIdOf(links, 1000L + newest));
        assertEquals(1000L + newest, links.messageIdOf("d" + newest));
        links.link(1088L, "d88b", "", "channel:2", "");
        for (int index = newest + 1; index < newest + max; index++) {
            links.link(1000L + index, "d" + index, "", "", "");
        }
        assertEquals("d88", firstDiscordIdOf(links, 1088L));
        assertEquals("d88b", links.discordIdOf(1088L, "channel:2"));
        assertEquals("", firstDiscordIdOf(links, 1089L));
        assertEquals("", firstDiscordIdOf(links, 1000L + newest));
        assertEquals("d" + (newest + 1), firstDiscordIdOf(links, 1000L + newest + 1));
        assertEquals("d" + (newest + max - 1),
                firstDiscordIdOf(links, 1000L + newest + max - 1));
    }

    @Test
    public void membersLinesAreFoundByTheChannelTheyWereReadFrom() {
        DiscordMessageLinks links = new DiscordMessageLinks();
        links.link(1000L, "111", "", "channel:5", "");
        links.link(2000L, "222", "", "channel:5", "hookA", "ooc");
        links.link(3000L, "333", "", "channel:6", "");
        links.link(4000L, "444", "", "channel:5", "");
        assertEquals(Arrays.asList("111", "444"), links.discordLinesIn("channel:5"));
        assertEquals(Arrays.asList("333"), links.discordLinesIn("channel:6"));
        assertTrue(links.discordLinesIn(null).isEmpty());
        assertEquals("ooc", links.copiesOf(2000L).get(0).channelLinkId);
        assertEquals("", links.copiesOf(1000L).get(0).channelLinkId);
    }

    @Test
    public void everyChangeMovesTheRevisionOn() {
        DiscordMessageLinks links = new DiscordMessageLinks();
        long start = links.revision();
        links.link(1000L, "111", "", "channel:5", "");
        long linked = links.revision();
        assertTrue(linked != start);
        links.link(1000L, "", "", "channel:5", "");
        links.snapshot();
        assertEquals(linked, links.revision());
        links.link(2000L, "222", "", "channel:5", "");
        assertTrue(links.revision() != linked);
    }

    @Test
    public void aRestoreReplacesWhatIsHeldAndPassesOverClashes() {
        DiscordMessageLinks links = new DiscordMessageLinks();
        links.link(9000L, "999", "", "channel:5", "");
        List<DiscordMessageLinks.SavedLink> saved = Arrays.asList(
                new DiscordMessageLinks.SavedLink(1000L, Arrays.asList(
                        new DiscordMessageLinks.SavedCopy("111", "channel:5", "ooc", "-# h\n"),
                        new DiscordMessageLinks.SavedCopy("112", "channel:5", "ooc", ""))),
                new DiscordMessageLinks.SavedLink(2000L, Arrays.asList(
                        new DiscordMessageLinks.SavedCopy("111", "channel:6", "", ""))),
                new DiscordMessageLinks.SavedLink(3000L, Arrays.asList(
                        new DiscordMessageLinks.SavedCopy("333", "channel:5", "", ""))));
        DiscordMessageLinks.MessageIndex allButThree = new DiscordMessageLinks.MessageIndex() {
            @Override
            public boolean holds(long messageId) {
                return messageId != 3000L;
            }
        };
        assertEquals(1, links.restore(saved, allButThree));
        assertEquals(ChatMessageIds.NONE, links.messageIdOf("999"));
        assertEquals(1000L, links.messageIdOf("111"));
        assertEquals(ChatMessageIds.NONE, links.messageIdOf("112"));
        assertEquals(ChatMessageIds.NONE, links.messageIdOf("333"));
        assertTrue(links.copiesOf(2000L).isEmpty());
        assertEquals(1, links.copiesOf(1000L).size());
        DiscordMessageLinks.Copy copy = links.copiesOf(1000L).get(0);
        assertEquals("", copy.webhookUrl);
        assertEquals("ooc", copy.channelLinkId);
        assertEquals("-# h\n", copy.header);
    }

    private static String firstDiscordIdOf(DiscordMessageLinks links,
                                           long messageId) {
        List<DiscordMessageLinks.Copy> copies = links.copiesOf(messageId);
        return copies.isEmpty() ? "" : copies.get(0).discordId;
    }

    private static String firstHeaderOf(DiscordMessageLinks links,
                                        long messageId) {
        List<DiscordMessageLinks.Copy> copies = links.copiesOf(messageId);
        return copies.isEmpty() ? "" : copies.get(0).header;
    }

    private static String firstDestinationOf(DiscordMessageLinks links,
                                             long messageId) {
        List<DiscordMessageLinks.Copy> copies = links.copiesOf(messageId);
        return copies.isEmpty() ? "" : copies.get(0).destination;
    }
}
