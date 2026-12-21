package com.ninuna.losttales.chat;

import org.junit.After;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

public final class ChatChannelDefinitionBoundsTest {

    private final List<String> warnings = new ArrayList<String>();
    private final ChatRoleConfig.Warnings collector =
            new ChatRoleConfig.Warnings() {
                @Override
                public void warn(String message) {
                    ChatChannelDefinitionBoundsTest.this.warnings.add(message);
                }
            };

    @After
    public void tearDown() {
        ChatChannel.resetToBuiltIn();
        ChatChannelGates.install(ChatChannelGates.defaults());
    }

    @Test
    public void aNameTooLongToCarryIsCutAndReported() {
        List<ChatChannelDescriptor> defined = ChatRoleConfig
                .parseChannelDefinitions(new String[] {
                        "trade=name:A Very Long Channel Name Indeed;rule:everyone"
                }, this.collector);

        assertEquals(1, defined.size());
        assertEquals(ChatChannelDescriptor.MAX_DISPLAY_NAME_LENGTH,
                defined.get(0).getDisplayName().length());
        assertTrue(warned("has a name longer than"));
    }

    @Test
    public void moreChannelsThanCanBeCarriedAreRefusedAndReported() {
        int over = ChatChannel.MAX_DEFINED_CHANNELS + 3;
        String[] entries = new String[over];
        for (int index = 0; index < over; index++) {
            entries[index] = "chan" + index + "=rule:everyone";
        }

        List<ChatChannelDescriptor> defined =
                ChatRoleConfig.parseChannelDefinitions(entries, this.collector);

        assertEquals(ChatChannel.MAX_DEFINED_CHANNELS, defined.size());
        assertTrue(warned("past the"));
    }

    @Test
    public void aGateFollowsItsChannelThroughAReregistration() {
        ChatChannelDescriptor descriptor = ChatRoleConfig
                .parseChannelDefinitions(new String[] { "trade=rule:everyone" },
                        this.collector).get(0);
        ChatChannel.installDefined(
                Collections.singletonList(descriptor), null);
        ChatChannel first = ChatChannel.fromId("trade");
        assertNotNull(first);

        Map<ChatChannel, ChatChannelGates.Gate> gates =
                new HashMap<ChatChannel, ChatChannelGates.Gate>();
        gates.put(first, new ChatChannelGates.Gate(
                Collections.singleton("mod"), Collections.singleton("mod")));
        ChatChannelGates.install(ChatChannelGates.of(gates));

        ChatChannel.installDefined(
                Collections.singletonList(descriptor), null);
        ChatChannel second = ChatChannel.fromId("trade");
        assertNotNull(second);
        assertNotSame("the registry hands out a new instance each time",
                first, second);

        assertTrue(ChatChannelGates.current().hasEntry(second));
        assertTrue(ChatChannelGates.current().gateOf(second).asksAnything());
    }

    @Test
    public void installingAChannelSetLeavesTheBuiltInsAlone() {
        ChatChannel.installDefined(ChatRoleConfig.parseChannelDefinitions(
                new String[] { "trade=rule:everyone" }, this.collector), null);

        assertNotNull(ChatChannel.fromId("trade"));
        assertNotNull(ChatChannel.fromId("global"));
        assertNotNull(ChatChannel.fromId("whisper"));

        ChatChannel.installDefined(ChatRoleConfig.parseChannelDefinitions(
                new String[] { "market=rule:everyone" }, this.collector), null);

        assertNotNull(ChatChannel.fromId("market"));
        assertEquals(null, ChatChannel.fromId("trade"));
        assertNotNull(ChatChannel.fromId("global"));
    }

    @Test
    public void aBuiltInIdIsNotAConfigsToTake() {
        ChatChannel builtIn = ChatChannel.fromId("global");
        ChatChannel.installDefined(Collections.singletonList(
                new ChatChannelDescriptor("global", "Stolen",
                        ChatPresentationMode.IN_CHARACTER,
                        ChatRecipientRule.EVERYONE, ChatChannelAccess.NONE,
                        0xFFFFFF, false, ChatChannelScope.NONE)), this.channelWarnings());

        assertEquals(builtIn, ChatChannel.fromId("global"));
        assertFalse(this.warnings.isEmpty());
    }

    private ChatChannel.Warnings channelWarnings() {
        return new ChatChannel.Warnings() {
            @Override
            public void warn(String message) {
                ChatChannelDefinitionBoundsTest.this.warnings.add(message);
            }
        };
    }

    private boolean warned(String fragment) {
        for (String warning : this.warnings) {
            if (warning.contains(fragment)) {
                return true;
            }
        }
        return false;
    }
}
