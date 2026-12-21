package com.ninuna.losttales.progression.deed;

// A bundled deed uses its LOTR achievement's lang lines (lotr.achievement.lt_troll_slayer.title,
// .desc) and title (lotr.title.lt_troll_slayer). A server's own deed writes its words in its file.
public final class DeedWords {
    public static final String NAME_PREFIX = "lt_";

    private DeedWords() {}

    public static String achievementName(String deedId) {
        int colon = deedId.indexOf(':');
        return NAME_PREFIX + (colon >= 0 ? deedId.substring(colon + 1) : deedId).replace('.', '_');
    }

    public static String nameKey(String deedId) {
        return "lotr.achievement." + achievementName(deedId) + ".title";
    }

    public static String descriptionKey(String deedId) {
        return "lotr.achievement." + achievementName(deedId) + ".desc";
    }

    public static String titleKey(String deedId) {
        return "lotr.title." + achievementName(deedId);
    }

    public static String categoryKey(DeedCategory category) {
        return "lotr.achievement.category." + category.lotrName();
    }
}
