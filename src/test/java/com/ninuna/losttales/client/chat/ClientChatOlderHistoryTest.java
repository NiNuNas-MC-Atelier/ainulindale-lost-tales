package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatMessageIds;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public final class ClientChatOlderHistoryTest {
    private static final ConversationPage GLOBAL = ConversationPage.of(ChatChannel.GLOBAL);
    private static final ConversationPage OOC = ConversationPage.of(ChatChannel.OOC);
    private static final long NOW = 1000L * 1000000L;
    private static final int ROOMY = 1000;

    @Before
    public void setUp() {
        ClientChatOlderHistory.clear();
    }

    @After
    public void tearDown() {
        ClientChatOlderHistory.clear();
    }

    @Test
    public void oneAskPerOldestLineThenAWaitThenDone() {
        assertEquals(ClientChatOlderHistory.Decision.ASK,
                ClientChatOlderHistory.decide(GLOBAL, 500L, NOW, 10, ROOMY));
        assertEquals(ClientChatOlderHistory.Decision.WAIT,
                ClientChatOlderHistory.decide(GLOBAL, 500L, NOW + 1L, 10, ROOMY));
        assertEquals(ClientChatOlderHistory.Decision.WAIT,
                ClientChatOlderHistory.decide(GLOBAL, 500L,
                        NOW + ClientChatOlderHistory.ANSWER_NANOS - 1L, 10, ROOMY));
        assertEquals(ClientChatOlderHistory.Decision.DONE,
                ClientChatOlderHistory.decide(GLOBAL, 500L,
                        NOW + ClientChatOlderHistory.ANSWER_NANOS, 10, ROOMY));
        assertEquals(ClientChatOlderHistory.Decision.DONE,
                ClientChatOlderHistory.decide(GLOBAL, 400L,
                        NOW + ClientChatOlderHistory.ANSWER_NANOS * 2L, 10, ROOMY));
    }

    @Test
    public void anAnsweredAskLeadsToTheNextPage() {
        assertEquals(ClientChatOlderHistory.Decision.ASK,
                ClientChatOlderHistory.decide(GLOBAL, 500L, NOW, 10, ROOMY));
        assertEquals(ClientChatOlderHistory.Decision.ASK,
                ClientChatOlderHistory.decide(GLOBAL, 450L, NOW + 1L, 60, ROOMY));
        assertEquals(ClientChatOlderHistory.Decision.WAIT,
                ClientChatOlderHistory.decide(GLOBAL, 450L, NOW + 2L, 60, ROOMY));
    }

    @Test
    public void viewsAreAskedAboutApart() {
        assertEquals(ClientChatOlderHistory.Decision.ASK,
                ClientChatOlderHistory.decide(GLOBAL, 500L, NOW, 10, ROOMY));
        assertEquals(ClientChatOlderHistory.Decision.ASK,
                ClientChatOlderHistory.decide(OOC, 500L, NOW, 10, ROOMY));
        assertEquals(ClientChatOlderHistory.Decision.WAIT,
                ClientChatOlderHistory.decide(OOC, 500L, NOW + 1L, 10, ROOMY));
    }

    @Test
    public void nothingIsAskedWithoutANamedLineOrWithoutRoom() {
        assertEquals(ClientChatOlderHistory.Decision.DONE,
                ClientChatOlderHistory.decide(GLOBAL, ChatMessageIds.NONE, NOW, 10, ROOMY));
        assertEquals(ClientChatOlderHistory.Decision.DONE,
                ClientChatOlderHistory.decide(GLOBAL, -4L, NOW, 10, ROOMY));
        assertEquals(ClientChatOlderHistory.Decision.DONE,
                ClientChatOlderHistory.decide(null, 500L, NOW, 10, ROOMY));
        assertEquals(ClientChatOlderHistory.Decision.DONE,
                ClientChatOlderHistory.decide(GLOBAL, 500L, NOW,
                        ROOMY - ClientChatOlderHistory.CAPACITY_MARGIN + 1, ROOMY));
        assertEquals(ClientChatOlderHistory.Decision.ASK,
                ClientChatOlderHistory.decide(GLOBAL, 500L, NOW,
                        ROOMY - ClientChatOlderHistory.CAPACITY_MARGIN, ROOMY));
    }

    @Test
    public void aClearedHistoryStartsOver() {
        assertEquals(ClientChatOlderHistory.Decision.ASK,
                ClientChatOlderHistory.decide(GLOBAL, 500L, NOW, 10, ROOMY));
        assertEquals(ClientChatOlderHistory.Decision.DONE,
                ClientChatOlderHistory.decide(GLOBAL, 500L,
                        NOW + ClientChatOlderHistory.ANSWER_NANOS, 10, ROOMY));
        ClientChatOlderHistory.clear();
        assertEquals(ClientChatOlderHistory.Decision.ASK,
                ClientChatOlderHistory.decide(GLOBAL, 500L, NOW, 10, ROOMY));
        assertEquals(ClientChatOlderHistory.Decision.ASK,
                ClientChatOlderHistory.decide(GLOBAL, 900L, NOW + 1L, 10, ROOMY));
    }
}
