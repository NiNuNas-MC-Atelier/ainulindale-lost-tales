package com.ninuna.losttales.gui.style;

import com.ninuna.losttales.client.render.LostTalesSilhouetteRenderState;
import java.nio.FloatBuffer;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.IItemRenderer;
import net.minecraftforge.client.MinecraftForgeClient;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

// Vanilla item rendering is fixed at 16 pixels, so the icon is scaled on the matrix.
// RenderItem resets the vertex alpha everywhere, so the fade goes through the texture environment.
// Cube blocks turn blending off, so they're posed like vanilla but drawn here.
// The shadow writes no depth, or its copy one pixel down and right would cover the block's right
// side.
public final class LostTalesUiItemIcon {
    private static final float VANILLA_ICON_SIZE = 16.0F;
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    // Vanilla's own is private.
    private static final RenderBlocks BLOCK_RENDERER = new RenderBlocks();
    private static final float EFFECT_PASS_Z = 50.0F;

    private LostTalesUiItemIcon() {}

    public static void draw(Minecraft minecraft, ItemStack stack,
                     float x, float y, float size, int alpha) {
        drawInternal(minecraft, stack, x, y, size, alpha, false);
    }

    public static void drawShadow(Minecraft minecraft, ItemStack stack,
                           float x, float y, float size,
                           int shadowRgb, int alpha) {
        LostTalesSilhouetteRenderState.begin(shadowRgb);
        try {
            drawInternal(minecraft, stack, x, y, size, alpha, true);
        } finally {
            LostTalesSilhouetteRenderState.end();
        }
    }

    private static void drawInternal(Minecraft minecraft, ItemStack stack,
                                     float x, float y, float size,
                                     int alpha, boolean shadow) {
        if (minecraft == null || stack == null || stack.getItem() == null
                || size <= 0.0F || alpha <= 3 || minecraft.fontRenderer == null) {
            return;
        }
        RenderItem renderer = RenderItem.getInstance();
        float scale = size / VANILLA_ICON_SIZE;
        int opacity = Math.min(255, alpha);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_LIGHTING_BIT
                | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT
                | GL11.GL_VIEWPORT_BIT);
        GL11.glPushMatrix();
        try {
            // The lamps are aimed in the plain screen frame like the hotbar's. Inside the chat's
            // scales they would lean.
            GL11.glPushMatrix();
            GL11.glLoadIdentity();
            RenderHelper.enableGUIStandardItemLighting();
            GL11.glPopMatrix();
            GL11.glTranslatef(x, y, 0.0F);
            matchDepthToScaleAcross();
            GL11.glScalef(scale, scale, scale);
            GL11.glEnable(GL11.GL_NORMALIZE);
            GL11.glEnable(GL11.GL_BLEND);
            boolean holes = squeezeDepth();
            if (shadow) {
                if (holes) {
                    GL11.glEnable(GL11.GL_DEPTH_TEST);
                    GL11.glDepthMask(false);
                } else {
                    GL11.glDisable(GL11.GL_DEPTH_TEST);
                }
            } else {
                GL11.glEnable(GL11.GL_DEPTH_TEST);
                GL11.glDepthMask(true);
            }
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            LostTalesSilhouetteRenderState.beginConstantAlpha(
                    opacity / 255.0F);
            try {
                if (!shadow && opacity == 255) {
                    // Full strength: vanilla's own pass, glint and any mod renderer included.
                    renderer.renderItemAndEffectIntoGUI(minecraft.fontRenderer,
                            minecraft.getTextureManager(), stack, 0, 0);
                } else if (!shadow && hasCustomRenderer(stack)) {
                    renderer.renderItemAndEffectIntoGUI(minecraft.fontRenderer,
                            minecraft.getTextureManager(), stack, 0, 0);
                } else if (rendersAsCube(stack)) {
                    drawCube(minecraft, stack, renderer.zLevel + EFFECT_PASS_Z);
                } else {
                    // The glint is additive and keyed on inverse alpha, so it would brighten as the
                    // line fades. Fading icons and shadows go without.
                    renderer.renderItemIntoGUI(minecraft.fontRenderer,
                            minecraft.getTextureManager(), stack, 0, 0, false);
                }
            } finally {
                LostTalesSilhouetteRenderState.endConstantAlpha();
            }
        } catch (RuntimeException ignored) {
            // A broken modded item renderer must not take the chat down.
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    // The chat's matrices scale across the screen but not depth, so a block drawn in them would
    // tilt its faces against the lamps.
    private static void matchDepthToScaleAcross() {
        MATRIX.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
        float across = (float)Math.sqrt(MATRIX.get(0) * MATRIX.get(0)
                + MATRIX.get(1) * MATRIX.get(1)
                + MATRIX.get(2) * MATRIX.get(2));
        float depth = (float)Math.sqrt(MATRIX.get(8) * MATRIX.get(8)
                + MATRIX.get(9) * MATRIX.get(9)
                + MATRIX.get(10) * MATRIX.get(10));
        if (across > 0.0F && depth > 0.0F) {
            GL11.glScalef(1.0F, 1.0F, across / depth);
        }
    }

    // A mod's inventory renderer wins, as in vanilla.
    private static boolean hasCustomRenderer(ItemStack stack) {
        return MinecraftForgeClient.getItemRenderer(stack,
                IItemRenderer.ItemRenderType.INVENTORY) != null;
    }

    // Vanilla's own test for drawing an item block as a cube.
    private static boolean rendersAsCube(ItemStack stack) {
        if (stack.getItemSpriteNumber() != 0) {
            return false;
        }
        Block block = Block.getBlockFromItem(stack.getItem());
        return block != null
                && RenderBlocks.renderItemIn3d(block.getRenderType());
    }

    // Same pose as RenderItem, so it looks like it does in a slot. Blending on so the whole cube
    // fades.
    private static void drawCube(Minecraft minecraft, ItemStack stack,
                                 float z) {
        Block block = Block.getBlockFromItem(stack.getItem());
        minecraft.getTextureManager().bindTexture(
                TextureMap.locationBlocksTexture);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glAlphaFunc(GL11.GL_GREATER, 0.1F);
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA,
                GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        // Only the three facing sides, or the far ones would show through.
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(-2.0F, 3.0F, -3.0F + z);
            GL11.glScalef(10.0F, 10.0F, 10.0F);
            GL11.glTranslatef(1.0F, 0.5F, 1.0F);
            GL11.glScalef(1.0F, 1.0F, -1.0F);
            GL11.glRotatef(210.0F, 1.0F, 0.0F, 0.0F);
            GL11.glRotatef(45.0F, 0.0F, 1.0F, 0.0F);
            int tint = stack.getItem().getColorFromItemStack(stack, 0);
            GL11.glColor4f((tint >> 16 & 255) / 255.0F,
                    (tint >> 8 & 255) / 255.0F, (tint & 255) / 255.0F, 1.0F);
            GL11.glRotatef(-90.0F, 0.0F, 1.0F, 0.0F);
            BLOCK_RENDERER.useInventoryTint = true;
            BLOCK_RENDERER.renderBlockAsItem(block, stack.getItemDamage(),
                    1.0F);
        } finally {
            GL11.glPopMatrix();
        }
    }

