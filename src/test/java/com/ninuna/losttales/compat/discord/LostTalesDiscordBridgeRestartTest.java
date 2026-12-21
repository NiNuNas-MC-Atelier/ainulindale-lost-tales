package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatChannelAccess;
import com.ninuna.losttales.chat.ChatChannelDescriptor;
import com.ninuna.losttales.chat.ChatChannelScope;
import com.ninuna.losttales.chat.ChatPresentationMode;
import com.ninuna.losttales.chat.ChatRecipientRule;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

// Carried over: the channels whose topic must say the server is offline, and how far each read
// channel got.
public final class LostTalesDiscordBridgeRestartTest {
    private static final String HOOK_A = "https://discord.com/api/webhooks/1/a";
    private static final String HOOK_B = "https://discord.com/api/webhooks/2/b";

    private static DiscordChannelLinks bound(String... entries) {
        return DiscordChannelLinks.parse(entries, true, null);
    }

    @Test
    public void aChannelWhoseTopicIsNoLongerKeptIsLeftForTheOfflineTopic() {
        List<String> kept = Arrays.asList("111", "222", "333");
        DiscordChannelLinks next = bound(
                "ooc=BIDIRECTIONAL;channel=111;webhook=" + HOOK_A,
                "global=GAME_TO_DISCORD;channel=222;webhook=" + HOOK_A);
        assertEquals(Arrays.asList("222", "333"),
                LostTalesDiscordBridge.topicsLeft(kept, next, true));
        assertEquals("no topic kept at all", kept,
                LostTalesDiscordBridge.topicsLeft(kept, next, false));
        assertEquals("the bridge switched off", kept,
                LostTalesDiscordBridge.topicsLeft(kept, DiscordChannelLinks.EMPTY,
                        false));
        DiscordChannelLinks same = bound(
                "ooc=BIDIRECTIONAL;channel=111;webhook=" + HOOK_A,
                "global=GAME_TO_DISCORD;channel=222;webhook=" + HOOK_B,
                "operator=GAME_TO_DISCORD;channel=333;webhook=" + HOOK_B + "-p");
        assertTrue(LostTalesDiscordBridge.topicsLeft(kept, same, true).isEmpty());
    }

    @Test
    public void aChannelHeardNearbyIsAmongThoseTheBridgeCannotCarry() {
        try {
            assertTrue(LostTalesDiscordBridge.closedChannels().contains("proximity"));
            assertFalse(LostTalesDiscordBridge.closedChannels().contains("ooc"));
            ChatChannel.installDefined(Arrays.asList(
                    defined("tavern", ChatRecipientRule.PROXIMITY),
                    defined("square", ChatRecipientRule.EVERYONE)),
                    null);
            assertTrue(LostTalesDiscordBridge.closedChannels().contains("tavern"));
            assertFalse(LostTalesDiscordBridge.closedChannels().contains("square"));
        } finally {
            ChatChannel.resetToBuiltIn();
        }
    }

    private static ChatChannelDescriptor defined(
            String id, ChatRecipientRule rule) {
        return new ChatChannelDescriptor(id, id,
                ChatPresentationMode.IN_CHARACTER, rule,
                ChatChannelAccess.NONE, 0xFFFFFF, true,
                ChatChannelScope.NONE);
    }

    @Test
    public void aRestartReadsOnOnlyWhereItReadBefore() {
        java.util.Map<String, String> seen = new java.util.HashMap<String, String>();
        seen.put("5", "100");
        seen.put("6", "200");
        seen.put("7", "300");
        String oocInFive = "ooc=DISCORD_TO_GAME;channel=5;webhook=" + HOOK_A;
        LostTalesDiscordBridge.keepSeenOfChannelsStillRead(seen,
                bound(oocInFive, "global=DISCORD_TO_GAME;channel=6;webhook=" + HOOK_B),
                bound(oocInFive, "global=DISCORD_TO_GAME;channel=7;webhook=" + HOOK_B));
        assertEquals(Collections.singletonMap("5", "100"), seen);
        LostTalesDiscordBridge.keepSeenOfChannelsStillRead(seen,
                DiscordChannelLinks.EMPTY, bound(oocInFive));
        assertTrue("a start after a stop reads from the newest line", seen.isEmpty());
    }
}
