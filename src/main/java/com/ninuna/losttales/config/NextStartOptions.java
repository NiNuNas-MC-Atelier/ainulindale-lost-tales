package com.ninuna.losttales.config;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

public final class NextStartOptions {

    private static final Set<String> KEYS = Collections.unmodifiableSet(
            new LinkedHashSet<String>(Arrays.asList(
                    LostTalesConfig.CATEGORY_WAYSTONES + ".enableWaystoneRecipe",
                    LostTalesConfig.CATEGORY_WAYSTONES + ".waystoneRecipeCornerIngredient",
                    LostTalesConfig.CATEGORY_WAYSTONES + ".waystoneRecipeEdgeIngredient",
                    LostTalesConfig.CATEGORY_WAYSTONES + ".waystoneRecipeCenterIngredient",
                    LostTalesConfig.CATEGORY_MISSIVES + ".enableMissiveBoardRecipe",
                    LostTalesConfig.CATEGORY_MISSIVES + ".missiveBoardRecipeCornerIngredient",
                    LostTalesConfig.CATEGORY_MISSIVES + ".missiveBoardRecipeEdgeIngredient",
                    LostTalesConfig.CATEGORY_MISSIVES + ".missiveBoardRecipeCenterIngredient",
                    LostTalesConfig.CATEGORY_MISSIVES + ".bundledMissiveTemplates",
                    LostTalesConfig.CATEGORY_CHAT + ".historyPersisted",
                    LostTalesConfig.CATEGORY_CHAT + ".auditLog")));
    private static final Set<String> LOWER = lowerCase(KEYS);

    private NextStartOptions() {}

    public static Set<String> keys() {
        return KEYS;
    }

    public static boolean waitsForNextStart(String category, String key) {
        return category != null && key != null && waitsForNextStart(category + "." + key);
    }

    public static boolean waitsForNextStart(String qualifiedName) {
        return qualifiedName != null
                && LOWER.contains(qualifiedName.trim().toLowerCase(Locale.ROOT));
    }

    private static Set<String> lowerCase(Set<String> names) {
        Set<String> lower = new LinkedHashSet<String>();
        for (String name : names) {
            lower.add(name.toLowerCase(Locale.ROOT));
        }
        return Collections.unmodifiableSet(lower);
    }
}
