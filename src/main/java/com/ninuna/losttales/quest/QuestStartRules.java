package com.ninuna.losttales.quest;

import com.ninuna.losttales.quest.missive.MissiveWords;
import com.ninuna.losttales.quest.player.LostTalesQuestPlayerData;
import com.ninuna.losttales.quest.progress.LostTalesQuestHistoryEntry;
import java.util.UUID;

public final class QuestStartRules {

    private QuestStartRules() {}

    public enum Verdict {
        ADMIT,
        UNKNOWN_QUEST,
        WORLD_QUEST,
        NO_PLAYER_DATA,
        UNPROVEN,
        WRONG_START,
        OFFER,
        ALREADY_ACTIVE,
        ALREADY_COMPLETED,
        NOT_RESTARTABLE,
        TOO_SOON
    }

    public static Verdict judge(LostTalesQuestDefinition quest,
                                LostTalesQuestPlayerData data,
                                QuestStartProof.Way way, boolean proven,
                                boolean itemStarts, boolean interactionStarts,
                                long now) {
        if (quest == null || way == null) {
            return Verdict.UNKNOWN_QUEST;
        }
        if (quest.isWorldQuest()) {
            return Verdict.WORLD_QUEST;
        }
        if (data == null) {
            return Verdict.NO_PLAYER_DATA;
        }
        if (!proven) {
            return Verdict.UNPROVEN;
        }
        boolean offered = LostTalesQuestConversation.of(quest).isOffered();
        if (!wayAllowed(quest, way, offered, itemStarts, interactionStarts)) {
            return Verdict.WRONG_START;
        }
        if (way == QuestStartProof.Way.TOUCH && offered) {
            return Verdict.OFFER;
        }
        if (data.isQuestActive(quest.getId())) {
            return Verdict.ALREADY_ACTIVE;
        }
        LostTalesQuestHistoryEntry history =
                data.getQuestHistoryEntry(quest.getId());
        if (!quest.mayTakeAgain(history)) {
            return history != null && history.isCompleted()
                    ? Verdict.ALREADY_COMPLETED : Verdict.NOT_RESTARTABLE;
        }
        if (!quest.mayTakeAgain(history, now)) {
            return Verdict.TOO_SOON;
        }
        return Verdict.ADMIT;
    }

    private static boolean wayAllowed(LostTalesQuestDefinition quest,
                                      QuestStartProof.Way way,
                                      boolean offered, boolean itemStarts,
                                      boolean interactionStarts) {
        switch (way) {
            case COMMAND:
                return true;
            case ITEM:
                return !offered && itemStarts && quest.canStartFromItem();
            case TOUCH:
                return interactionStarts && quest.canStartFromInteraction();
            case CONVERSATION:
                return offered && interactionStarts
                        && quest.canStartFromInteraction();
            case CARD:
                return quest.canStartFromShare(itemStarts, interactionStarts);
            case LETTER:
                return MissiveWords.isMissive(quest.getWords());
            default:
                return false;
        }
    }

    public static boolean cardHolds(UUID joinerId, UUID authorId,
                                    boolean authorRunsIt) {
        return joinerId != null && authorId != null
                && !authorId.equals(joinerId) && authorRunsIt;
    }
}
