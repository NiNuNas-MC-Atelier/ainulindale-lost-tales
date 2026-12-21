package com.ninuna.losttales.chat;

import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import java.util.UUID;
import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class ChatRoleMaskAcrossSidesTest {

    @After
    public void tearDown() {
        ChatRoleCatalog.installServer(null);
        ChatRoleCatalog.resetToBuiltIn();
    }

    @Test
    public void aRoleTheServerKnowsStaysValidWhileTheClientHasForgottenIt() {
        ChatRoleCatalog.installServer(ChatRoleFixtures.catalogue());
        int operator = ChatRoleFixtures.OPERATOR.bit();
        assertTrue(ChatAccountRole.isValidMask(operator));
        LostTalesChatMessagePacket kept = new LostTalesChatMessagePacket(
                ChatChannel.GLOBAL, UUID.randomUUID(), "Aldric", "alice", "", 0, 0,
                "the gate holds", 1000000L, "", null, "", "", operator, false, 7L,
                ChatReplyReference.NONE, "");
        ChatRoleCatalog.resetToBuiltIn();
        assertTrue(ChatAccountRole.isValidMask(operator));
        assertTrue(kept.isWellFormed());
        assertFalse(ChatAccountRole.isValidMask(1 << 20));
    }

    @Test
    public void aClientAloneKnowsOnlyWhatItWasTold() {
        ChatRoleCatalog.installServer(null);
        ChatRoleCatalog.install(ChatRoleFixtures.catalogue());
        assertTrue(ChatAccountRole.isValidMask(ChatRoleFixtures.OPERATOR.bit()));
        ChatRoleCatalog.resetToBuiltIn();
        assertFalse(ChatAccountRole.isValidMask(ChatRoleFixtures.OPERATOR.bit()));
        assertTrue(ChatAccountRole.isValidMask(ChatAccountRole.TEAM.bit()));
    }
}
