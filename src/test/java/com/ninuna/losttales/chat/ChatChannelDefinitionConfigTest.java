package com.ninuna.losttales.chat;

import org.junit.After;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class ChatChannelDefinitionConfigTest {

    private final List<String> warnings = new ArrayList<String>();
    private final ChatRoleConfig.Warnings collector =
            new ChatRoleConfig.Warnings() {
                @Override
                public void warn(String message) {
                    ChatChannelDefinitionConfigTest.this.warnings.add(message);
                }
            };

    @After
    public void tearDown() {
        ChatChannel.resetToBuiltIn();
    }

    @Test
    public void anEntryDescribesAChannel() {
        List<ChatChannelDescriptor> defined = parse(
                "trade=name:Trade;rule:everyone;colour:C9A227;ooc:true;bridge:true");

        assertEquals(1, defined.size());
        ChatChannelDescriptor channel = defined.get(0);
        assertEquals("trade", channel.getId());
        assertEquals("Trade", channel.getDisplayName());
        assertEquals(ChatRecipientRule.EVERYONE, channel.getRecipientRule());
        assertEquals(ChatPresentationMode.OUT_OF_CHARACTER,
                channel.getPresentation());
        assertEquals(0xC9A227, channel.getDisplayColor());
        assertTrue(channel.isBridgeable());
        assertEquals("a config names no conversation of its own",
                ChatChannelScope.NONE, channel.getScope());
        assertTrue(this.warnings.isEmpty());
    }

    @Test
    public void anEntryLeftToItselfTakesTheQuietDefaults() {
        ChatChannelDescriptor channel = parse("tavern").get(0);

        assertEquals("tavern", channel.getId());
        assertEquals("named by its id when it names nothing else",
                "tavern", channel.getDisplayName());
        assertEquals(ChatRecipientRule.EVERYONE, channel.getRecipientRule());
        assertEquals(ChatPresentationMode.IN_CHARACTER, channel.getPresentation());
        assertFalse("nothing is bridged unless the file says so",
                channel.isBridgeable());
    }

    @Test
    public void proximityAndOperatorRoutingMayBeNamed() {
        assertEquals(ChatRecipientRule.PROXIMITY,
                parse("near=rule:proximity").get(0).getRecipientRule());
        assertEquals(ChatRecipientRule.OPERATORS,
                parse("staff=rule:operators").get(0).getRecipientRule());
    }

    @Test
    public void aRoutingAConfigCannotDescribeIsRefused() {
        assertTrue(parse("mine=rule:fellowship").isEmpty());
        assertTrue(parse("kin=rule:faction").isEmpty());
        assertTrue(parse("quiet=rule:whisper").isEmpty());
        assertTrue(parse("notes=rule:self").isEmpty());
        assertEquals(4, this.warnings.size());
        for (String warning : this.warnings) {
            assertTrue(warning, warning.contains("routing"));
        }
    }

    @Test
    public void aBuiltInChannelIsNeverRedefined() {
        assertTrue(parse("global=name:Mine;rule:everyone").isEmpty());
        assertTrue(parse("operator=name:Mine;rule:everyone").isEmpty());
        assertEquals(2, this.warnings.size());
        assertTrue(this.warnings.get(0).contains("built-in channel"));
    }

    @Test
    public void anIdThatNothingCouldCarryIsRefused() {
        assertTrue(parse("=name:Nameless").isEmpty());
        assertTrue(parse("Has Spaces=rule:everyone").isEmpty());
        assertTrue(parse("way_too_long_a_channel_id=rule:everyone").isEmpty());
        assertTrue(parse("bad-punctuation=rule:everyone").isEmpty());
        assertEquals(4, this.warnings.size());
    }

    @Test
    public void anIdDefinedTwiceIsTakenOnce() {
        List<ChatChannelDescriptor> defined = parse(
                "trade=name:First;rule:everyone", "trade=name:Second;rule:everyone");

        assertEquals(1, defined.size());
        assertEquals("First", defined.get(0).getDisplayName());
        assertEquals(1, this.warnings.size());
        assertTrue(this.warnings.get(0).contains("twice"));
    }

    @Test
    public void aColourThatIsNotOneIsReported() {
        ChatChannelDescriptor channel = parse("trade=colour:notacolour").get(0);

        assertEquals(1, this.warnings.size());
        assertTrue(this.warnings.get(0).contains("not a colour"));
        assertTrue("a channel still comes out of it",
                channel.getDisplayColor() != 0);
    }

    @Test
    public void blankLinesAndCommentsAreSkippedInSilence() {
        assertTrue(parse("", "   ", "# a note").isEmpty());
        assertTrue(this.warnings.isEmpty());
    }

    @Test
    public void aDefinedChannelBecomesAChannel() {
        ChatChannel trade = ChatChannel.register(
                parse("trade=name:Trade;rule:everyone").get(0));

        assertEquals(trade, ChatChannel.fromId("trade"));
        assertFalse("and is known not to be the code's own",
                ChatChannel.isBuiltIn(trade));
        assertTrue(ChatChannel.isBuiltIn(ChatChannel.GLOBAL));
    }

    private List<ChatChannelDescriptor> parse(String... entries) {
        return ChatRoleConfig.parseChannelDefinitions(entries, this.collector);
    }
}
