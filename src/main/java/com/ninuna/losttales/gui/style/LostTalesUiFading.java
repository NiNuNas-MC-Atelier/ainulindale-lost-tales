package com.ninuna.losttales.gui.style;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

public final class LostTalesUiFading {
    private LostTalesUiFading() {}

    public static final float REACH = 12.0F;

    public interface FadingPainter {
        void paint(float share);
    }

    public static void drawFadingText(Minecraft minecraft, FontRenderer font,
                               String text, int x, float fraction, int y,
                               int rgb, int alpha, double clipLeft,
                               double clipRight, double clipBottom,
                               float depth, float leftStrength,
                               float rightStrength) {
        drawFadingText(minecraft, font, text, x, fraction, y, rgb, alpha,
                clipLeft, clipRight, Double.NaN, clipBottom, depth,
                leftStrength, rightStrength);
    }

    public static void drawFadingText(Minecraft minecraft, final FontRenderer font,
                               final String text, final int x,
                               final float fraction, final int y,
                               final int rgb, final int alpha,
                               double clipLeft, double clipRight,
                               double clipTop, double clipBottom, float depth,
                               float leftStrength, float rightStrength) {
        if (alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        drawFading(minecraft, clipLeft, clipRight, clipTop, clipBottom, depth,
                leftStrength, rightStrength, new FadingPainter() {
                    @Override
                    public void paint(float share) {
                        int sliceAlpha = Math.round(alpha * share);
                        if (sliceAlpha < LostTalesUiInk
                                .MIN_VISIBLE_ALPHA) {
                            return;
                        }
                        GL11.glPushMatrix();
                        try {
                            GL11.glTranslatef(fraction, 0.0F, 0.0F);
                            LostTalesUiInk.drawText(font, text,
                                    x, y, rgb, sliceAlpha);
                        } finally {
                            GL11.glPopMatrix();
                        }
                    }
                });
    }

    public static void drawFading(Minecraft minecraft, double clipLeft,
                           double clipRight, double clipTop,
                           double clipBottom, float depth, float leftStrength,
                           float rightStrength, FadingPainter painter) {
        drawFadingWithin(minecraft, clipLeft, clipRight, Double.NaN, clipTop,
                clipBottom, depth, leftStrength, rightStrength, painter);
    }

    // boundRight is the caller's clip edge, which a slice's own cut would otherwise replace.
    public static void drawFadingWithin(Minecraft minecraft, double clipLeft,
                           double clipRight, double boundRight,
                           double clipTop, double clipBottom, float depth,
                           float leftStrength, float rightStrength,
                           FadingPainter painter) {
        if (clipRight <= clipLeft) {
            return;
        }
        double leftZone = leftStrength > 0.0F ? Math.min(depth,
                (clipRight - clipLeft) / 2.0D) : 0.0D;
        double rightZone = rightStrength > 0.0F ? Math.min(depth,
                (clipRight - clipLeft) / 2.0D) : 0.0D;
        // Each slice is one display pixel wide on the grid. Two slices meeting on a fraction of a
        // pixel would both give it up and leave a gap.
        int factor = LostTalesDisplayPixels.scaleFactor();
        int leftSlices = (int)Math.round(leftZone * factor);
        int rightSlices = (int)Math.round(rightZone * factor);
        double leftEnd = LostTalesDisplayPixels.snap(
                clipLeft + leftSlices / (double)factor);
        double rightStart = LostTalesDisplayPixels.snap(
                clipRight - rightSlices / (double)factor);
        drawSlice(minecraft, painter, 1.0F, leftEnd, rightStart, boundRight,
                clipTop, clipBottom);
        for (int slice = 0; slice < leftSlices; slice++) {
            float share = 1.0F - leftStrength
                    * (1.0F - (slice + 0.5F) / leftSlices);
            drawSlice(minecraft, painter, share,
                    LostTalesDisplayPixels.snap(
                            leftEnd - (leftSlices - slice) / (double)factor),
                    LostTalesDisplayPixels.snap(
                            leftEnd - (leftSlices - slice - 1) / (double)factor),
                    boundRight, clipTop, clipBottom);
        }
        for (int slice = 0; slice < rightSlices; slice++) {
            float share = 1.0F - rightStrength
                    * (1.0F - (slice + 0.5F) / rightSlices);
            drawSlice(minecraft, painter, share,
                    LostTalesDisplayPixels.snap(
                            rightStart + (rightSlices - slice - 1) / (double)factor),
                    LostTalesDisplayPixels.snap(
                            rightStart + (rightSlices - slice) / (double)factor),
                    boundRight, clipTop, clipBottom);
        }
    }

    public static void drawFadingLocal(Minecraft minecraft, float clipLeft,
                                       float clipRight, float depth,
                                       float leftStrength, float rightStrength,
                                       FadingPainter painter) {
        if (minecraft == null || painter == null || !(clipRight > clipLeft)) {
            return;
        }
        LOCAL_MATRIX.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, LOCAL_MATRIX);
        float scaleX = LOCAL_MATRIX.get(0);
        float shiftX = LOCAL_MATRIX.get(12);
        if (!(scaleX > 0.0F)) {
            return;
        }
        int factor = LostTalesDisplayPixels.scaleFactor();
        int[] columns = fadeColumns(shiftX * (double)factor,
                scaleX * (double)factor,
                clipLeft, clipRight, depth, leftStrength > 0.0F,
                rightStrength > 0.0F);
        if (columns == null) {
            return;
        }
        int boxLeft = 0;
        int boxBottom = 0;
        int boxRight = minecraft.displayWidth;
        int boxTop = minecraft.displayHeight;
        if (GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)) {
            LOCAL_BOX.clear();
            GL11.glGetInteger(GL11.GL_SCISSOR_BOX, LOCAL_BOX);
            boxLeft = LOCAL_BOX.get(0);
            boxBottom = LOCAL_BOX.get(1);
            boxRight = boxLeft + LOCAL_BOX.get(2);
            boxTop = boxBottom + LOCAL_BOX.get(3);
        }
        if (boxTop <= boxBottom || boxRight <= boxLeft) {
            return;
        }
        int first = columns[0];
        int end = columns[1];
        int leftSlices = columns[2];
        int rightSlices = columns[3];
        GL11.glPushAttrib(GL11.GL_SCISSOR_BIT | GL11.GL_ENABLE_BIT);
        try {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            paintColumns(painter, 1.0F, first + leftSlices, end - rightSlices,
                    boxLeft, boxRight, boxBottom, boxTop);
            for (int slice = 0; slice < leftSlices; slice++) {
                paintColumns(painter, sliceShare(leftStrength, slice,
                                leftSlices), first + slice, first + slice + 1,
                        boxLeft, boxRight, boxBottom, boxTop);
            }
            for (int slice = 0; slice < rightSlices; slice++) {
                int column = end - 1 - slice;
                paintColumns(painter, sliceShare(rightStrength, slice,
                                rightSlices), column, column + 1, boxLeft,
                        boxRight, boxBottom, boxTop);
            }
        } finally {
            GL11.glPopAttrib();
        }
    }

    static int[] fadeColumns(double shift, double perUnit, double clipLeft,
                             double clipRight, float depth, boolean fadeLeft,
                             boolean fadeRight) {
        if (!(perUnit > 0.0D) || !(clipRight > clipLeft)) {
            return null;
        }
        int first = (int)Math.ceil(shift + clipLeft * perUnit
                - LostTalesDisplayPixels.TOLERANCE);
        int end = (int)Math.floor(shift + clipRight * perUnit
                + LostTalesDisplayPixels.TOLERANCE);
        int whole = end - first;
        if (whole <= 0) {
            return null;
        }
        double zone = Math.max(0.0D, Math.min(depth,
                (clipRight - clipLeft) / 2.0D)) * perUnit;
        int leftSlices = fadeLeft ? (int)Math.round(zone) : 0;
        int rightSlices = fadeRight ? (int)Math.round(zone) : 0;
        leftSlices = Math.min(leftSlices, whole / 2);
        rightSlices = Math.min(rightSlices, whole - leftSlices);
        return new int[] {first, end, leftSlices, rightSlices};
    }

    static float sliceShare(float strength, int slice, int slices) {
        return 1.0F - strength * (1.0F - (slice + 0.5F) / slices);
    }

    private static void paintColumns(FadingPainter painter, float share,
                                     int from, int to, int boxLeft,
                                     int boxRight, int boxBottom, int boxTop) {
        int left = Math.max(from, boxLeft);
        int right = Math.min(to, boxRight);
        if (right <= left || share <= 0.0F) {
            return;
        }
        GL11.glScissor(left, boxBottom, right - left, boxTop - boxBottom);
        painter.paint(share);
    }

    private static final FloatBuffer LOCAL_MATRIX =
            BufferUtils.createFloatBuffer(16);
    private static final IntBuffer LOCAL_BOX = BufferUtils.createIntBuffer(16);

    private static void drawSlice(Minecraft minecraft, FadingPainter painter,
                                  float share, double clipLeft,
                                  double clipRight, double boundRight,
                                  double clipTop, double clipBottom) {
        if (!Double.isNaN(boundRight)) {
            clipRight = Math.min(clipRight, boundRight);
        }
        if (clipRight <= clipLeft || share <= 0.0F) {
            return;
        }
        boolean clipped = LostTalesUiClip.begin(minecraft, clipLeft, clipRight,
                clipTop, clipBottom, true);
        try {
            painter.paint(share);
        } finally {
            LostTalesUiClip.end(clipped);
        }
    }

    public static float sideFadeStrength(double hiddenPixels, float depth) {
        if (depth <= 0.0F || hiddenPixels <= 0.0D) {
            return 0.0F;
        }
        return (float)Math.min(1.0D, hiddenPixels / depth);
    }

    public static float sideFadeDepth(double width) {
        return (float)Math.max(0.0D,
                Math.min(REACH, width / 3.0D));
    }
}
