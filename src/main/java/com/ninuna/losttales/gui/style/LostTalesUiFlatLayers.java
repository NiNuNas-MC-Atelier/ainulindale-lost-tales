package com.ninuna.losttales.gui.style;

import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.opengl.GL11;

// Draws overlapping layers so a translucent picture fades as one, without the face showing through
// the hat. Pass one writes depth only, each layer a hair nearer (#nextLayer). Pass two draws colour
// only where the depth matches the top layer.
public final class LostTalesUiFlatLayers {
    public interface Layers {
        void draw();
    }

    private static final int MAX_LAYERS = 128;
    private static final float LAYER_UNITS = 1.0F;
    private static final float RESET_DEPTH = -500.0F;
    private static final float RESET_MARGIN = 2.0F;

    private static boolean active;
    private static int layer;

    private LostTalesUiFlatLayers() {}

    public static void draw(int alpha, float left, float top, float right,
                            float bottom, Layers layers) {
        if (layers == null) {
            return;
        }
        if (active || alpha >= 255) {
            layers.draw();
            return;
        }
        drawFlat(left, top, right, bottom, layers);
    }

    public static void drawFlat(float left, float top, float right,
                                float bottom, Layers layers) {
        if (layers == null) {
            return;
        }
        if (active) {
            layers.draw();
            return;
        }
        boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean depthWrites = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        boolean alphaTest = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        int alphaFunc = GL11.glGetInteger(GL11.GL_ALPHA_TEST_FUNC);
        float alphaRef = GL11.glGetFloat(GL11.GL_ALPHA_TEST_REF);
        active = true;
        try {
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            if (!depthTest) {
                resetFootprint(left - RESET_MARGIN, top - RESET_MARGIN,
                        right + RESET_MARGIN, bottom + RESET_MARGIN);
            }
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glAlphaFunc(GL11.GL_GREATER, 0.0F);
            GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
            GL11.glColorMask(false, false, false, false);
            GL11.glDepthMask(true);
            GL11.glDepthFunc(GL11.GL_LEQUAL);
            pass(layers);
            GL11.glColorMask(true, true, true, true);
            GL11.glDepthMask(false);
            GL11.glDepthFunc(GL11.GL_EQUAL);
            pass(layers);
        } finally {
            active = false;
            GL11.glPolygonOffset(0.0F, 0.0F);
            GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL);
            GL11.glColorMask(true, true, true, true);
            GL11.glDepthMask(depthWrites);
            GL11.glDepthFunc(depthFunc);
            if (!depthTest) {
                GL11.glDisable(GL11.GL_DEPTH_TEST);
            }
            GL11.glAlphaFunc(alphaFunc, alphaRef);
            if (!alphaTest) {
                GL11.glDisable(GL11.GL_ALPHA_TEST);
            }
        }
    }

    public static void nextLayer() {
        if (!active) {
            return;
        }
        layer = Math.min(MAX_LAYERS - 1, layer + 1);
        applyLayer();
    }

    public static boolean isActive() {
        return active;
    }

    private static void pass(Layers layers) {
        layer = 0;
        applyLayer();
        layers.draw();
    }

    private static void applyLayer() {
        GL11.glPolygonOffset(0.0F, (MAX_LAYERS - layer) * LAYER_UNITS);
    }

    private static void resetFootprint(float left, float top, float right,
                                       float bottom) {
        GL11.glColorMask(false, false, false, false);
        GL11.glDepthMask(true);
        GL11.glDepthFunc(GL11.GL_ALWAYS);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.addVertex(left, bottom, RESET_DEPTH);
        tessellator.addVertex(right, bottom, RESET_DEPTH);
        tessellator.addVertex(right, top, RESET_DEPTH);
        tessellator.addVertex(left, top, RESET_DEPTH);
        tessellator.draw();
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }
}
