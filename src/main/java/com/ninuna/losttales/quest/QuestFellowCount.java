package com.ninuna.losttales.quest;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class QuestFellowCount {
    public static final int MAX_NAME_CHARACTERS = 64;
    public static final int MAX_OBJECTIVES = 64;

    private final String questId;
    private final String name;
    private final boolean past;
    private final boolean travelling;
    private final Map<String, Integer> counts;

    public QuestFellowCount(String questId, String name, boolean past,
                            boolean travelling, Map<String, Integer> counts) {
        this.questId = questId == null ? "" : questId;
        String shown = name == null ? "" : name;
        this.name = shown.length() > MAX_NAME_CHARACTERS
                ? shown.substring(0, MAX_NAME_CHARACTERS) : shown;
        this.past = past;
        this.travelling = travelling;
        LinkedHashMap<String, Integer> kept = new LinkedHashMap<String, Integer>();
        if (!past && counts != null) {
            for (Map.Entry<String, Integer> count : counts.entrySet()) {
                if (kept.size() >= MAX_OBJECTIVES) {
                    break;
                }
                if (count.getKey() != null && count.getValue() != null) {
                    kept.put(count.getKey(),
                            Integer.valueOf(Math.max(0, count.getValue().intValue())));
                }
            }
        }
        this.counts = Collections.unmodifiableMap(kept);
    }

    public String getQuestId() {
        return this.questId;
    }

    public String getName() {
        return this.name;
    }

    public boolean isPast() {
        return this.past;
    }

    public boolean isTravelling() {
        return this.travelling;
    }

    public int countOf(String objectiveId) {
        Integer count = objectiveId == null ? null : this.counts.get(objectiveId);
        return count == null ? 0 : count.intValue();
    }

    public Map<String, Integer> getCounts() {
        return this.counts;
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof QuestFellowCount)) {
            return false;
        }
        QuestFellowCount that = (QuestFellowCount) other;
        return this.questId.equals(that.questId) && this.name.equals(that.name)
                && this.past == that.past && this.travelling == that.travelling
                && this.counts.equals(that.counts);
    }

    @Override
    public int hashCode() {
        return (((this.questId.hashCode() * 31 + this.name.hashCode()) * 31
                + (this.past ? 1 : 0)) * 31 + (this.travelling ? 1 : 0)) * 31
                + this.counts.hashCode();
    }
}
