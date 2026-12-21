package com.ninuna.losttales.client.gui;

import com.ninuna.losttales.gui.style.LostTalesButtonStyle;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiButton;
import com.ninuna.losttales.gui.style.LostTalesUiButtonMotion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;

public class LostTalesButton extends GuiButton {
    private boolean selected;
    private final LostTalesUiButtonMotion motion =
            new LostTalesUiButtonMotion(
                    LostTalesUiButtonMotion.Character.LIFT);

    public LostTalesButton(int id, int x, int y, int width, int height,
                          String label) {
        super(id, x, y, width, height, label);
        if (width < LostTalesButtonStyle.MIN_SIZE
                || height < LostTalesButtonStyle.MIN_SIZE) {
            throw new IllegalArgumentException("Button dimensions must be at least "
                    + LostTalesButtonStyle.MIN_SIZE);
        }
    }

    @Override
    public void drawButton(Minecraft minecraft, int mouseX, int mouseY) {
        if (!this.visible) {
            this.field_146123_n = false;
            return;
        }
        this.field_146123_n = mouseX >= this.xPosition
                && mouseY >= this.yPosition
                && mouseX < this.xPosition + this.width
                && mouseY < this.yPosition + this.height;
        boolean highlighted = this.enabled
                && (this.field_146123_n || this.selected);
        boolean answers = this.enabled && this.field_146123_n;
        this.motion.advance(System.nanoTime(), highlighted,
                answers || this.selected,
                answers && org.lwjgl.input.Mouse.isButtonDown(0));
        LostTalesButtonStyle.drawFrame(minecraft, this.xPosition, this.yPosition,
                this.width, this.height, highlighted);
        this.mouseDragged(minecraft, mouseX, mouseY);
        LostTalesUiButton.beginPose(this.motion, this.xPosition,
                this.yPosition, this.width, this.height);
        try {
            drawContents(minecraft, mouseX, mouseY, highlighted);
        } finally {
            LostTalesUiButton.endPose();
        }
    }

    protected void drawContents(Minecraft minecraft, int mouseX, int mouseY,
                                boolean highlighted) {
        int color = !this.enabled ? LostTalesColors.TEXT_DIM
                : highlighted ? LostTalesColors.IVORY : LostTalesColors.ROSE_BEIGE;
        if (this.packedFGColour != 0) {
            color = this.packedFGColour;
        }
        FontRenderer font = minecraft.fontRenderer;
        int x = this.xPosition + this.width / 2
                - font.getStringWidth(this.displayString) / 2;
        // GuiButton centres the 8px glyph area. FONT_HEIGHT includes the line gap and would put it
        // a pixel too high.
        int y = this.yPosition + (this.height - 8) / 2;
        // Separate passes keep the palette shadow. Vanilla's drawStringWithShadow would darken the
        // text colour.
        LostTalesUiInk.beginContent();
        font.drawString(this.displayString, x + 1, y + 1,
                LostTalesColors.BLACK_SHADOW);
        LostTalesUiInk.beginContent();
        font.drawString(this.displayString, x, y, color);
    }
}
