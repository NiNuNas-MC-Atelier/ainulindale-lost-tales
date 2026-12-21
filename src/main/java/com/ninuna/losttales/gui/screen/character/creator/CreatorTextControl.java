package com.ninuna.losttales.gui.screen.character.creator;

import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiTextField;
import net.minecraft.client.gui.FontRenderer;
import org.lwjgl.input.Keyboard;

public final class CreatorTextControl extends CreatorControl {

    private final String label;
    private final LostTalesUiTextField field;
    private final int maxLength;
    private final boolean showCounter;

    public CreatorTextControl(CreatorContext context, String label,
                              String text, int maxLength, boolean showCounter) {
        super(context);
        this.label = label;
        this.maxLength = maxLength;
        this.showCounter = showCounter;
        this.field = new LostTalesUiTextField(context.getFont(), 0, 0, 10,
                CreatorRows.FIELD_LINE);
        this.field.setCanLoseFocus(false);
        this.field.setFocused(false);
        this.field.setMaxStringLength(maxLength);
        this.field.setText(text == null ? "" : text);
    }

    public String getText() {
        return this.field.getText();
    }

    public void setHint(String hint) {
        this.field.setHint(hint);
    }

    @Override
    public int height() {
        return CreatorRows.fieldHeight();
    }

    @Override
    public boolean canFocus() {
        return true;
    }

    @Override
    public boolean holdsKeys() {
        return isFocused();
    }

    @Override
    public void setFocused(boolean focused) {
        super.setFocused(focused);
        this.field.setFocused(focused);
        if (focused) {
            this.field.setCursorPositionEnd();
        }
    }

    @Override
    public void tick() {
        this.field.updateCursorCounter();
    }

    private String counter() {
        return this.field.getText().length() + "/" + this.maxLength;
    }

    private boolean showsCount() {
        return this.showCounter && this.maxLength > 0 && isFocused();
    }

    private int fieldLeft() {
        FontRenderer font = this.context.getFont();
        int left = this.x + font.getStringWidth(this.label);
        if (showsCount()) {
            left += font.getStringWidth(" " + counter());
        }
        return Math.min(this.x + this.width, left + MenuWindow.VALUE_GAP);
    }

    @Override
    public void draw(int mouseX, int mouseY) {
        FontRenderer font = this.context.getFont();
        int rowBottom = this.y + CreatorRows.height();
        int right = this.x + this.width;
        if (contains(mouseX, mouseY)) {
            CreatorRows.light(this.context, this.y, rowBottom);
        }
        CreatorRows.drawLabel(this.context, this.label, this.x, this.y, right,
                this, this.label, contains(mouseX, mouseY));
        if (showsCount()) {
            int countX = this.x + font.getStringWidth(this.label + " ");
            LostTalesUiInk.drawText(font, counter(), countX,
                    CreatorRows.textTop(this.y), WindowStyle.asideRgb(),
                    this.context.alpha());
        }
        CreatorRows.placeField(this.field, font, fieldLeft(), right, this.y);
        this.field.drawTextBox(this.context.alpha());
        CreatorRows.drawHairline(this.context, this.x, right, rowBottom);
    }

    @Override
    public boolean mouseClicked(int mouseX, int mouseY, int button) {
        if (!contains(mouseX, mouseY)) {
            return false;
        }
        this.field.setFocused(true);
        if (mouseX >= this.field.xPosition) {
            this.field.mouseClicked(mouseX, Math.max(this.field.yPosition,
                    Math.min(mouseY, this.field.yPosition
                            + this.field.height - 1)), button);
        }
        return true;
    }

    @Override
    public boolean keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER
                || keyCode == Keyboard.KEY_TAB || keyCode == Keyboard.KEY_ESCAPE) {
            return false;
        }
        return this.field.textboxKeyTyped(typedChar, keyCode)
                || typedChar >= ' ';
    }
}
