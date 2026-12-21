package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.keybinding.LostTalesKeyBindings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.StatCollector;

public final class View {
    static final String CUSTOM_PREFIX = "v";
    public static final int MAX_NAME_LENGTH = 24;

    private final String id;
    private final PageCategory category;
    private String name = "";

    View(String id, PageCategory category) {
        this.id = id;
        this.category = category;
    }

    public String id() {
        return this.id;
    }

    public PageCategory category() {
        return this.category;
    }

    public boolean isCustom() {
        return this.category == null;
    }

    public int number() {
        return isCustom() ? Integer.parseInt(this.id.substring(
                CUSTOM_PREFIX.length())) : 0;
    }

    public String title() {
        if (this.category != null) {
            return this.category.title();
        }
        return this.name.length() > 0 ? this.name : ownTitle();
    }

    public String ownTitle() {
        return StatCollector.translateToLocalFormatted(
                "gui.losttales.window.views.made", Integer.valueOf(number()));
    }

    String name() {
        return this.name;
    }

    void setName(String name) {
        this.name = name == null ? "" : name;
    }

    public int key() {
        KeyBinding binding = isCustom()
                ? LostTalesKeyBindings.getViewKeyBinding(number())
                : bindingOf(this.category);
        return binding == null ? 0 : binding.getKeyCode();
    }

    private static KeyBinding bindingOf(PageCategory category) {
        Minecraft minecraft = Minecraft.getMinecraft();
        switch (category) {
            case CHANNELS:
                return minecraft == null ? null : minecraft.gameSettings.keyBindChat;
            case CONSOLES:
                return minecraft == null ? null : minecraft.gameSettings.keyBindCommand;
            case MAP:
                return LostTalesKeyBindings.getMapKeyBinding();
            case QUEST_JOURNAL:
                return LostTalesKeyBindings.getQuestJournalKeyBinding();
            case FELLOWSHIPS:
                return LostTalesKeyBindings.getFellowshipKeyBinding();
            case PROFILE:
                return LostTalesKeyBindings.getCharactersKeyBinding();
            case SKILLS:
                return LostTalesKeyBindings.getSkillsKeyBinding();
            default:
                return null;
        }
    }

    @Override
    public String toString() {
        return this.id;
    }
}
