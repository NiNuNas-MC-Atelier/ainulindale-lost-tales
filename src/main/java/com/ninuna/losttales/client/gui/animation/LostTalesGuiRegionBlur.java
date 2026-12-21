package com.ninuna.losttales.client.gui.animation;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

public final class LostTalesGuiRegionBlur {
    private static final LostTalesGuiRegionBlur INSTANCE =
            new LostTalesGuiRegionBlur();
    private static final long FRESH_NANOS = 250L * 1000000L;

    private final LostTalesGuiBlurRenderer blur =
            new LostTalesGuiBlurRenderer();
    private final FloatBuffer matrix = BufferUtils.createFloatBuffer(16);
    private int sharpTexture = -1;
    private int blurredTexture = -1;
    private int width = -1;
    private int height = -1;
    // The exact fractional size. The rounded-up integer size would shift content up to a pixel at
    // some display sizes.
    private double guiWidth = 1.0D;
    private double guiHeight = 1.0D;
    private long sharpNanos;
    private long blurredNanos;

    private LostTalesGuiRegionBlur() {}

    public static LostTalesGuiRegionBlur getInstance() {
        return INSTANCE;
    }

    public boolean capture(Minecraft minecraft, float partialTicks,
                           float strength) {
        this.sharpNanos = 0L;
        this.blurredNanos = 0L;
        if (minecraft == null || minecraft.getFramebuffer() == null
                || !OpenGlHelper.isFramebufferEnabled()
                || minecraft.displayWidth <= 0
                || minecraft.displayHeight <= 0) {
            return false;
        }
        try {
            ensureTextures(minecraft);
            ScaledResolution resolution = new ScaledResolution(minecraft,
                    minecraft.displayWidth, minecraft.displayHeight);
            this.guiWidth = Math.max(1.0D,
                    resolution.getScaledWidth_double());
            this.guiHeight = Math.max(1.0D,
                    resolution.getScaledHeight_double());
            copyFrameInto(this.sharpTexture, minecraft);
            this.sharpNanos = System.nanoTime();
            if (minecraft.theWorld == null || strength <= 0.01F
                    || !this.blur.render(minecraft, partialTicks, strength)) {
                return false;
            }
            copyFrameInto(this.blurredTexture, minecraft);
            drawFullFrame(this.sharpTexture, minecraft);
            this.blurredNanos = System.nanoTime();
            return true;
        } catch (RuntimeException failure) {
            release();
            return false;
        }
    }

    private static boolean fresh(long nanos) {
        return nanos > 0L && System.nanoTime() - nanos < FRESH_NANOS;
    }

    public void cutFramedRegion(double left, double top, double right,
                                double bottom, int ring, float opacity) {
        if (fresh(this.sharpNanos)) {
            drawFramed(this.sharpTexture, left, top, right, bottom, ring,
                    opacity);
        }
    }

    public boolean drawScreenInto(double left, double top, double right,
                                  double bottom, float opacity) {
        if (!fresh(this.sharpNanos)) {
            return false;
        }
        drawMapped(this.sharpTexture, left, top, right, bottom, null, 0.0D,
                0.0D, this.guiWidth, this.guiHeight, 0.0D, 1.0D, opacity);
        return true;
    }

    public void drawFramedRegion(double left, double top, double right,
                                 double bottom, int ring, float opacity) {
        if (fresh(this.blurredNanos)) {
            drawFramed(this.blurredTexture, left, top, right, bottom, ring,
                    opacity);
        }
    }

