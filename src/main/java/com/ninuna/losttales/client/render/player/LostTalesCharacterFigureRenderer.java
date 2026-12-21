package com.ninuna.losttales.client.render.player;

import com.ninuna.losttales.character.registry.CharacterBodyModelDefinition;
import com.ninuna.losttales.character.registry.CharacterBodyModelRegistry;
import com.ninuna.losttales.character.sync.CharacterAppearance;
import com.ninuna.losttales.client.skin.LostTalesAccountSkins;
import com.ninuna.losttales.config.LostTalesConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// Rendered without an entity. Nothing in ModelBiped.setRotationAngles reads one, and our additions
// only check instanceof.
public final class LostTalesCharacterFigureRenderer {

    private static final float MODEL_UNIT = 0.0625F;
    private static final float MODEL_HEIGHT_UNITS = 32.0F;
    private static final float FEET_LIFT = -24.0F * MODEL_UNIT - 0.0078125F;
    private static final float DEPTH = 50.0F;
    private static final float FACING_VIEWER_YAW = 180.0F;

    private static final Map<String, ModelBiped> MODELS =
            new HashMap<String, ModelBiped>();

    private LostTalesCharacterFigureRenderer() {}

    public static boolean drawPosedFigure(Minecraft minecraft, UUID ownerId,
                                          CharacterAppearance appearance,
                                          float centerX, float feetY,
                                          float scale, float yaw, float pitch,
                                          float headYaw, float headPitch,
                                          float brightness, float alpha) {
        if (minecraft == null || appearance == null || scale <= 0.0F
                || alpha <= 0.0F) {
            return false;
        }
        try {
            ResolvedPlayerAppearance resolved =
                    PlayerAppearanceResolver.resolve(ownerId, appearance);
            if (resolved == null) {
                return false;
            }
            ResourceLocation texture = resolved.usesAccountSkin()
                    ? LostTalesAccountSkins.forAccount(minecraft, ownerId)
                            .getTexture()
                    : resolved.getTexture();
            if (texture == null) {
                return false;
            }
            ModelBiped model = modelFor(resolved, resolved.getArmsId());
            if (model == null) {
                return false;
            }
            draw(minecraft, model, texture, centerX, feetY, scale, yaw,
                    pitch, headYaw, headPitch, brightness, alpha);
            return true;
        } catch (RuntimeException unavailable) {
            // A figure is never worth a crash, so the stage just stays empty.
            return false;
        }
    }

    private static void draw(Minecraft minecraft, ModelBiped model,
                             ResourceLocation texture, float centerX,
                             float feetY, float scale, float yaw, float pitch,
                             float headYaw, float headPitch, float brightness,
                             float alpha) {
        OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        boolean lightmap = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GL11.glEnable(GL11.GL_COLOR_MATERIAL);
        // The lights are set up here, facing the screen. GuiInventory turns them 135 degrees, which
        // leaves a figure facing the viewer nearly unlit.
        RenderHelper.enableGUIStandardItemLighting();
        boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(centerX, feetY, DEPTH);
            GL11.glScalef(-scale, scale, scale);
            GL11.glRotatef(180.0F, 0.0F, 0.0F, 1.0F);

            if (pitch != 0.0F) {
                GL11.glTranslatef(0.0F, MODEL_HEIGHT_UNITS * MODEL_UNIT / 2.0F, 0.0F);
                GL11.glRotatef(pitch, 1.0F, 0.0F, 0.0F);
                GL11.glTranslatef(0.0F, -MODEL_HEIGHT_UNITS * MODEL_UNIT / 2.0F, 0.0F);
            }
            GL11.glRotatef(FACING_VIEWER_YAW + yaw, 0.0F, 1.0F, 0.0F);
            GL11.glEnable(GL12.GL_RESCALE_NORMAL);
            GL11.glScalef(-1.0F, -1.0F, 1.0F);
            GL11.glTranslatef(0.0F, FEET_LIFT, 0.0F);

            // Only RendererLivingEntity clears isChild. If it stays set, vanilla draws a half-size
            // body and our render() hands everything back to vanilla.
            model.isChild = false;
            if (model instanceof LostTalesPlayerModel) {
                ((LostTalesPlayerModel)model).setOverlaysVisible(
                        LostTalesConfig.showSkinOverlays);
            }
            // The model's faces need to sort against each other.
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            float shade = Math.min(1.0F, brightness);
            GL11.glColor4f(shade, shade, shade, Math.min(1.0F, alpha));
            minecraft.getTextureManager().bindTexture(texture);
            model.render(null, 0.0F, 0.0F, 0.0F, headYaw, headPitch, MODEL_UNIT);
        } finally {
            GL11.glPopMatrix();
            GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
            if (!depthTest) {
                GL11.glDisable(GL11.GL_DEPTH_TEST);
            }
            RenderHelper.disableStandardItemLighting();
            GL11.glDisable(GL12.GL_RESCALE_NORMAL);
            GL11.glDisable(GL11.GL_COLOR_MATERIAL);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            if (lightmap) {
                OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
                GL11.glEnable(GL11.GL_TEXTURE_2D);
                OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
            }
        }
    }

    private static synchronized ModelBiped modelFor(
            ResolvedPlayerAppearance resolved, String armsId) {
        String key = resolved.getModelId() + '|' + resolved.getLayout()
                + '|' + armsId + '|' + resolved.getChestTypeId();
        ModelBiped model = MODELS.get(key);
        if (model == null) {
            CharacterBodyModelDefinition definition =
                    CharacterBodyModelRegistry.get(resolved.getModelId());
            model = LostTalesPlayerBodyModelFactory.createMainModel(
                    definition, resolved.getLayout(), armsId,
                    resolved.getChestTypeId());
            if (model == null) {
                return null;
            }
            MODELS.put(key, model);
        }
        return model;
    }

    public static synchronized void clear() {
        MODELS.clear();
    }
}