    public static final int ICON_TEXELS = 16;

    public static final int ITEM_OVERFLOW = 1;

    // The count nearest the box, with ties going to the smaller one. If that's too big, the largest
    // that fits. Zero when not even one fits. 16 texels in a 10 pixel box: half size at GUI scale
    // 2, one and a third at 3.
    public static int wholePixelsPerTexel(double box, double room, int texels) {
        if (texels <= 0 || box <= 0.0D) {
            return 0;
        }
        int lower = (int)Math.floor(box / texels + 1.0E-6D);
        int upper = lower + 1;
        int nearest = upper * texels - box < box - lower * texels
                ? upper : lower;
        if (nearest * texels > room + 1.0E-6D) {
            nearest = lower;
        }
        return Math.max(0, nearest);
    }

    // Drawn at whole display pixels per texel from a grid origin, so its pixel art stays crisp like
    // the emoji. Only where not even one pixel per texel fits, like GUI scale 1, is it squeezed
    // into the box.
    public static void drawFitted(Minecraft minecraft, ItemStack stack,
                         float boxX, float boxY, float size, int alpha,
                         boolean silhouette) {
        if (minecraft == null || stack == null || size <= 0.0F) {
            return;
        }
        FloatBuffer matrix = BufferUtils.createFloatBuffer(16);
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, matrix);
        float scaleX = matrix.get(0);
        float scaleY = matrix.get(5);
        float shiftX = matrix.get(12);
        float shiftY = matrix.get(13);
        if (scaleX <= 0.0F || scaleY <= 0.0F) {
            return;
        }
        int factor = LostTalesDisplayPixels.scaleFactor();
        double unit = factor * scaleX;
        int ratio = wholePixelsPerTexel(size * unit,
                (size + 2 * ITEM_OVERFLOW) * unit, ICON_TEXELS);
        float drawn = ratio <= 0 ? size : (float)(ratio * ICON_TEXELS / unit);
        double originX = LostTalesDisplayPixels.floor(
                scaleX * boxX + shiftX + (size - drawn) / 2.0D * scaleX);
        double originY = LostTalesDisplayPixels.floor(
                scaleY * boxY + shiftY + (size - drawn) / 2.0D * scaleY);
        float x = (float)((originX - shiftX) / scaleX);
        float y = (float)((originY - shiftY) / scaleY);
        if (silhouette) {
            LostTalesUiItemIcon.drawShadow(minecraft, stack, x, y, drawn,
                    LostTalesUiInk.SHADOW, alpha);
        } else {
            LostTalesUiItemIcon.draw(minecraft, stack, x, y, drawn, alpha);
        }
    }

    public static void drawFitted(Minecraft minecraft, ItemStack stack,
                         float boxX, float boxY, float size, int alpha) {
        int shadow = LostTalesUiInk.shadowAlpha(alpha);
        if (shadow > 0) {
            drawFitted(minecraft, stack, boxX + LostTalesUiInk.SHADOW_OFFSET,
                    boxY + LostTalesUiInk.SHADOW_OFFSET, size, shadow,
                    true);
        }
        drawFitted(minecraft, stack, boxX, boxY, size, alpha, false);
    }

    private static double slabNear = Double.NaN;
    private static double slabFar = Double.NaN;

    public static void squeezeDepthInto(double near, double far) {
        slabNear = near;
        slabFar = far;
    }

    public static void releaseDepth() {
        slabNear = Double.NaN;
        slabFar = Double.NaN;
    }

    private static boolean squeezeDepth() {
        if (Double.isNaN(slabNear)) {
            return false;
        }
        GL11.glDepthRange(slabNear, slabFar);
        return true;
    }
}
