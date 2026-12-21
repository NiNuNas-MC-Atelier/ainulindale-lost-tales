package com.ninuna.losttales.gui.screen.character;

import com.ninuna.losttales.client.camera.StageShot;

public enum EditorSection {
    RACE("race", StageShot.UPPER_FRONT),
    BODY("body", StageShot.FULL_FRONT),
    SKIN("skin", StageShot.FULL_FRONT),
    IDENTITY("identity", StageShot.UPPER_FRONT),
    ORIGIN("origin", StageShot.UPPER_FRONT),
    CAPES("capes", StageShot.FULL_BACK);

    private static final String KEY_PREFIX =
            "gui.losttales.character.creator.category.";

    private final String id;
    private final StageShot shot;

    EditorSection(String id, StageShot shot) {
        this.id = id;
        this.shot = shot;
    }

    public String id() {
        return this.id;
    }

    public String getLabelKey() {
        return KEY_PREFIX + this.id;
    }

    public StageShot getShot() {
        return this.shot;
    }

    public static EditorSection byId(String id) {
        for (EditorSection section : values()) {
            if (section.id.equals(id)) {
                return section;
            }
        }
        return null;
    }
}
