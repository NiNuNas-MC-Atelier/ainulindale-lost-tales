package com.ninuna.losttales.client.mapmarker;

import com.ninuna.losttales.LostTalesMetaData;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.util.ResourceLocation;

// Sizes are in map pixels, not screen pixels, so decorations grow and shrink with the ground.
@SideOnly(Side.CLIENT)
enum LostTalesMapDecorationSprite {
    WAVE("decoration_wave.png", 4, 16, 8, 6, true,
            4.6F, 0.0F, 1.8F, 1),
    // Two variants, not an animation. A swaying forest read as the paper rippling.
    TREE("decoration_tree.png", 2, 16, 16, 0, false,
            4.0F, 0.5F, 1.35F, 1),
    MOUNTAIN("decoration_mountain.png", 1, 16, 16, 0, false,
            5.6F, 1.0F, 0.9F, 1),
    SHIP("decoration_ship.png", 2, 16, 16, 11, true,
            4.4F, 0.15F, 1.2F, 2);

    private final ResourceLocation texture;
    private final int frames;
    private final int frameWidth;
    private final int frameHeight;
    private final int ticksPerFrame;
    private final boolean animated;
    private final float worldWidth;
    private final float standing;
    private final float minimumReadableWidth;
    private final int bottomPaddingPixels;

    LostTalesMapDecorationSprite(
            String textureName, int frames, int frameWidth, int frameHeight,
            int ticksPerFrame, boolean animated, float worldWidth,
            float standing, float minimumReadableWidth,
            int bottomPaddingPixels) {
        this.texture = new ResourceLocation(LostTalesMetaData.MOD_ID,
                "textures/gui/map/" + textureName);
        this.frames = Math.max(1, frames);
        this.frameWidth = Math.max(1, frameWidth);
        this.frameHeight = Math.max(1, frameHeight);
        this.ticksPerFrame = Math.max(1, ticksPerFrame);
        this.animated = animated && frames > 1;
        this.worldWidth = Math.max(0.01F, worldWidth);
        this.standing = Math.max(0.0F, Math.min(1.0F, standing));
        this.minimumReadableWidth = Math.max(
                0.01F, minimumReadableWidth);
        this.bottomPaddingPixels = Math.max(
                0, Math.min(frameHeight - 1, bottomPaddingPixels));
    }

    ResourceLocation getTexture() {
        return this.texture;
    }

    boolean isAnimated() {
        return this.animated;
    }

    int getVariants() {
        return this.animated ? 1 : this.frames;
    }

    float getWorldWidth() {
        return this.worldWidth;
    }

    float getWorldHeight() {
        return this.worldWidth * this.frameHeight / this.frameWidth;
    }

    float getStanding() {
        return this.standing;
    }

    float footOffset(float drawnHeight) {
        return drawnHeight * this.bottomPaddingPixels
                / (float)this.frameHeight;
    }

    float visibilityAlpha(float projectedWidth) {
        return LostTalesMapProjectedVisibility.alpha(
                projectedWidth, this.minimumReadableWidth);
    }

    int frameAt(long worldTime, int phase) {
        if (!this.animated) {
            return 0;
        }
        long frame = Math.floorDiv(worldTime, this.ticksPerFrame)
                + Math.abs(phase);
        return (int)Math.floorMod(frame, this.frames);
    }

    double frameUMin(int frame) {
        return clampFrame(frame) / (double)this.frames;
    }

    double frameUMax(int frame) {
        return (clampFrame(frame) + 1.0D) / this.frames;
    }

    private int clampFrame(int frame) {
        return Math.max(0, Math.min(this.frames - 1, frame));
    }
}
