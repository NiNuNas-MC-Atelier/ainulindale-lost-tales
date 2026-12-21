package com.ninuna.losttales.client.mapmarker;

import com.ninuna.losttales.client.gui.animation.LostTalesControlBarAnimation;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import lotr.client.LOTRTextures;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class LostTalesLotrMapCompass {
    private static final double SPRITE_SIZE = 32.0D;
    private static final int BOTTOM_MARGIN = 6;

    private LostTalesLotrMapCompass() {}

    // Called in place of LOTRTextures.drawMapCompassBottomLeft from LOTR's map draw. Every other
    // map keeps LOTR's placement.
    public static void drawMapCompass(
            double x, double y, double z, double scale) {
        LostTalesLotrMapGui gui = currentMapGui();
        if (gui == null) {
            LOTRTextures.drawMapCompassBottomLeft(x, y, z, scale);
            return;
        }
        try {
            boolean fixedToControlBar =
                    LostTalesLotrMapLayout.drawsControlBar(gui);
            if (fixedToControlBar) {
                LostTalesControlBarAnimation.pushFixed(gui);
            }
            // LOTR draws the rose from its bottom-left corner, 32 texels before scale, so this is
            // its middle. The lean isn't applied, since the compass lies on top of the map.
            double size = SPRITE_SIZE * scale;
            double centerX = gui.width / 2.0D;
            double bottom = gui.height - reservedBottom(gui)
                    - BOTTOM_MARGIN;
            double centerY = bottom - size / 2.0D;
            try {
                GL11.glPushAttrib(
                        GL11.GL_ENABLE_BIT | GL11.GL_DEPTH_BUFFER_BIT);
                GL11.glPushMatrix();
                try {
                    GL11.glDisable(GL11.GL_DEPTH_TEST);
                    GL11.glDepthMask(false);
                    GL11.glTranslated(centerX, centerY, 0.0D);
                    GL11.glRotatef(gui.getMapRotationDegrees(),
                            0.0F, 0.0F, 1.0F);
                    GL11.glTranslated(-centerX, -centerY, 0.0D);
                    LOTRTextures.drawMapCompassBottomLeft(
                            centerX - size / 2.0D, bottom, z, scale);
                } finally {
                    GL11.glPopMatrix();
                    GL11.glPopAttrib();
                }
            } finally {
                if (fixedToControlBar) {
                    LostTalesControlBarAnimation.pop();
                }
            }
        } catch (Throwable ignored) {
            // The compass rose is just decoration, so it must never take the map down.
        }
    }

    private static int reservedBottom(LostTalesLotrMapGui gui) {
        if (!LostTalesLotrMapLayout.hasFooterLayout(gui)) {
            return 0;
        }
        return LostTalesLotrMapLayout.controlBarHeight(gui)
                + LostTalesLotrMapLegend.getAnimatedReservedHeight(gui);
    }

    private static LostTalesLotrMapGui currentMapGui() {
        LostTalesLotrMapGui gui = LostTalesLotrMapGui.drawing();
        return gui != null && LostTalesLotrMapLayout.isFullscreenLayoutActive(gui)
                ? gui : null;
    }
}
