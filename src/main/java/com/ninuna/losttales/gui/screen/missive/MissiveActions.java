package com.ninuna.losttales.gui.screen.missive;

import com.ninuna.losttales.quest.missive.MissiveNotice;

final class MissiveActions {
    static final String WHY = "gui.losttales.missive.why.";

    private MissiveActions() {}

    static String whyNotAccept(MissiveNotice picked, boolean alreadyActive,
                               boolean waiting) {
        if (picked == null) {
            return WHY + "pick";
        }
        if (picked.isWorld()) {
            return WHY + "world";
        }
        return whyNotAcceptLetter(picked.isReadable(), alreadyActive, waiting);
    }

    static String whyNotTake(MissiveNotice picked, boolean inventoryFull,
                             boolean waiting) {
        if (picked == null) {
            return WHY + "pick";
        }
        if (picked.isWorld()) {
            return WHY + "world";
        }
        if (inventoryFull) {
            return WHY + "inventory_full";
        }
        return waiting ? WHY + "waiting" : "";
    }

    static String whyNotPin(int lettersCarried, int notices, int maxNotices,
                            int slots, boolean waiting) {
        if (lettersCarried <= 0) {
            return WHY + "no_letters";
        }
        if (notices >= Math.min(maxNotices, slots)) {
            return WHY + "board_full";
        }
        return waiting ? WHY + "waiting" : "";
    }

    static String whyNotHandIn(int waitingMissives, boolean waiting) {
        if (waitingMissives <= 0) {
            return WHY + "nothing_to_hand_in";
        }
        return waiting ? WHY + "waiting" : "";
    }

    static String whyNotAcceptLetter(boolean readable, boolean alreadyActive,
                                     boolean waiting) {
        if (!readable) {
            return WHY + "unreadable";
        }
        if (alreadyActive) {
            return WHY + "already_active";
        }
        return waiting ? WHY + "waiting" : "";
    }

    static boolean stillHolds(String openedQuestId, String questIdNow) {
        return questIdNow != null && openedQuestId != null
                && openedQuestId.equals(questIdNow);
    }

    static final String MISSIVE_LINES = "chat.losttales.missive.";
    static final String REQUIREMENT_LINES = "chat.losttales.quest.requires.";

    static boolean answersRequest(String key) {
        return key != null && (key.startsWith(MISSIVE_LINES)
                || saysRequirement(key));
    }

    static boolean saysRequirement(String key) {
        return key != null && key.startsWith(REQUIREMENT_LINES);
    }
}
