package com.ninuna.losttales.compat.discord.gateway;

import com.google.gson.JsonObject;
import java.io.IOException;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class DiscordGatewayCloseTest {

    @Test
    public void aWrongTokenOrARefusedSessionClosesItForGood() {
        int[] fatal = {4004, 4010, 4011, 4012, 4013};
        for (int code : fatal) {
            assertTrue("close " + code,
                    DiscordGatewayClient.closesForGood(code, false));
            assertTrue("close " + code + " with the member intents",
                    DiscordGatewayClient.closesForGood(code, true));
        }
    }

    @Test
    public void refusedMemberIntentsAreDroppedWhileAMissingMessageIntentIsNot() {
        assertFalse("the member intents are dropped and it connects again",
                DiscordGatewayClient.closesForGood(4014, true));
        assertTrue("without them the message intent is what is missing",
                DiscordGatewayClient.closesForGood(4014, false));
    }

    @Test
    public void aClosedGatewayNamesTheIntentItWasRefusedFor() {
        String alone = DiscordGatewayClient.closedForGoodReason(4014, false);
        assertTrue(alone, alone.contains("Message Content"));
        assertFalse(alone, alone.contains("Server Members"));
        String both = DiscordGatewayClient.closedForGoodReason(4014, true);
        assertTrue(both, both.contains("Message Content"));
        assertTrue(both, both.contains("Server Members and Presence"));
        assertTrue(DiscordGatewayClient.closedForGoodReason(4004, false).contains("token"));
    }

    @Test
    public void anyOtherCloseIsFollowedByAReconnect() {
        int[] others = {1000, 1006, 4000, 4001, 4007, 4008, 4009};
        for (int code : others) {
            assertFalse("close " + code,
                    DiscordGatewayClient.closesForGood(code, false));
        }
    }

    @Test
    public void aNewClientIsNotClosedForGood() {
        DiscordGatewayClient client = new DiscordGatewayClient("token", false,
                new DiscordGatewayClient.Listener() {
                    @Override
                    public String fetchGatewayUrl() throws IOException {
                        return "";
                    }

                    @Override
                    public void onReady(JsonObject ready) {}

                    @Override
                    public void onEvent(String name, JsonObject data) {}

                    @Override
                    public void onConnected() {}

                    @Override
                    public void onDisconnected() {}

                    @Override
                    public void onMembersRefused() {}
                });
        assertFalse(client.isClosedForGood());
    }
}
