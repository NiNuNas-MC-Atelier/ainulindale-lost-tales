package com.ninuna.losttales.gui.screen.character.creator;

import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiCaret;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiTextField;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;

public final class CreatorSlider extends CreatorControl {

    public interface IntValue {
        int get();
        void set(int value);
        int typedMax();
    }

    private static final int THUMB_WIDTH = 3;
    private static final int KNEE_REACH = 1;

    private final String label;
    private final IntValue value;
    private final LostTalesUiTextField typing;
    private boolean dragging;
    private boolean typingOpen;

    public CreatorSlider(CreatorContext context, String label,
                         IntValue value) {
        super(context);
        this.label = label;
        this.value = value;
        this.typing = new LostTalesUiTextField(context.getFont(), 0, 0, 10,
                CreatorRows.FIELD_LINE);
        this.typing.setMaxStringLength(6);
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
    public boolean holdsKeys() {
        return isFocused() && this.typingOpen;
    }

    @Override
    public void setFocused(boolean focused) {
        super.setFocused(focused);
        if (!focused) {
            closeTyping(true);
        }
    }

    @Override
    public void tick() {
        this.typing.updateCursorCounter();
    }

    private int readoutX() {
        return this.x + this.width - readoutWidth();
    }

    private int readoutWidth() {
        return this.context.getFont().getStringWidth(String.valueOf(
                Math.max(this.value.typedMax(), Math.max(1, this.value.get()))))
                + LostTalesUiCaret.WIDTH;
    }

    private int trackLeft() {
        return trackRoomStart() + THUMB_WIDTH / 2;
    }

    private int trackRight() {
        return trackRoomEnd() - THUMB_WIDTH / 2 - 1;
    }

    private int trackRoomStart() {
        return Math.min(this.x + this.width, this.x
                + this.context.getFont().getStringWidth(this.label)
                + MenuWindow.VALUE_GAP);
    }

    private int trackRoomEnd() {
        return readoutX() - MenuWindow.VALUE_GAP;
    }

    @Override
    public void draw(int mouseX, int mouseY) {
        FontRenderer font = this.context.getFont();
        int alpha = this.context.alpha();
        if (contains(mouseX, mouseY) || isFocused() || this.dragging) {
            CreatorRows.light(this.context, this.y, this.y + height());
        }
        CreatorRows.drawLabel(this.context, this.label, this.x, this.y,
                this.x + this.width, this, this.label,
                contains(mouseX, mouseY));
        int textTop = CreatorRows.textTop(this.y);
        int left = trackLeft();
        int right = trackRight();
        if (right > left) {
            int lineY = textTop + LostTalesUiInk.CAP_HEIGHT / 2;
            int thumbX = left + Math.round((right - left)
                    * AgeSliderScale.positionOf(AgeSliderScale.clamp(
                            this.value.get())));
            LostTalesUiInk.fillRect(thumbX, lineY, right + 1, lineY + 1,
                    LostTalesUiInk.argb(WindowStyle.asideRgb(), alpha));
            LostTalesUiInk.fillRect(left, lineY, thumbX, lineY + 1,
                    LostTalesUiInk.argb(LostTalesColors.rgb(
                            LostTalesColors.HONEY), alpha));
            int kneeX = left + Math.round((right - left)
                    * AgeSliderScale.KNEE_POSITION);
            LostTalesUiInk.fillRect(kneeX, lineY - KNEE_REACH, kneeX + 1,
                    lineY + 1 + KNEE_REACH, LostTalesUiInk.argb(
                            LostTalesColors.rgb(LostTalesColors.SAND), alpha));
            int thumbLeft = thumbX - THUMB_WIDTH / 2;
            LostTalesUiInk.fillRect(thumbLeft, textTop,
                    thumbLeft + THUMB_WIDTH,
                    textTop + LostTalesUiInk.CAP_HEIGHT,
                    LostTalesUiInk.argb(LostTalesUiInk.IVORY, alpha));
        }
        if (this.typingOpen) {
            CreatorRows.placeField(this.typing, font, readoutX(),
                    this.x + this.width, this.y);
            this.typing.drawTextBox(alpha);
        } else {
            CreatorRows.drawValue(this.context,
                    String.valueOf(Math.max(1, this.value.get())), readoutX(),
                    this.x + this.width, this.y,
                    isOverReadout(mouseX, mouseY));
        }
    }

    @Override
    public boolean mouseClicked(int mouseX, int mouseY, int button) {
        if (button != 0 || !contains(mouseX, mouseY)) {
            return false;
        }
        if (isOverReadout(mouseX, mouseY)) {
            openTyping();
            return true;
        }
        closeTyping(true);
        if (isOverTrack(mouseX, mouseY)) {
            this.dragging = true;
            setFromPointer(mouseX);
        }
        return true;
    }

    private boolean isOverReadout(int mouseX, int mouseY) {
        return within(mouseX, mouseY, readoutX(), this.y, readoutWidth(),
                height());
    }

    private boolean isOverTrack(int mouseX, int mouseY) {
        return contains(mouseX, mouseY) && mouseX >= trackRoomStart()
                && mouseX < trackRoomEnd();
    }

    @Override
    public boolean isPointerOverAction(int mouseX, int mouseY) {
        return isOverTrack(mouseX, mouseY);
    }

    @Override
    public void mouseDragged(int mouseX, int mouseY) {
        if (this.dragging) {
            setFromPointer(mouseX);
        }
    }

    @Override
    public void mouseReleased() {
        this.dragging = false;
    }

    @Override
    public boolean mouseWheel(int notches) {
        if (notches == 0) {
            return false;
        }
        closeTyping(true);
        nudge(notches > 0 ? 1 : -1);
        return true;
    }

    @Override
    public boolean keyTyped(char typedChar, int keyCode) {
        if (this.typingOpen) {
            if (keyCode == Keyboard.KEY_RETURN
                    || keyCode == Keyboard.KEY_NUMPADENTER
                    || keyCode == Keyboard.KEY_ESCAPE) {
                closeTyping(keyCode != Keyboard.KEY_ESCAPE);
                return true;
            }
            if (keyCode == Keyboard.KEY_TAB) {
                closeTyping(true);
                return false;
            }
            if (Character.isDigit(typedChar) || keyCode == Keyboard.KEY_BACK
                    || keyCode == Keyboard.KEY_DELETE
                    || keyCode == Keyboard.KEY_LEFT
                    || keyCode == Keyboard.KEY_RIGHT
                    || keyCode == Keyboard.KEY_HOME
                    || keyCode == Keyboard.KEY_END) {
                this.typing.textboxKeyTyped(typedChar, keyCode);
            }
            return true;
        }
        if (keyCode == Keyboard.KEY_LEFT) {
            nudge(-1);
            return true;
        }
        if (keyCode == Keyboard.KEY_RIGHT) {
            nudge(1);
            return true;
        }
        if (Character.isDigit(typedChar)) {
            openTyping();
            this.typing.setText(String.valueOf(typedChar));
            this.typing.setCursorPositionEnd();
            return true;
        }
        return false;
    }

    private void nudge(int direction) {
        this.value.set(AgeSliderScale.nudge(this.value.get(), direction,
                GuiScreen.isShiftKeyDown()));
    }

    private void setFromPointer(int mouseX) {
        int left = trackLeft();
        int right = trackRight();
        if (right <= left) {
            return;
        }
        float position = (mouseX - left) / (float)(right - left);
        this.value.set(AgeSliderScale.ageAt(position));
    }

    private void openTyping() {
        if (this.typingOpen) {
            return;
        }
        this.typingOpen = true;
        this.typing.setText(String.valueOf(Math.max(1, this.value.get())));
        this.typing.setFocused(true);
        this.typing.setCursorPositionEnd();
    }

    private void closeTyping(boolean keep) {
        if (!this.typingOpen) {
            return;
        }
        this.typingOpen = false;
        this.typing.setFocused(false);
        if (!keep) {
            return;
        }
        String text = this.typing.getText().trim();
        if (text.length() == 0) {
            return;
        }
        try {
            long typed = Long.parseLong(text);
            int max = Math.max(AgeSliderScale.MIN, this.value.typedMax());
            this.value.set((int)Math.max(AgeSliderScale.MIN,
                    Math.min(max, typed)));
        } catch (NumberFormatException notANumber) {
            // The field only takes digits. A value too long for a long isn't kept.
        }
    }
}
