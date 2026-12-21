package com.ninuna.losttales.gui.screen.character.creator;

import net.minecraft.client.resources.I18n;

public abstract class PlainChoice implements CreatorChoice {

    @Override
    public boolean isFixed() {
        return false;
    }

    @Override
    public String fixedLabel() {
        return "";
    }

    @Override
    public String emptyLabel() {
        return I18n.format("gui.losttales.character.no_options");
    }
}
