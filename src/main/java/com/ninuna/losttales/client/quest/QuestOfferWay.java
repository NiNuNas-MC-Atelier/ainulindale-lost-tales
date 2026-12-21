package com.ninuna.losttales.client.quest;

public enum QuestOfferWay {
    CONVERSATION,
    CHAT;

    public static QuestOfferWay of(boolean conversationOn, boolean screenOpen) {
        return conversationOn && !screenOpen ? CONVERSATION : CHAT;
    }
}
