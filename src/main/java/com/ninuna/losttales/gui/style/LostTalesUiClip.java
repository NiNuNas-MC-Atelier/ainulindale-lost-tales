package com.ninuna.losttales.gui.style;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

public final class LostTalesUiClip {
    private LostTalesUiClip() {}

    private static LostTalesUiHitBox outer;

    private static final double CLIP_EDGE_EPSILON = 1.0E-3D;

    // Either edge may be NaN for no cut. Fractional edges round to a whole display pixel in one
    // direction, never to the nearest, which would flicker as the stack slides. inward is for the
    // message stack, so no pixel of a line lands on a rule.
    public static boolean beginRows(Minecraft minecraft, double topY,
                                     double bottomY, boolean inward) {
        return begin(minecraft, Double.NaN, Double.NaN, topY, bottomY,
                inward);
    }

    public static boolean begin(Minecraft minecraft, double leftX,
                             double rightX, double topY, double bottomY,
                             boolean inward) {
        if (outer != null) {
            double outerRight = outer.left + outer.width;
            double outerBottom = outer.top + outer.height;
            leftX = Double.isNaN(leftX) ? outer.left
                    : Math.max(leftX, outer.left);
            rightX = Double.isNaN(rightX) ? outerRight
                    : Math.min(rightX, outerRight);
            topY = Double.isNaN(topY) ? outer.top : Math.max(topY, outer.top);
            bottomY = Double.isNaN(bottomY) ? outerBottom
                    : Math.min(bottomY, outerBottom);
        }
        try {
            ScaledResolution resolution = new ScaledResolution(minecraft,
                    minecraft.displayWidth, minecraft.displayHeight);
            double pixelsPerGuiPixel =
                    Math.max(1, resolution.getScaleFactor());
            double lowEdge = minecraft.displayHeight
                    - bottomY * pixelsPerGuiPixel;
            double highEdge = minecraft.displayHeight
                    - topY * pixelsPerGuiPixel;
            int top = Double.isNaN(bottomY) ? 0 : (int)(inward
                    ? Math.ceil(lowEdge - CLIP_EDGE_EPSILON)
                    : Math.floor(lowEdge + CLIP_EDGE_EPSILON));
            int bottom = Double.isNaN(topY) ? minecraft.displayHeight
                    : (int)(inward
                            ? Math.floor(highEdge + CLIP_EDGE_EPSILON)
                            : Math.ceil(highEdge - CLIP_EDGE_EPSILON));
            top = Math.max(0, top);
            bottom = Math.min(minecraft.displayHeight, bottom);
            int left = Double.isNaN(leftX) ? 0 : (int)(inward
                    ? Math.ceil(leftX * pixelsPerGuiPixel
                            - CLIP_EDGE_EPSILON)
                    : Math.floor(leftX * pixelsPerGuiPixel
                            + CLIP_EDGE_EPSILON));
            int right = Double.isNaN(rightX) ? minecraft.displayWidth
                    : (int)(inward
                            ? Math.floor(rightX * pixelsPerGuiPixel
                                    + CLIP_EDGE_EPSILON)
                            : Math.ceil(rightX * pixelsPerGuiPixel
                                    - CLIP_EDGE_EPSILON));
            left = Math.max(0, left);
            right = Math.min(minecraft.displayWidth, right);
            if (bottom <= top || right <= left) {
                return false;
            }
            GL11.glPushAttrib(GL11.GL_SCISSOR_BIT | GL11.GL_ENABLE_BIT);
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(left, top, right - left, bottom - top);
            return true;
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    public static void end(boolean clipped) {
        if (clipped) {
            GL11.glPopAttrib();
        }
    }

    public static boolean beginOuter(Minecraft minecraft,
                                     LostTalesUiHitBox box) {
        if (!begin(minecraft, box.left, box.left + box.width, box.top,
                box.top + box.height, false)) {
            return false;
        }
        outer = box;
        return true;
    }

    public static void endOuter(boolean clipped) {
        outer = null;
        end(clipped);
    }

    private static final FloatBuffer LOCAL_CLIP_MATRIX =
            BufferUtils.createFloatBuffer(16);

    private static final IntBuffer LOCAL_CLIP_BOX =
            BufferUtils.createIntBuffer(16);

    // Stays inside any clip already set. Returns false when nothing shows, and then there's nothing
    // to end.
    public static boolean beginLocal(Minecraft minecraft, float left, float top,
                                  float right, float bottom) {
        LOCAL_CLIP_MATRIX.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, LOCAL_CLIP_MATRIX);
        float scaleX = LOCAL_CLIP_MATRIX.get(0);
        float scaleY = LOCAL_CLIP_MATRIX.get(5);
        float shiftX = LOCAL_CLIP_MATRIX.get(12);
        float shiftY = LOCAL_CLIP_MATRIX.get(13);
        int factor = LostTalesDisplayPixels.scaleFactor();
        int x0 = (int)Math.round((shiftX + left * scaleX) * factor);
        int x1 = (int)Math.round((shiftX + right * scaleX) * factor);
        int y0 = minecraft.displayHeight
                - (int)Math.round((shiftY + bottom * scaleY) * factor);
        int y1 = minecraft.displayHeight
                - (int)Math.round((shiftY + top * scaleY) * factor);
        if (GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)) {
            LOCAL_CLIP_BOX.clear();
            GL11.glGetInteger(GL11.GL_SCISSOR_BOX, LOCAL_CLIP_BOX);
            int boxX = LOCAL_CLIP_BOX.get(0);
            int boxY = LOCAL_CLIP_BOX.get(1);
            x0 = Math.max(x0, boxX);
            y0 = Math.max(y0, boxY);
            x1 = Math.min(x1, boxX + LOCAL_CLIP_BOX.get(2));
            y1 = Math.min(y1, boxY + LOCAL_CLIP_BOX.get(3));
        }
        if (x1 <= x0 || y1 <= y0) {
            return false;
        }
        GL11.glPushAttrib(GL11.GL_SCISSOR_BIT | GL11.GL_ENABLE_BIT);
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(x0, y0, x1 - x0, y1 - y0);
        return true;
    }
}
