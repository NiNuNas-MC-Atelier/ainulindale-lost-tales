package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.chat.ChatNamedPlayer;
import java.util.UUID;
import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public final class ChatArrivalsTest {

    @After
    public void cleanUp() {
        ChatArrivals.clear();
    }

    @Test
    public void anArrivalIsTakenOnceByItsAccountName() {
        ChatNamedPlayer nori = ChatNamedPlayer.account(UUID.randomUUID(), "Nori");
        ChatArrivals.note(nori, false);
        assertNull(ChatArrivals.take("Sam"));
        assertEquals(nori, ChatArrivals.take("nori"));
        assertNull(ChatArrivals.take("Nori"));
        assertNull(ChatArrivals.take(null));
    }

    @Test
    public void anInvisibleArrivalIsAnsweredOnce() {
        ChatArrivals.note(ChatNamedPlayer.account(UUID.randomUUID(), "Nori"), true);
        ChatNamedPlayer sam = ChatNamedPlayer.account(UUID.randomUUID(), "Sam");
        ChatArrivals.note(sam, false);
        assertTrue(ChatArrivals.arrivesInvisible("NORI"));
        assertNull("its join line names nobody", ChatArrivals.take("Nori"));
        assertFalse(ChatArrivals.arrivesInvisible("Sam"));
        assertEquals(sam, ChatArrivals.take("Sam"));
        assertFalse(ChatArrivals.arrivesInvisible(null));
    }

    @Test
    public void clearingForgetsEveryArrival() {
        ChatArrivals.note(ChatNamedPlayer.account(UUID.randomUUID(), "Nori"), false);
        ChatArrivals.clear();
        assertNull(ChatArrivals.take("Nori"));
    }
}
