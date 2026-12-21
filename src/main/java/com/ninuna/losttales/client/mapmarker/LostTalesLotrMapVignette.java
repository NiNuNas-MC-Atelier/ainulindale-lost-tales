package com.ninuna.losttales.client.mapmarker;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.opengl.GL11;

// Screen space on purpose. A vignette that turns with the map would look like a shadow on the
// paper.
@SideOnly(Side.CLIENT)
final class LostTalesLotrMapVignette {
    static final float EDGE_ALPHA = 0.49F;
    private static final float INNER_RADIUS = 0.42F;
    private static final float OUTER_RADIUS = 1.34F;
    private static final int COLUMNS = 32;
    private static final int ROWS = 20;

    private LostTalesLotrMapVignette() {
    }

    static float shadeAt(float offsetX, float offsetY) {
        float radius = (float)Math.sqrt(
                offsetX * offsetX + offsetY * offsetY);
        if (radius <= INNER_RADIUS) {
            return 0.0F;
        }
        if (radius >= OUTER_RADIUS) {
            return EDGE_ALPHA;
        }
        float advanced = (radius - INNER_RADIUS)
                / (OUTER_RADIUS - INNER_RADIUS);
        return EDGE_ALPHA * advanced * advanced * (3.0F - 2.0F * advanced);
    }

    static void render(int width, int height) {
        float bottom = height;
        if (width <= 0 || height <= 0) {
            return;
        }
        float halfWidth = width / 2.0F;
        float halfHeight = bottom / 2.0F;

        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_CURRENT_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_LIGHTING_BIT);
        try {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA,
                    GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
            GL11.glShadeModel(GL11.GL_SMOOTH);

            Tessellator tessellator = Tessellator.instance;
            tessellator.startDrawingQuads();
            for (int column = 0; column < COLUMNS; column++) {
                float x0 = width * column / (float)COLUMNS;
                float x1 = width * (column + 1) / (float)COLUMNS;
                for (int row = 0; row < ROWS; row++) {
                    float y0 = bottom * row / (float)ROWS;
                    float y1 = bottom * (row + 1) / (float)ROWS;
                    corner(tessellator, x0, y1, halfWidth, halfHeight);
                    corner(tessellator, x1, y1, halfWidth, halfHeight);
                    corner(tessellator, x1, y0, halfWidth, halfHeight);
                    corner(tessellator, x0, y0, halfWidth, halfHeight);
                }
            }
            tessellator.draw();
        } finally {
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            GL11.glPopAttrib();
        }
    }

    private static void corner(Tessellator tessellator, float x, float y,
                               float halfWidth, float halfHeight) {
        float alpha = shadeAt(
                (x - halfWidth) / halfWidth, (y - halfHeight) / halfHeight);
        tessellator.setColorRGBA_F(0.0F, 0.0F, 0.0F, alpha);
        tessellator.addVertex(x, y, 0.0D);
    }
}
