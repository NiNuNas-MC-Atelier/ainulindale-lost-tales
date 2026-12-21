package com.ninuna.losttales.quest;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public enum LostTalesQuestObjectiveType {
    GATHER("gather"),
    CRAFT("craft"),
    KILL("kill"),
    GOTO("goto"),
    TALK("talk"),
    DELIVER("deliver"),
    UNKNOWN("");

    private static final Map<String, LostTalesQuestObjectiveType> BY_NAME = byName();

    private final String name;

    private LostTalesQuestObjectiveType(String name) {
        this.name = name;
    }

    private static Map<String, LostTalesQuestObjectiveType> byName() {
        Map<String, LostTalesQuestObjectiveType> map =
                new LinkedHashMap<String, LostTalesQuestObjectiveType>();
        for (LostTalesQuestObjectiveType type : values()) {
            if (type.name.length() > 0) {
                map.put(type.name, type);
            }
        }
        return Collections.unmodifiableMap(map);
    }

    public static LostTalesQuestObjectiveType of(String type) {
        if (type == null) {
            return UNKNOWN;
        }
        LostTalesQuestObjectiveType known =
                BY_NAME.get(type.trim());
        return known == null ? UNKNOWN : known;
    }

    public static LostTalesQuestObjectiveType of(
            LostTalesQuestObjectiveDefinition objective) {
        return objective == null ? UNKNOWN : of(objective.getType());
    }

    public boolean is(LostTalesQuestObjectiveDefinition objective) {
        return of(objective) == this;
    }

    public String canonicalName() {
        return this.name;
    }

    public boolean isNpcVisit() {
        return this == TALK || this == DELIVER;
    }

    public boolean countsToOne() {
        return this == GOTO || this == TALK;
    }
}
