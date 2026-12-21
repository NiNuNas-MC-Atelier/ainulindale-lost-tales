package com.ninuna.losttales.client.window;

import net.minecraft.util.StatCollector;

public enum PageCategory {
    NEW_PAGE("new_page", null, true),
    CHANNELS("channels", null, true),
    CONSOLES("consoles", CHANNELS, true),
    WHISPERS("whispers", CHANNELS, false),
    MAP("map", null, true),
    QUEST_JOURNAL("quest_journal", null, true),
    FELLOWSHIPS("fellowships", null, true),
    PROFILE("profile", null, true),
    SKILLS("skills", PROFILE, true),
    SETTINGS("settings", null, true);

    private final String id;
    private final PageCategory parent;
    private final boolean ownView;

    PageCategory(String id, PageCategory parent, boolean ownView) {
        this.id = id;
        this.parent = parent;
        this.ownView = ownView;
    }

    public String id() {
        return this.id;
    }

    public PageCategory parent() {
        return this.parent;
    }

    public PageCategory home() {
        return this.ownView ? this : this.parent;
    }

    public boolean isView() {
        return this.ownView && this != NEW_PAGE;
    }

    public String title() {
        return StatCollector.translateToLocal(
                "gui.losttales.window.category." + this.id);
    }
}
