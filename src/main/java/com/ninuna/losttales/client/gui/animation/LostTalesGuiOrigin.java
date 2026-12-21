package com.ninuna.losttales.client.gui.animation;

import java.nio.FloatBuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

public final class LostTalesGuiOrigin {
    private static final float GUI_MODELVIEW_Z = -2000.0F;
    private static final FloatBuffer MARKED = BufferUtils.createFloatBuffer(16);
    private static boolean marked;

    private LostTalesGuiOrigin() {}

    public static void mark() {
        MARKED.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MARKED);
        MARKED.rewind();
        marked = true;
    }

    public static void unmark() {
        marked = false;
    }

    public static void load() {
        if (marked) {
            MARKED.rewind();
            GL11.glLoadMatrix(MARKED);
            MARKED.rewind();
            return;
        }
        GL11.glLoadIdentity();
        GL11.glTranslatef(0.0F, 0.0F, GUI_MODELVIEW_Z);
    }
}
