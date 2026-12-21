package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.network.packet.ChatPacketFixtures;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import java.util.List;
import java.util.UUID;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public final class ClientChatPendingEchoesTest {
    private static final UUID SENDER = UUID.randomUUID();

    @Before
    public void setUp() {
        ClientChatPendingEchoes.clear();
    }

    @After
    public void tearDown() {
        ClientChatPendingEchoes.clear();
    }

    @Test
    public void namesAreNeverZero() {
        for (int index = 0; index < 8; index++) {
            assertTrue(ClientChatPendingEchoes.nextNonce() != 0L);
        }
    }

    @Test
    public void aPromisedLineIsPendingUntilItIsTaken() {
        long nonce = ClientChatPendingEchoes.nextNonce();
        ClientChatPendingEchoes.remember(nonce, 41, packet(), page(), null,
                1000L);
        assertTrue(ClientChatPendingEchoes.isPending(41));

        ClientChatPendingEchoes.Pending taken =
                ClientChatPendingEchoes.take(nonce);
        assertNotNull(taken);
        assertEquals(41, taken.chatLineId);
        assertFalse(ClientChatPendingEchoes.isPending(41));
        assertNull(ClientChatPendingEchoes.take(nonce));
    }

    @Test
    public void anUnknownNameTakesNothing() {
        assertNull(ClientChatPendingEchoes.take(12345L));
        assertFalse(ClientChatPendingEchoes.isPending(7));
    }

    @Test
    public void onlyPromisesPastTheTimeoutAreGivenUpOn() {
        long old = ClientChatPendingEchoes.nextNonce();
        long recent = ClientChatPendingEchoes.nextNonce();
        ClientChatPendingEchoes.remember(old, 1, packet(), page(), null, 0L);
        ClientChatPendingEchoes.remember(recent, 2, packet(), page(), null,
                ClientChatPendingEchoes.TIMEOUT_MILLIS);

        List<ClientChatPendingEchoes.Pending> gone =
                ClientChatPendingEchoes.expired(
                        ClientChatPendingEchoes.TIMEOUT_MILLIS + 1L);
        assertEquals(1, gone.size());
        assertEquals(1, gone.get(0).chatLineId);
        assertFalse(ClientChatPendingEchoes.isPending(1));
        assertTrue(ClientChatPendingEchoes.isPending(2));
        assertTrue(ClientChatPendingEchoes.expired(
                ClientChatPendingEchoes.TIMEOUT_MILLIS + 1L).isEmpty());
    }

    @Test
    public void clearingForgetsEverything() {
        long nonce = ClientChatPendingEchoes.nextNonce();
        ClientChatPendingEchoes.remember(nonce, 3, packet(), page(), null, 0L);
        assertTrue(ClientChatPendingEchoes.isPending(3));
        ClientChatPendingEchoes.clear();
        assertFalse(ClientChatPendingEchoes.isPending(3));
        assertNull(ClientChatPendingEchoes.take(nonce));
        assertTrue(ClientChatPendingEchoes.expired(
                ClientChatPendingEchoes.TIMEOUT_MILLIS + 1L).isEmpty());
    }

    private static ConversationPage page() {
        return ConversationPage.of(ChatChannel.OOC);
    }

    private static LostTalesChatMessagePacket packet() {
        return ChatPacketFixtures.line(ChatChannel.OOC, "Steve", "Steve", "hello").sender(SENDER)
                .build();
    }
}
