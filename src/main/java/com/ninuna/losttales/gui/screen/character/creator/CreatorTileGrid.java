package com.ninuna.losttales.gui.screen.character.creator;

import com.ninuna.losttales.client.render.player.LostTalesCharacterHeadIconRenderer;
import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.client.window.WindowLists;
import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import net.minecraft.client.gui.FontRenderer;
import org.lwjgl.input.Keyboard;

// Heads, since a head is what tells skins apart at this size and the head renderer draws one from a
// skin id alone.
public final class CreatorTileGrid extends CreatorControl {

    private static final int TILE = 26;
    private static final int TILE_GAP = 4;
    public static final int ROW_PITCH = TILE + TILE_GAP;
    private static final int HEAD_INSET = 3;

    private final String label;
    private final CreatorChoice choice;

    public CreatorTileGrid(CreatorContext context, String label,
                           CreatorChoice choice) {
        super(context);
        this.label = label;
        this.choice = choice;
    }

    @Override
    public boolean canFocus() {
        return true;
    }

    private int columns() {
        return Math.max(1, (this.width + TILE_GAP) / (TILE + TILE_GAP));
    }

    private int rows() {
        int count = this.choice.count();
        return count == 0 ? 0 : (count + columns() - 1) / columns();
    }

    public static int rowsHeight(int rows) {
        return rows * ROW_PITCH - TILE_GAP;
    }

    @Override
    public int height() {
        int rows = rows();
        return titleHeight() + (rows == 0 ? CreatorRows.height()
                : rowsHeight(rows));
    }

    private int titleHeight() {
        if (this.label == null) {
            return 0;
        }
        return CreatorRows.height() + MenuWindow.PADDING_Y;
    }

    private int gridTop() {
        return this.y + titleHeight();
    }

    private int tileX(int index) {
        return this.x + (index % columns()) * (TILE + TILE_GAP);
    }

    private int tileY(int index) {
        return gridTop() + (index / columns()) * (TILE + TILE_GAP);
    }

    private String title() {
        int count = this.choice.count();
        int selected = this.choice.index();
        return count > 0 && selected >= 0 && selected < count
                ? this.label + ": " + this.choice.label(selected) : this.label;
    }

    @Override
    public void draw(int mouseX, int mouseY) {
        FontRenderer font = this.context.getFont();
        int alpha = this.context.alpha();
        int count = this.choice.count();
        if (this.label != null) {
            WindowLists.drawHeading(font, title(), this.x, this.x,
                    this.x + this.width, this.y, CreatorRows.height(), false,
                    alpha);
        }
        if (count == 0) {
            CreatorRows.drawLine(this.context, this.choice.emptyLabel(),
                    this.x, gridTop(), this.x + this.width,
                    WindowStyle.asideRgb());
            return;
        }
        int selected = this.choice.index();
        int hovered = tileAt(mouseX, mouseY);
        for (int index = 0; index < count; index++) {
            int tileX = tileX(index);
            int tileY = tileY(index);
            if (index == selected || index == hovered) {
                CreatorRows.light(this.context, tileX, tileY, tileX + TILE,
                        tileY + TILE);
            }
            LostTalesUiInk.beginContent();
            LostTalesCharacterHeadIconRenderer.drawSnapshotHead(
                    this.context.getMinecraft(), this.context.getAccountId(),
                    this.choice.id(index), tileX + HEAD_INSET,
                    tileY + HEAD_INSET, TILE - HEAD_INSET * 2, 1.0F,
                    alpha / 255.0F);
        }
    }

    private int tileAt(int mouseX, int mouseY) {
        if (!contains(mouseX, mouseY) || mouseY < gridTop()) {
            return -1;
        }
        int column = (mouseX - this.x) / (TILE + TILE_GAP);
        int row = (mouseY - gridTop()) / (TILE + TILE_GAP);
        if (column >= columns() || (mouseX - this.x) % (TILE + TILE_GAP) >= TILE
                || (mouseY - gridTop()) % (TILE + TILE_GAP) >= TILE) {
            return -1;
        }
        int index = row * columns() + column;
        return index >= 0 && index < this.choice.count() ? index : -1;
    }

    @Override
    public boolean mouseClicked(int mouseX, int mouseY, int button) {
        if (button != 0 || !contains(mouseX, mouseY)) {
            return false;
        }
        int index = tileAt(mouseX, mouseY);
        if (index >= 0) {
            this.choice.choose(index);
        }
        return true;
    }

    @Override
    public boolean isPointerOverAction(int mouseX, int mouseY) {
        return tileAt(mouseX, mouseY) >= 0;
    }

    @Override
    public boolean keyTyped(char typedChar, int keyCode) {
        int count = this.choice.count();
        if (count == 0) {
            return false;
        }
        int current = Math.max(0, this.choice.index());
        int next;
        switch (keyCode) {
            case Keyboard.KEY_LEFT:
                next = current - 1;
                break;
            case Keyboard.KEY_RIGHT:
                next = current + 1;
                break;
            case Keyboard.KEY_UP:
                next = current - columns();
                break;
            case Keyboard.KEY_DOWN:
                next = current + columns();
                break;
            default:
                return false;
        }
        if (next >= 0 && next < count) {
            this.choice.choose(next);
        }
        return true;
    }
}
