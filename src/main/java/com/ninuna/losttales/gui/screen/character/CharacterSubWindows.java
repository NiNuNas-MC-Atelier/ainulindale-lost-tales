package com.ninuna.losttales.gui.screen.character;

import com.ninuna.losttales.client.window.SubWindowKind;

public final class CharacterSubWindows {
    public static final SubWindowKind LORE = kind("lore");
    public static final SubWindowKind PROFILE_EDIT = kind("profile_edit");

    private CharacterSubWindows() {}

    private static SubWindowKind kind(String id) {
        return SubWindowKind.register(id, "gui.losttales.character.sub." + id);
    }

    public static void install() {
    }
}
