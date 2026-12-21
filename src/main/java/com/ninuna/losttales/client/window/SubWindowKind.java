package com.ninuna.losttales.client.window;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.util.StatCollector;

// Every system registers its kinds before the layout file is read, since the file remembers each
// kind's place by id.
public final class SubWindowKind {
    private static final Map<String, SubWindowKind> KINDS =
            new LinkedHashMap<String, SubWindowKind>();

    public static final SubWindowKind TAB = register("tab",
            "gui.losttales.window.sub.tab");
    public static final SubWindowKind OVERFLOW = register("overflow",
            "gui.losttales.window.sub.overflow");
    public static final SubWindowKind PICK = register("pick",
            "gui.losttales.window.sub.pick");
    public static final SubWindowKind SPLIT = register("split",
            "gui.losttales.window.sub.split");
    public static final SubWindowKind WINDOW = register("window",
            "gui.losttales.window.sub.window");
    public static final SubWindowKind PALETTE = register("palette",
            "gui.losttales.window.sub.palette");
    public static final SubWindowKind CATEGORY = register("category",
            "gui.losttales.window.sub.category");
    public static final SubWindowKind CATEGORY_PICK = register("category_pick",
            "gui.losttales.window.sub.category_pick");
    public static final SubWindowKind TAB_SEARCH = register("tab_search",
            "gui.losttales.window.sub.tab_search");
    public static final SubWindowKind SWITCHER = register("switcher",
            "gui.losttales.window.sub.switcher");
    public static final SubWindowKind SETTINGS = register("settings",
            "gui.losttales.window.sub.settings");
    public static final SubWindowKind SETTING_WORDS = register(
            "setting_words", "gui.losttales.window.sub.setting_words");
    public static final SubWindowKind SETTING_VALUE = register(
            "setting_value", "gui.losttales.window.sub.setting_value");
    public static final SubWindowKind QUESTION = register("question",
            "gui.losttales.window.sub.question");
    public static final SubWindowKind HELP = register("help",
            "gui.losttales.window.sub.help");

    public final String id;
    private final String titleKey;

    private SubWindowKind(String id, String titleKey) {
        this.id = id;
        this.titleKey = titleKey;
    }

    public static synchronized SubWindowKind register(String id,
                                                      String titleKey) {
        String key = normalise(id);
        SubWindowKind kind = KINDS.get(key);
        if (kind == null) {
            kind = new SubWindowKind(key, titleKey);
            KINDS.put(key, kind);
        }
        return kind;
    }

    public String title() {
        return StatCollector.translateToLocal(this.titleKey);
    }

    static synchronized SubWindowKind fromId(String id) {
        return KINDS.get(normalise(id));
    }

    static synchronized List<SubWindowKind> all() {
        return new ArrayList<SubWindowKind>(KINDS.values());
    }

    private static String normalise(String id) {
        return id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
    }

    @Override
    public String toString() {
        return this.id;
    }
}
