package com.ninuna.losttales.gui.screen.character.creator;

public interface CreatorChoice {

    int count();

    int index();

    String id(int index);

    String label(int index);

    void choose(int index);

    boolean isFixed();

    String fixedLabel();

    String emptyLabel();
}
