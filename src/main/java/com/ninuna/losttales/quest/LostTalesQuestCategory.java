package com.ninuna.losttales.quest;

import java.util.Locale;

public final class LostTalesQuestCategory {
    public static final String TUTORIALS = "tutorials";
    public static final String PATHS = "paths";
    public static final String MISSIVES = "missives";
    public static final String FACTIONS = "factions";
    public static final String REGIONAL = "regional";
    public static final String MAIN_STORY = "main_story";
    public static final String WORLD = "world";
    public static final String MISC = "misc";
    public static final String RUMOURS = "rumours";

    public static final String KEY_PREFIX = "gui.losttales.quest.category.";

    private LostTalesQuestCategory() {}

    public static String of(LostTalesQuestDefinition quest) {
        if (quest == null) {
            return MISC;
        }
        if (quest.isWorldQuest()) {
            return WORLD;
        }
        String id = quest.getId() == null ? "" : quest.getId();
        int colon = id.indexOf(':');
        String path = (colon >= 0 ? id.substring(colon + 1) : id)
                .toLowerCase(Locale.ROOT);
        if (path.startsWith("tutorial/")) {
            return TUTORIALS;
        }
        if (path.startsWith("path/")) {
            return PATHS;
        }
        if (path.startsWith("missive/")) {
            return MISSIVES;
        }
        if (path.startsWith("faction/")) {
            return FACTIONS;
        }
        if (path.startsWith("regional/")) {
            return REGIONAL;
        }
        if (path.startsWith("story/")) {
            return MAIN_STORY;
        }
        return MISC;
    }

    public static String key(String category) {
        String word = category == null ? ""
                : category.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        return KEY_PREFIX + (word.length() == 0 ? MISC : word);
    }
}