    private void drawFramed(int texture, double left, double top,
                            double right, double bottom, int ring,
                            float opacity) {
        this.matrix.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, this.matrix);
        double scaleX = this.matrix.get(0);
        double scaleY = this.matrix.get(5);
        double moveX = this.matrix.get(12);
        double moveY = this.matrix.get(13);
        if (!(scaleX > 0.0D) || !(scaleY > 0.0D)) {
            scaleX = 1.0D;
            scaleY = 1.0D;
            moveX = 0.0D;
            moveY = 0.0D;
        }
        drawStrip(texture, left - ring + 1, top - ring, right + ring - 1,
                top - ring + 1, scaleX, scaleY, moveX, moveY, opacity);
        drawStrip(texture, left - ring, top - ring + 1, right + ring,
                bottom + ring - 1, scaleX, scaleY, moveX, moveY, opacity);
        drawStrip(texture, left - ring + 1, bottom + ring - 1,
                right + ring - 1, bottom + ring, scaleX, scaleY, moveX,
                moveY, opacity);
    }

    private void drawStrip(int texture, double left, double top,
                           double right, double bottom, double scaleX,
                           double scaleY, double moveX, double moveY,
                           float opacity) {
        drawMapped(texture, left, top, right, bottom, null,
                moveX + left * scaleX, moveY + top * scaleY,
                moveX + right * scaleX, moveY + bottom * scaleY, 0.0D, 1.0D,
                opacity);
    }

    public void drawFramedBand(double left, double top, double right,
                               double bottom, double frameTop,
                               double frameBottom, float[] fadeWeights,
                               float opacity) {
        if (!fresh(this.blurredNanos) || right - left <= 2.0D
                || bottom <= top) {
            return;
        }
        double inset = 1.0D / (right - left);
        double upper = Math.max(top, Math.min(bottom, frameTop + 1.0D));
        double lower = Math.max(upper, Math.min(bottom, frameBottom - 1.0D));
        double[] from = {top, upper, lower};
        double[] to = {upper, lower, bottom};
        for (int piece = 0; piece < 3; piece++) {
            if (to[piece] <= from[piece]) {
                continue;
            }
            boolean corners = piece != 1;
            drawMapped(this.blurredTexture, left, from[piece], right,
                    to[piece], fadeWeights, left, from[piece], right,
                    to[piece], corners ? inset : 0.0D,
                    corners ? 1.0D - inset : 1.0D, opacity);
        }
    }

    public void drawFadedRegionInTransform(
            double localLeft, double localTop, double localRight,
            double localBottom, float[] fadeWeights, double screenLeft,
            double screenTop, double scale, float opacity) {
        if (scale <= 0.0D || !fresh(this.blurredNanos)) {
            return;
        }
        drawMapped(this.blurredTexture, localLeft, localTop, localRight,
                localBottom, fadeWeights,
                screenLeft + (localLeft) * scale,
                screenTop + (localTop) * scale,
                screenLeft + (localRight) * scale,
                screenTop + (localBottom) * scale,
                0.0D, 1.0D, opacity);
    }

    private void drawMapped(int texture, double vertexLeft,
                            double vertexTop, double vertexRight,
                            double vertexBottom, float[] fadeWeights,
                            double screenLeft, double screenTop,
                            double screenRight, double screenBottom,
                            double spanFrom, double spanTo, float opacity) {
        if (texture < 0 || vertexRight <= vertexLeft
                || vertexBottom <= vertexTop || screenRight <= screenLeft
                || opacity <= 0.0F) {
            return;
        }
        double screenWidth = screenRight - screenLeft;
        double shownFrom = Math.max(spanFrom, -screenLeft / screenWidth);
        double shownTo = Math.min(spanTo,
                (this.guiWidth - screenLeft) / screenWidth);
        double clipLeft = screenLeft + screenWidth * shownFrom;
        double clipRight = screenLeft + screenWidth * shownTo;
        double clipTop = Math.max(0.0D, screenTop);
        double clipBottom = Math.min(this.guiHeight, screenBottom);
        if (clipRight <= clipLeft || clipBottom <= clipTop) {
            return;
        }
        double topShare = (clipTop - screenTop) / (screenBottom - screenTop);
        double bottomShare = (clipBottom - screenTop)
                / (screenBottom - screenTop);
        double drawnTop = vertexTop + (vertexBottom - vertexTop) * topShare;
        double drawnBottom = vertexTop
                + (vertexBottom - vertexTop) * bottomShare;
        double u0 = clipLeft / this.guiWidth;
        double u1 = clipRight / this.guiWidth;
        double v0 = 1.0D - clipBottom / this.guiHeight;
        double v1 = 1.0D - clipTop / this.guiHeight;
        int alpha = Math.max(0, Math.min(255,
                (int)Math.round(255.0D * opacity)));
        int steps = fadeWeights == null ? 1 : fadeWeights.length - 1;
        if (steps < 1) {
            return;
        }
        boolean depthTest = pasteWithoutDepth();
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA,
                GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GL11.glShadeModel(GL11.GL_SMOOTH);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        for (int step = 0; step < steps; step++) {
            double from = step / (double)steps;
            double to = (step + 1) / (double)steps;
            double w0 = fadeWeights == null ? 1.0D : fadeWeights[step];
            double w1 = fadeWeights == null ? 1.0D : fadeWeights[step + 1];
            if (to <= shownFrom || from >= shownTo) {
                continue;
            }
            if (from < shownFrom) {
                w0 += (w1 - w0) * (shownFrom - from) / (to - from);
                from = shownFrom;
            }
            if (to > shownTo) {
                w1 = w0 + (w1 - w0) * (shownTo - from) / (to - from);
                to = shownTo;
            }
            double x0 = vertexLeft + (vertexRight - vertexLeft) * from;
            double x1 = vertexLeft + (vertexRight - vertexLeft) * to;
            double uFrom = u0 + (u1 - u0) * (from - shownFrom)
                    / (shownTo - shownFrom);
            double uTo = u0 + (u1 - u0) * (to - shownFrom)
                    / (shownTo - shownFrom);
            int a0 = (int)Math.round(alpha * w0);
            int a1 = (int)Math.round(alpha * w1);
            tessellator.setColorRGBA(255, 255, 255, a0);
            tessellator.addVertexWithUV(x0, drawnBottom, 0.0D, uFrom, v0);
            tessellator.setColorRGBA(255, 255, 255, a1);
            tessellator.addVertexWithUV(x1, drawnBottom, 0.0D, uTo, v0);
            tessellator.addVertexWithUV(x1, drawnTop, 0.0D, uTo, v1);
            tessellator.setColorRGBA(255, 255, 255, a0);
            tessellator.addVertexWithUV(x0, drawnTop, 0.0D, uFrom, v1);
        }
        tessellator.draw();
        GL11.glShadeModel(GL11.GL_FLAT);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        endPaste(depthTest);
    }

    // A paste lies flat at z 0. With depth testing it would hide whatever the HUD draws further
    // back after it. That's how LOTR's compass lost its far half.
    private static boolean pasteWithoutDepth() {
        boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        if (depthTest) {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
        }
        return depthTest;
    }

    private static void endPaste(boolean depthTest) {
        if (depthTest) {
            GL11.glEnable(GL11.GL_DEPTH_TEST);
        }
    }

    public void release() {
        this.blur.release();
        releaseTextures();
        this.sharpNanos = 0L;
        this.blurredNanos = 0L;
    }

    public void resetAfterResourceReload() {
        this.blur.resetAfterResourceReload();
        releaseTextures();
        this.sharpNanos = 0L;
        this.blurredNanos = 0L;
    }

    // Uses the exact fractional size. An integer-sized quad would stretch the frame a pixel and the
    // world would seem to shift while the chat is open.
    private static void drawFullFrame(int texture, Minecraft minecraft) {
        ScaledResolution resolution = new ScaledResolution(minecraft,
                minecraft.displayWidth, minecraft.displayHeight);
        double width = resolution.getScaledWidth_double();
        double height = resolution.getScaledHeight_double();
        boolean depthTest = pasteWithoutDepth();
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.addVertexWithUV(0.0D, height, 0.0D, 0.0D, 0.0D);
        tessellator.addVertexWithUV(width, height, 0.0D, 1.0D, 0.0D);
        tessellator.addVertexWithUV(width, 0.0D, 0.0D, 1.0D, 1.0D);
        tessellator.addVertexWithUV(0.0D, 0.0D, 0.0D, 0.0D, 1.0D);
        tessellator.draw();
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        endPaste(depthTest);
    }

    private void ensureTextures(Minecraft minecraft) {
        if (this.sharpTexture >= 0 && this.width == minecraft.displayWidth
                && this.height == minecraft.displayHeight) {
            return;
        }
        releaseTextures();
        this.width = minecraft.displayWidth;
        this.height = minecraft.displayHeight;
        this.sharpTexture = createTexture(this.width, this.height);
        this.blurredTexture = createTexture(this.width, this.height);
    }

    private static int createTexture(int width, int height) {
        int texture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D,
                GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D,
                GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D,
                GL11.GL_TEXTURE_WRAP_S, GL11.GL_CLAMP);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D,
                GL11.GL_TEXTURE_WRAP_T, GL11.GL_CLAMP);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGB8, width,
                height, 0, GL11.GL_RGB, GL11.GL_UNSIGNED_BYTE,
                (ByteBuffer)null);
        return texture;
    }

    private static void copyFrameInto(int texture, Minecraft minecraft) {
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0,
                minecraft.displayWidth, minecraft.displayHeight);
    }

    private void releaseTextures() {
        if (this.sharpTexture >= 0) {
            GL11.glDeleteTextures(this.sharpTexture);
        }
        if (this.blurredTexture >= 0) {
            GL11.glDeleteTextures(this.blurredTexture);
        }
        this.sharpTexture = -1;
        this.blurredTexture = -1;
        this.width = -1;
        this.height = -1;
    }
}
