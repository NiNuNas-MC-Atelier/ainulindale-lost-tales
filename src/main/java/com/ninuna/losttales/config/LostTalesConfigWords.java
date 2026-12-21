package com.ninuna.losttales.config;

import com.ninuna.losttales.util.LostTalesLangFile;
import com.ninuna.losttales.util.LostTalesLog;
import java.util.Locale;
import java.util.Map;
import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

// Option words live in the lang file, the name at losttales.config.<category>.<key> and the tip at
// the same key plus .tooltip. The config file comments are the English tips, so the code holds no
// option text.
public final class LostTalesConfigWords {
    // Empty, since an option's words are its lang lines. #apply puts the English tip in its place.
    public static final String TIP = "";

    private static final String PREFIX = "losttales.config.";
    private static final String TOOLTIP = ".tooltip";

    private static boolean missingLogged;

    private LostTalesConfigWords() {}

    public static String nameKey(String category, String key) {
        return PREFIX + category + "." + key;
    }

    public static String tipKey(String category, String key) {
        return nameKey(category, key) + TOOLTIP;
    }

    public static String wordKey(String category, String key, String word) {
        return nameKey(category, key) + "."
                + (word == null ? "" : word.toLowerCase(Locale.ROOT));
    }

    public static boolean hasEnglish(String langKey) {
        return LostTalesLangFile.english().containsKey(langKey);
    }

    public static String english(String langKey) {
        Map<String, String> lines = LostTalesLangFile.english();
        String line = lines.get(langKey);
        if (line != null) {
            return line;
        }
        logMissing(langKey, lines.isEmpty());
        return langKey;
    }

    private static synchronized void logMissing(String langKey, boolean noFile) {
        if (missingLogged || noFile) {
            return;
        }
        missingLogged = true;
        LostTalesLog.warning("The English lang file has no line %s, so the config files show"
                + " the key instead. Other missing lines are not logged.", langKey);
    }

    // The comment is the English tip plus what Forge wrote there, its range and default.
    public static void apply(Configuration definitions) {
        if (definitions == null) {
            return;
        }
        for (String name : definitions.getCategoryNames()) {
            ConfigCategory category = definitions.getCategory(name);
            for (Map.Entry<String, Property> entry : category.getValues().entrySet()) {
                Property property = entry.getValue();
                property.setLanguageKey(nameKey(name, entry.getKey()));
                String forge = property.comment == null ? "" : property.comment;
                property.comment = english(tipKey(name, entry.getKey())) + forge;
            }
        }
    }
}
