package com.ninuna.losttales.client.mapmarker;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class LostTalesMapViewMemory {
    private static final LostTalesMapViewMemory SCREEN =
            new LostTalesMapViewMemory();

    private boolean held;
    private float posX;
    private float posY;
    private float zoomExp;
    private float rotationInput;
    private float leanInput;

    static LostTalesMapViewMemory screen() {
        return SCREEN;
    }

    void remember(float posX, float posY, float zoomExp,
                  float rotationInput, float leanInput) {
        if (Float.isNaN(posX) || Float.isNaN(posY) || Float.isNaN(zoomExp)) {
            return;
        }
        this.posX = posX;
        this.posY = posY;
        this.zoomExp = zoomExp;
        this.rotationInput = Float.isNaN(rotationInput) ? 0.0F : rotationInput;
        this.leanInput = Float.isNaN(leanInput) ? 0.0F : leanInput;
        this.held = true;
    }

    boolean isHeld() {
        return this.held;
    }

    float getPosX() {
        return this.posX;
    }

    float getPosY() {
        return this.posY;
    }

    float getZoomExp() {
        return this.zoomExp;
    }

    float getRotationInput() {
        return this.rotationInput;
    }

    float getLeanInput() {
        return this.leanInput;
    }

    void forget() {
        this.held = false;
        this.posX = 0.0F;
        this.posY = 0.0F;
        this.zoomExp = 0.0F;
        this.rotationInput = 0.0F;
        this.leanInput = 0.0F;
    }

    public static void clear() {
        SCREEN.forget();
    }
}
