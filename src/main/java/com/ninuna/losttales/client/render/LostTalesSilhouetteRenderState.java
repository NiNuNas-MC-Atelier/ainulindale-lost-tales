package com.ninuna.losttales.client.render;

import com.ninuna.losttales.gui.style.LostTalesUiInk;
import java.nio.FloatBuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

// Vanilla's RenderItem resets the vertex alpha in every branch, so constant alpha keeps a fading
// line's item faded. Needs OpenGL 1.3 combiners, which 1.7.10 already uses.
public final class LostTalesSilhouetteRenderState {
    private static final FloatBuffer CONSTANT_COLOR =
            BufferUtils.createFloatBuffer(4);
    private static boolean active;
    private static int silhouetteRgb = LostTalesUiInk.UNTINTED;
    private static boolean alphaActive;
    private static float constantAlpha = 1.0F;

    private LostTalesSilhouetteRenderState() {}

    public static void begin(int rgb) {
        silhouetteRgb = rgb & 0xFFFFFF;
        active = true;
        apply();
    }

    public static void end() {
        if (!active) {
            return;
        }
        active = false;
        apply();
    }

    public static void beginConstantAlpha(float opacity) {
        constantAlpha = Math.max(0.0F, Math.min(1.0F, opacity));
        alphaActive = true;
        apply();
    }

    public static void endConstantAlpha() {
        if (!alphaActive) {
            return;
        }
        alphaActive = false;
        apply();
    }

    private static void apply() {
        if (!active && !alphaActive) {
            GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE,
                    GL11.GL_MODULATE);
            return;
        }
        int rgb = active ? silhouetteRgb : LostTalesUiInk.UNTINTED;
        CONSTANT_COLOR.clear();
        CONSTANT_COLOR.put(((rgb >> 16) & 0xFF) / 255.0F)
                .put(((rgb >> 8) & 0xFF) / 255.0F)
                .put((rgb & 0xFF) / 255.0F)
                .put(alphaActive ? constantAlpha : 1.0F);
        CONSTANT_COLOR.flip();
        GL11.glTexEnv(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_COLOR,
                CONSTANT_COLOR);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE,
                GL13.GL_COMBINE);
        if (active) {
            GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_COMBINE_RGB,
                    GL11.GL_REPLACE);
            GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE0_RGB,
                    GL13.GL_CONSTANT);
            GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND0_RGB,
                    GL11.GL_SRC_COLOR);
        } else {
            GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_COMBINE_RGB,
                    GL11.GL_MODULATE);
            GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE0_RGB,
                    GL11.GL_TEXTURE);
            GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND0_RGB,
                    GL11.GL_SRC_COLOR);
            GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE1_RGB,
                    GL13.GL_PRIMARY_COLOR);
            GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND1_RGB,
                    GL11.GL_SRC_COLOR);
        }
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_COMBINE_ALPHA,
                GL11.GL_MODULATE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE0_ALPHA,
                GL11.GL_TEXTURE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND0_ALPHA,
                GL11.GL_SRC_ALPHA);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE1_ALPHA,
                alphaActive ? GL13.GL_CONSTANT : GL13.GL_PRIMARY_COLOR);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND1_ALPHA,
                GL11.GL_SRC_ALPHA);
    }
}
