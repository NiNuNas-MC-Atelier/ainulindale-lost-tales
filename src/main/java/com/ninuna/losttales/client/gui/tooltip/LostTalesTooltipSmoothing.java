package com.ninuna.losttales.client.gui.tooltip;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import com.ninuna.losttales.client.gui.LostTalesGuiPointer;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.opengl.GL11;

// Screens get the pointer in whole GUI units, so at GUI Scale 3 the tooltip jumps three pixels at a
// time. The lost remainder is put back here, rounded to a screen pixel.
@SideOnly(Side.CLIENT)
public final class LostTalesTooltipSmoothing {

    public static final String ACTIVE_PROPERTY =
            "losttales.tooltipSmoothingTransformer.active";

    private static final float POINTER_TOLERANCE = 1.0F;

    private LostTalesTooltipSmoothing() {}

    public static void begin(int mouseX, int mouseY) {
        begin(mouseX, mouseY, true, true);
    }

    public static void begin(int mouseX, int mouseY, boolean followX,
                             boolean followY) {
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(followX ? offsetX(mouseX) : 0.0F,
                    followY ? offsetY(mouseY) : 0.0F, 0.0F);
        } catch (RuntimeException unavailable) {
            // No display to measure against, so it's drawn where it would have been.
        }
    }

    public static void end() {
        GL11.glPopMatrix();
    }

    public static float offsetX(int mouseX) {
        ScaledResolution resolution = resolution();
        if (resolution == null) {
            return 0.0F;
        }
        double exact = LostTalesGuiPointer.x(
                Minecraft.getMinecraft(), resolution.getScaledWidth());
        return quantize((float)(exact - mouseX), resolution.getScaleFactor());
    }

    public static float offsetY(int mouseY) {
        ScaledResolution resolution = resolution();
        if (resolution == null) {
            return 0.0F;
        }
        double exact = LostTalesGuiPointer.y(
                Minecraft.getMinecraft(), resolution.getScaledHeight());
        return quantize((float)(exact - mouseY), resolution.getScaleFactor());
    }

    static float quantize(float delta, int scaleFactor) {
        if (scaleFactor <= 0 || Math.abs(delta) >= POINTER_TOLERANCE) {
            return 0.0F;
        }
        return Math.round(delta * scaleFactor) / (float)scaleFactor;
    }

    private static ScaledResolution resolution() {
        try {
            Minecraft minecraft = Minecraft.getMinecraft();
            if (minecraft == null || minecraft.displayWidth <= 0
                    || minecraft.displayHeight <= 0) {
                return null;
            }
            return new ScaledResolution(minecraft,
                    minecraft.displayWidth, minecraft.displayHeight);
        } catch (RuntimeException unavailable) {
            return null;
        }
    }
}
