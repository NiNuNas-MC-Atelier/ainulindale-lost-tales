package com.ninuna.losttales.compat.lotr;

import com.ninuna.losttales.quest.LostTalesQuestCategory;
import lotr.common.quest.LOTRMiniQuest;
import lotr.common.quest.LOTRMiniQuestWelcome;

// The welcome quest goes under tutorials, a faction's quest under factions, any other under
// regional.
public final class LotrQuestCategory {
    private LotrQuestCategory() {}

    public static String of(LOTRMiniQuest quest) {
        if (quest instanceof LOTRMiniQuestWelcome) {
            return LostTalesQuestCategory.TUTORIALS;
        }
        String faction = quest == null ? null : quest.getFactionSubtitle();
        return faction == null || faction.length() == 0
                ? LostTalesQuestCategory.REGIONAL
                : LostTalesQuestCategory.FACTIONS;
    }
}
