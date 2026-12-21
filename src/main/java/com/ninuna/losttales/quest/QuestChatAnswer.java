package com.ninuna.losttales.quest;

public final class QuestChatAnswer {
    private static final String PREFIX = "losttales-quest:";
    public static final String ACCEPT = "accept";
    public static final String DECLINE = "decline";
    public static final String HAND_IN = "hand_in";
    public static final String CHOOSE = "choose";

    public final String action;
    public final int choice;
    public final String questId;

    private QuestChatAnswer(String action, int choice, String questId) {
        this.action = action;
        this.choice = choice;
        this.questId = questId;
    }

    public static String encode(String action, int choice, String questId) {
        return PREFIX + action + ":" + choice + ":" + questId;
    }

    public static QuestChatAnswer parse(String value) {
        if (value == null || !value.startsWith(PREFIX)) {
            return null;
        }
        String[] fields = value.substring(PREFIX.length()).split(":", 3);
        if (fields.length != 3 || !(ACCEPT.equals(fields[0])
                || DECLINE.equals(fields[0]) || HAND_IN.equals(fields[0])
                || CHOOSE.equals(fields[0]))) {
            return null;
        }
        int choice;
        try {
            choice = Integer.parseInt(fields[1]);
        } catch (NumberFormatException notANumber) {
            return null;
        }
        String questId = fields[2].trim();
        if (choice < -1 || choice >= LostTalesQuestRewards.MAX_PICKS
                || !LostTalesQuestIds.fits(questId) || questId.length() == 0) {
            return null;
        }
        return new QuestChatAnswer(fields[0], choice, questId);
    }
}
