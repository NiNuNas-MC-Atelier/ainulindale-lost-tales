package com.ninuna.losttales.gui.style;

import java.nio.FloatBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

public final class LostTalesDisplayPixels {
    private static int measuredWidth;
    private static int measuredHeight;
    private static int measuredFactor = 1;
    private static int measuredGuiScale = -1;
    private static boolean measuredUnicode;
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    static final double TIE_BREAK = 1.0D / 16.0D;
    public static final double TOLERANCE = 1.0E-3D;

    private LostTalesDisplayPixels() {}

    public static double floor(double position, double perUnit) {
        if (perUnit <= 0.0D) {
            return position;
        }
        return Math.floor(position * perUnit + TOLERANCE) / perUnit;
    }

    // Asked several times per window per frame, so it's cached per display size, GUI Scale and
    // font. Leave any of those out of the key and display pixel layouts break after a scale change.
    public static int scaleFactor() {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.displayWidth <= 0
                || minecraft.displayHeight <= 0
                || minecraft.gameSettings == null) {
            return 1;
        }
        int guiScale = minecraft.gameSettings.guiScale;
        boolean unicode = minecraft.func_152349_b();
        if (minecraft.displayWidth == measuredWidth
                && minecraft.displayHeight == measuredHeight
                && guiScale == measuredGuiScale
                && unicode == measuredUnicode) {
            return measuredFactor;
        }
        try {
            measuredFactor = Math.max(1, new ScaledResolution(minecraft,
                    minecraft.displayWidth,
                    minecraft.displayHeight).getScaleFactor());
            measuredWidth = minecraft.displayWidth;
            measuredHeight = minecraft.displayHeight;
            measuredGuiScale = guiScale;
            measuredUnicode = unicode;
        } catch (RuntimeException unavailable) {
            return 1;
        }
        return measuredFactor;
    }

    // How far a point moves to land on a whole display pixel, so pixel art keeps the same pixels
    // wherever it's drawn. Read off the matrix. Under a rotating matrix nothing moves.
    public static void snapShift(float x, float y, float[] out) {
        out[0] = 0.0F;
        out[1] = 0.0F;
        MATRIX.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
        if (MATRIX.get(1) != 0.0F || MATRIX.get(4) != 0.0F) {
            return;
        }
        int factor = scaleFactor();
        out[0] = snapDelta(x, MATRIX.get(0), MATRIX.get(12), factor);
        out[1] = snapDelta(y, MATRIX.get(5), MATRIX.get(13), factor);
    }

    static float snapDelta(float at, float scale, float shift, int factor) {
        if (scale == 0.0F || factor <= 0) {
            return 0.0F;
        }
        double display = ((double)at * scale + shift) * factor;
        return (float)((Math.floor(display + 0.5D) + TIE_BREAK - display)
                / (scale * factor));
    }

    public static double snap(double position) {
        int factor = scaleFactor();
        return factor <= 1 ? Math.round(position)
                : Math.round(position * factor) / (double)factor;
    }

    public static double floor(double position) {
        return floor(position, Math.max(1, scaleFactor()));
    }
}
