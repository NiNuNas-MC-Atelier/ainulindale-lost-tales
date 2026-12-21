package com.ninuna.losttales.client.quest;

import com.ninuna.losttales.quest.QuestFellowCount;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import net.minecraft.util.StatCollector;

public final class ClientQuestFellows {
    public static final String TIP_SHARING_OFF = "gui.losttales.quest.fellow.sharing_off";
    public static final String TIP_NOT_SHARED = "gui.losttales.quest.fellow.not_shared";
    public static final String TIP_AWAY = "gui.losttales.quest.fellow.away";

    private static List<QuestFellowCount> counts = Collections.emptyList();
    private static boolean shared = true;

    private ClientQuestFellows() {}

    public static final class Part {
        private final String text;
        private final String tipKey;

        Part(String text, String tipKey) {
            this.text = text == null ? "" : text;
            this.tipKey = tipKey == null ? "" : tipKey;
        }

        public String getText() {
            return this.text;
        }

        public boolean isCounted() {
            return this.tipKey.length() == 0;
        }

        public String getTipKey() {
            return this.tipKey;
        }
    }

    public static synchronized void set(Collection<QuestFellowCount> sent, boolean sharing) {
        counts = sent == null || sent.isEmpty()
                ? Collections.<QuestFellowCount>emptyList()
                : Collections.unmodifiableList(new ArrayList<QuestFellowCount>(sent));
        shared = sharing;
    }

    public static synchronized void clear() {
        counts = Collections.emptyList();
        shared = true;
    }

    public static synchronized boolean isShared() {
        return shared;
    }

    public static synchronized List<QuestFellowCount> of(String questId) {
        List<QuestFellowCount> found = new ArrayList<QuestFellowCount>();
        for (QuestFellowCount count : counts) {
            if (count.getQuestId().equals(questId)) {
                found.add(count);
            }
        }
        return found;
    }

    static String whyNotCounted(boolean serverShares, boolean objectiveShared,
                                boolean travelling) {
        if (!serverShares) {
            return TIP_SHARING_OFF;
        }
        if (!objectiveShared) {
            return TIP_NOT_SHARED;
        }
        return travelling ? "" : TIP_AWAY;
    }

    public static List<Part> partsFor(String questId, String objectiveId, int target,
                                      boolean objectiveShared) {
        boolean serverShares = isShared();
        List<Part> parts = new ArrayList<Part>();
        for (QuestFellowCount count : of(questId)) {
            int reached = count.countOf(objectiveId);
            parts.add(new Part(count.isPast() || reached >= target
                    ? StatCollector.translateToLocalFormatted(
                            "gui.losttales.quest.fellow.done", count.getName())
                    : StatCollector.translateToLocalFormatted(
                            "gui.losttales.quest.fellow.count", count.getName(),
                            String.valueOf(reached), String.valueOf(target)),
                    whyNotCounted(serverShares, objectiveShared, count.isTravelling())));
        }
        return parts;
    }
}
