package com.ninuna.losttales.gui.screen.character.creator;

import com.ninuna.losttales.client.window.WindowStyle;

import java.util.List;

public final class CreatorNote extends CreatorControl {

    private final String text;

    public CreatorNote(CreatorContext context, String text) {
        super(context);
        this.text = text == null ? "" : text;
    }

    private List<String> lines;
    private int linesWidth = -1;

    @SuppressWarnings("unchecked")
    private List<String> lines() {
        int width = Math.max(20, this.width);
        if (this.lines == null || this.linesWidth != width) {
            this.lines = this.context.getFont().listFormattedStringToWidth(
                    this.text, width);
            this.linesWidth = width;
        }
        return this.lines;
    }

    @Override
    public int height() {
        return CreatorRows.noteHeight(lines().size());
    }

    @Override
    public void draw(int mouseX, int mouseY) {
        CreatorRows.drawNote(this.context, lines(), this.x, this.y,
                WindowStyle.asideRgb());
    }
}
