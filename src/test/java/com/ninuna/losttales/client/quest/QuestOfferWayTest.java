package com.ninuna.losttales.client.quest;

import org.junit.Test;

import static org.junit.Assert.assertSame;

public final class QuestOfferWayTest {

    @Test
    public void nothingOpenOpensTheConversation() {
        assertSame(QuestOfferWay.CONVERSATION, QuestOfferWay.of(true, false));
    }

    @Test
    public void anOpenScreenSendsTheOfferToTheChat() {
        assertSame(QuestOfferWay.CHAT, QuestOfferWay.of(true, true));
    }

    @Test
    public void theConversationSwitchedOffSendsTheOfferToTheChat() {
        assertSame(QuestOfferWay.CHAT, QuestOfferWay.of(false, false));
        assertSame(QuestOfferWay.CHAT, QuestOfferWay.of(false, true));
    }
}
