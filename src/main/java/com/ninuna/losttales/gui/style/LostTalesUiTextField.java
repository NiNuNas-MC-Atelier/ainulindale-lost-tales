package com.ninuna.losttales.gui.style;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiTextField;

// Vanilla's GuiTextField draws a different shadow and an underscore caret that hangs past the
// field. This uses the mod's ink, shadow and caret, while typing and the clipboard stay vanilla's.
// It scrolls itself instead of reading vanilla's private offset.
public class LostTalesUiTextField extends GuiTextField {

    private final FontRenderer font;
    private int scroll;
    private long caretNanos = System.nanoTime();

    public LostTalesUiTextField(FontRenderer font, int x, int y, int width,
                                int height) {
        super(font, x, y, width, height);
        this.font = font;
        setEnableBackgroundDrawing(false);
        setTextColor(LostTalesUiInk.IVORY);
    }

    @Override
    public void setFocused(boolean focused) {
        if (focused && !isFocused()) {
            this.caretNanos = System.nanoTime();
        }
        super.setFocused(focused);
    }

    @Override
    public void setCursorPosition(int position) {
        super.setCursorPosition(position);
        this.caretNanos = System.nanoTime();
    }

    @Override
    public void setSelectionPos(int position) {
        super.setSelectionPos(position);
        this.caretNanos = System.nanoTime();
    }

    private String hint;

    public void setHint(String hint) {
        this.hint = hint;
    }

    @Override
    public void drawTextBox() {
        drawTextBox(0xFF);
    }

    public void drawTextBox(int alpha) {
        if (!getVisible()) {
            return;
        }
        String text = getText();
        keepCaretInView(text);
        String visible = this.font.trimStringToWidth(
                text.substring(Math.min(this.scroll, text.length())),
                getWidth());
        int left = this.xPosition;
        int top = this.yPosition;

        int caret = Math.max(0,
                Math.min(visible.length(), getCursorPosition() - this.scroll));
        int caretX = left + this.font.getStringWidth(visible.substring(0, caret));
        boolean caretShown = isFocused()
                && LostTalesUiCaret.isLit(this.caretNanos, System.nanoTime());

        int selection = getSelectionEnd() - this.scroll;
        if (selection != caret) {
            int bounded = Math.max(0, Math.min(visible.length(), selection));
            int selectionX = left
                    + this.font.getStringWidth(visible.substring(0, bounded));
            drawSelection(Math.min(caretX, selectionX),
                    Math.max(caretX, selectionX), top, alpha);
        }
        int caretTop = LostTalesUiCaret.topFor(top);
        if (caretShown) {
            LostTalesUiCaret.drawShadow(caretX, caretTop,
                    LostTalesUiCaret.HEIGHT, alpha);
        }
        LostTalesUiInk.beginContent();
        if (visible.length() > 0) {
            drawShadowedText(visible, left, top, LostTalesUiInk.IVORY, alpha);
        } else if (this.hint != null && this.hint.length() > 0) {
            drawShadowedText(this.font.trimStringToWidth(this.hint, getWidth()),
                    left, top, LostTalesColors.rgb(LostTalesColors.TEXT_MUTED),
                    alpha);
        }
        if (caretShown) {
            LostTalesUiCaret.drawBar(caretX, caretTop,
                    LostTalesUiCaret.HEIGHT, alpha);
        }
    }

    // Vanilla's placement reads an offset this field doesn't keep, so it's done against the drawn
    // text.
    @Override
    public void mouseClicked(int mouseX, int mouseY, int button) {
        super.mouseClicked(mouseX, mouseY, button);
        boolean inside = mouseX >= this.xPosition
                && mouseX < this.xPosition + this.width
                && mouseY >= this.yPosition
                && mouseY < this.yPosition + this.height;
        if (!isFocused() || button != 0 || !inside) {
            return;
        }
        String text = getText();
        int from = Math.min(this.scroll, text.length());
        String visible = this.font.trimStringToWidth(text.substring(from),
                getWidth());
        setCursorPosition(from + this.font.trimStringToWidth(visible,
                Math.max(0, mouseX - this.xPosition)).length());
    }

    public void drawShadowedText(final String text, final int x,
                                 final int y, final int rgb,
                                 final int alpha) {
        LostTalesUiFlatLayers.Layers layers = new LostTalesUiFlatLayers.Layers() {
            @Override
            public void draw() {
                int shadow = LostTalesUiInk.shadowAlpha(alpha);
                if (shadow >= LostTalesUiInk.MIN_VISIBLE_ALPHA) {
                    font.drawString(text, x + LostTalesUiInk.SHADOW_OFFSET,
                            y + LostTalesUiInk.SHADOW_OFFSET,
                            LostTalesUiInk.argb(LostTalesUiInk.SHADOW, shadow));
                    LostTalesUiFlatLayers.nextLayer();
                }
                font.drawString(text, x, y, LostTalesUiInk.argb(rgb, alpha));
            }
        };
        if (alpha >= 255 || LostTalesUiFlatLayers.isActive()) {
            layers.draw();
            return;
        }
        LostTalesUiFlatLayers.draw(alpha, x, y,
                x + this.font.getStringWidth(text)
                        + LostTalesUiInk.SHADOW_OFFSET,
                y + this.font.FONT_HEIGHT + LostTalesUiInk.SHADOW_OFFSET,
                layers);
    }

    private void keepCaretInView(String text) {
        int caret = Math.max(0, Math.min(text.length(), getCursorPosition()));
        if (this.scroll > caret) {
            this.scroll = caret;
        }
        if (this.scroll > text.length()) {
            this.scroll = text.length();
        }
        while (this.scroll < caret && this.font.getStringWidth(
                text.substring(this.scroll, caret)) > getWidth()) {
            this.scroll++;
        }
        while (this.scroll > 0 && this.font.getStringWidth(
                text.substring(this.scroll - 1)) <= getWidth()) {
            this.scroll--;
        }
    }

    private void drawSelection(int from, int to, int textTop, int alpha) {
        int top = LostTalesUiCaret.topFor(textTop);
        Gui.drawRect(from, top, to, top + LostTalesUiCaret.HEIGHT,
                LostTalesUiInk.argb(
                        LostTalesColors.rgb(LostTalesColors.PLUM_GRAY),
                        Math.min(alpha, 0xB4)));
        LostTalesUiInk.beginContent();
    }
}
