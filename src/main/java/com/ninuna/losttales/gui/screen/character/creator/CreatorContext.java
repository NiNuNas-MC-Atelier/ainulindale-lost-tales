package com.ninuna.losttales.gui.screen.character.creator;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;

import java.util.UUID;

public final class CreatorContext {

    private final Minecraft minecraft;
    private final FontRenderer font;
    private final UUID accountId;
    private int alpha = 255;
    private int surfaceAlpha = 255;
    private int rowLeft;
    private int rowRight;

    public CreatorContext(Minecraft minecraft, FontRenderer font,
                          UUID accountId) {
        this.minecraft = minecraft;
        this.font = font;
        this.accountId = accountId;
    }

    public Minecraft getMinecraft() { return this.minecraft; }
    public FontRenderer getFont() { return this.font; }
    public UUID getAccountId() { return this.accountId; }

    public void frame(int alpha, int surfaceAlpha, int rowLeft, int rowRight) {
        this.alpha = alpha;
        this.surfaceAlpha = surfaceAlpha;
        this.rowLeft = rowLeft;
        this.rowRight = rowRight;
    }

    public int alpha() { return this.alpha; }
    public int surfaceAlpha() { return this.surfaceAlpha; }
    public int rowLeft() { return this.rowLeft; }
    public int rowRight() { return this.rowRight; }
}
