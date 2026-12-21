package com.ninuna.losttales.client.accessory;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GLContext;

// Draws a concealed player as a faint shade. The renderer resets blending after each armour piece,
// so the shade is set again before each.
@SideOnly(Side.CLIENT)
public final class ConcealedShade {
    private static Entity drawing;
    private static boolean blendWasOn;
    private static boolean depthWasWritten = true;
    private static int sourceFactor = GL11.GL_SRC_ALPHA;
    private static int destinationFactor = GL11.GL_ONE_MINUS_SRC_ALPHA;
    private static Boolean drawable;

    private ConcealedShade() {}

    public static ConcealmentView viewOf(EntityPlayer player) {
        Minecraft minecraft = Minecraft.getMinecraft();
        return ConcealmentView.of(ClientAccessoryEffectCache.wearsConcealment(player),
                minecraft != null && player == minecraft.thePlayer, isDrawable());
    }

    public static boolean isDrawing(Entity entity) {
        return entity != null && drawing == entity;
    }

    public static void begin(Entity entity) {
        end();
        blendWasOn = GL11.glIsEnabled(GL11.GL_BLEND);
        depthWasWritten = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        sourceFactor = GL11.glGetInteger(GL11.GL_BLEND_SRC);
        destinationFactor = GL11.glGetInteger(GL11.GL_BLEND_DST);
        drawing = entity;
        layOn();
    }

    public static void layOn() {
        if (drawing == null) {
            return;
        }
        GL11.glEnable(GL11.GL_BLEND);
        GL14.glBlendColor(1.0F, 1.0F, 1.0F, ConcealmentView.SHADE_ALPHA);
        GL11.glBlendFunc(GL11.GL_CONSTANT_ALPHA, GL11.GL_ONE_MINUS_CONSTANT_ALPHA);
        GL11.glDepthMask(false);
    }

    public static void end() {
        if (drawing == null) {
            return;
        }
        drawing = null;
        GL14.glBlendColor(0.0F, 0.0F, 0.0F, 0.0F);
        GL11.glBlendFunc(sourceFactor, destinationFactor);
        GL11.glDepthMask(depthWasWritten);
        if (blendWasOn) {
            GL11.glEnable(GL11.GL_BLEND);
        } else {
            GL11.glDisable(GL11.GL_BLEND);
        }
    }

    public static void reset() {
        drawing = null;
    }

    private static boolean isDrawable() {
        if (drawable == null) {
            boolean supported;
            try {
                supported = GLContext.getCapabilities().OpenGL14;
            } catch (RuntimeException unavailable) {
                supported = false;
            }
            drawable = Boolean.valueOf(supported);
        }
        return drawable.booleanValue();
    }
}
