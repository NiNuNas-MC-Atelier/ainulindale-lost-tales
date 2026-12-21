package com.ninuna.losttales.gui.screen.character.creator;

// One row of a form, or a few rows together. Placed again every frame since the form scrolls.
// Every answer is whether it took the input, so the screen can fall back to its own handling.
public abstract class CreatorControl {

    protected final CreatorContext context;
    protected int x;
    protected int y;
    protected int width;
    private boolean focused;

    protected CreatorControl(CreatorContext context) {
        this.context = context;
    }

    public final void place(int x, int y, int width) {
        this.x = x;
        this.y = y;
        this.width = width;
    }

    public final int getY() { return this.y; }

    public abstract int height();

    public abstract void draw(int mouseX, int mouseY);

    public boolean mouseClicked(int mouseX, int mouseY, int button) {
        return false;
    }

    // Taking focus or placing a text cursor doesn't count.
    public boolean isPointerOverAction(int mouseX, int mouseY) {
        return false;
    }

    public void mouseDragged(int mouseX, int mouseY) {}

    public void mouseReleased() {}

    public boolean mouseWheel(int notches) {
        return false;
    }

    public boolean keyTyped(char typedChar, int keyCode) {
        return false;
    }

    public boolean canFocus() {
        return false;
    }

    public boolean isFocused() {
        return this.focused;
    }

    public boolean holdsKeys() {
        return false;
    }

    public void setFocused(boolean focused) {
        this.focused = focused && canFocus();
    }

    public void tick() {}

    public boolean contains(int mouseX, int mouseY) {
        return within(mouseX, mouseY, this.x, this.y, this.width, height());
    }

    protected static boolean within(int mouseX, int mouseY, int x, int y,
                                    int width, int height) {
        return mouseX >= x && mouseX < x + width
                && mouseY >= y && mouseY < y + height;
    }
}
