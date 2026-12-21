package com.ninuna.losttales.gui.screen.character.creator;

import com.ninuna.losttales.client.window.MenuWindow;
import org.lwjgl.input.Keyboard;

public final class CreatorToggle extends CreatorControl {

    public interface BooleanValue {
        boolean get();
        void set(boolean value);
    }

    private final String label;
    private final String onLabel;
    private final String offLabel;
    private final BooleanValue value;

    public CreatorToggle(CreatorContext context, String label,
                         String onLabel, String offLabel, BooleanValue value) {
        super(context);
        this.label = label;
        this.onLabel = onLabel;
        this.offLabel = offLabel;
        this.value = value;
    }

    @Override
    public int height() {
        return CreatorRows.height();
    }

    @Override
    public boolean canFocus() {
        return true;
    }

    @Override
    public void draw(int mouseX, int mouseY) {
        boolean hovered = contains(mouseX, mouseY);
        if (hovered || isFocused()) {
            CreatorRows.light(this.context, this.y, this.y + height());
        }
        String state = this.value.get() ? this.onLabel : this.offLabel;
        int stateLeft = CreatorRows.drawValue(this.context, state, this.x,
                this.x + this.width, this.y, hovered);
        CreatorRows.drawLabel(this.context, this.label, this.x, this.y,
                stateLeft - MenuWindow.VALUE_GAP, this, this.label, hovered);
    }

    @Override
    public boolean mouseClicked(int mouseX, int mouseY, int button) {
        if (button != 0 || !contains(mouseX, mouseY)) {
            return false;
        }
        this.value.set(!this.value.get());
        return true;
    }

    @Override
    public boolean isPointerOverAction(int mouseX, int mouseY) {
        return contains(mouseX, mouseY);
    }

    @Override
    public boolean keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_SPACE
                || keyCode == Keyboard.KEY_LEFT || keyCode == Keyboard.KEY_RIGHT) {
            this.value.set(!this.value.get());
            return true;
        }
        return false;
    }
}
