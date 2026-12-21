package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatChannelScope;
import com.ninuna.losttales.fellowship.model.Fellowship;
import com.ninuna.losttales.fellowship.model.FellowshipFixtures;
import com.ninuna.losttales.fellowship.model.FellowshipColor;
import com.ninuna.losttales.fellowship.model.FellowshipMember;

import org.junit.Test;

import java.util.ArrayList;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class ChatChannelScopeValueTest {

    private static final UUID ALDRIC =
            UUID.fromString("e0000000-0000-0000-0000-00000000000e");
    private static final String GONDOR = "lotr:gondor";

    @Test
    public void onlyTheScopedChannelsAreMoreThanOneConversation() {
        assertTrue(ChatChannel.FACTION.isScoped());
        assertTrue(ChatChannel.FELLOWSHIP.isScoped());
        assertEquals(ChatChannelScope.FACTION, ChatChannel.FACTION.getScope());
        assertEquals(ChatChannelScope.FELLOWSHIP, ChatChannel.FELLOWSHIP.getScope());

        assertFalse(ChatChannel.GLOBAL.isScoped());
        assertFalse(ChatChannel.PROXIMITY.isScoped());
        assertFalse(ChatChannel.OOC.isScoped());
        assertFalse(ChatChannel.OPERATOR.isScoped());
        assertFalse(ChatChannel.CONSOLE.isScoped());
        assertFalse(ChatChannel.WHISPER.isScoped());
    }

    @Test
    public void aFactionLineNamesItsFaction() {
        assertEquals(GONDOR, ChatChannelPolicy.scopeValueOf(
                ChatChannel.FACTION, null, GONDOR));
    }

    @Test
    public void aFellowshipLineNamesItsFellowship() {
        Fellowship first = fellowship();
        Fellowship second = fellowship();

        String firstScope = ChatChannelPolicy.scopeValueOf(
                ChatChannel.FELLOWSHIP, first, GONDOR);
        String secondScope = ChatChannelPolicy.scopeValueOf(
                ChatChannel.FELLOWSHIP, second, GONDOR);

        assertEquals(first.getFellowshipId().toString(), firstScope);
        assertFalse("two fellowships are two conversations",
                firstScope.equals(secondScope));
    }


    @Test
    public void anUnscopedChannelNamesNoConversation() {
        assertEquals("", ChatChannelPolicy.scopeValueOf(
                ChatChannel.GLOBAL, fellowship(), GONDOR));
        assertEquals("", ChatChannelPolicy.scopeValueOf(
                ChatChannel.OOC, fellowship(), GONDOR));
        assertEquals("", ChatChannelPolicy.scopeValueOf(null, fellowship(), GONDOR));
    }

    @Test
    public void aScopedChannelWithNothingToNameNamesNothing() {
        assertEquals("", ChatChannelPolicy.scopeValueOf(
                ChatChannel.FELLOWSHIP, null, GONDOR));
        assertEquals("", ChatChannelPolicy.scopeValueOf(
                ChatChannel.FACTION, fellowship(), ""));
        assertEquals("", ChatChannelPolicy.scopeValueOf(
                ChatChannel.FACTION, fellowship(), null));
    }

    private static Fellowship fellowship() {
        ArrayList<FellowshipMember> members = new ArrayList<FellowshipMember>();
        members.add(new FellowshipMember(ALDRIC, UUID.randomUUID(), "Aldric", 1L,
                FellowshipColor.GREEN));
        return FellowshipFixtures.of(UUID.randomUUID(), ALDRIC, members);
    }
}
