package com.ninuna.losttales.quest;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class ServerQuestVisibility {
    private ServerQuestVisibility() {}

    static List<String> newlyVisible(Set<String> sent,
                                     Collection<String> wanted,
                                     Set<String> serverQuests) {
        Set<String> fresh = new LinkedHashSet<String>();
        if (wanted != null) {
            for (String questId : wanted) {
                if (questId != null && serverQuests.contains(questId)
                        && !sent.contains(questId)) {
                    fresh.add(questId);
                }
            }
        }
        return new ArrayList<String>(fresh);
    }

    static Set<String> afterReload(Set<String> sent, Collection<String> inLog,
                                   Set<String> serverQuests) {
        Set<String> kept = new LinkedHashSet<String>();
        for (String questId : sent) {
            if (serverQuests.contains(questId)) {
                kept.add(questId);
            }
        }
        if (inLog != null) {
            for (String questId : inLog) {
                if (questId != null && serverQuests.contains(questId)) {
                    kept.add(questId);
                }
            }
        }
        return kept;
    }
}
