package com.ninuna.losttales.client.render.player;

import com.ninuna.losttales.character.registry.CharacterSkinDefinition;
import com.ninuna.losttales.character.registry.CharacterSkinRegistry;
import com.ninuna.losttales.client.skin.LostTalesAccountSkins;
import com.ninuna.losttales.character.sync.CharacterAppearance;
import com.ninuna.losttales.client.character.ClientCharacterAppearanceCache;
import com.ninuna.losttales.gui.style.LostTalesDisplayPixels;
import com.ninuna.losttales.gui.style.LostTalesUiCornerCut;
import com.ninuna.losttales.gui.style.LostTalesUiFlatLayers;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.resources.SkinManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

// LOTR textures keep hair and beards on an extended headwear cube, not the 64x32 hat layer. Heads
// snap to the display grid so the headwear texels don't shuffle while scrolling.
public final class LostTalesCharacterHeadIconRenderer {

    private static final ResourceLocation DEFAULT_PLAYER_SKIN =
            new ResourceLocation("textures/entity/steve.png");
    private static final float OUTER_LAYER_SCALE = 1.25F;

    private static LostTalesUiCornerCut cut = LostTalesUiCornerCut.NONE;
    private static float shiftX;
    private static float shiftY;
    private static final float[] SHIFT = new float[2];

    private static final Map<UUID, ResourceLocation> ACCOUNT_SKINS =
            new ConcurrentHashMap<UUID, ResourceLocation>();
    private static final Set<UUID> REQUESTED_ACCOUNT_SKINS =
            java.util.Collections.newSetFromMap(
                    new ConcurrentHashMap<UUID, Boolean>());
    private static final Map<String, float[]> NPC_TEXTURE_SIZES =
            new ConcurrentHashMap<String, float[]>();

    private LostTalesCharacterHeadIconRenderer() {}

    public static boolean drawHead(Minecraft minecraft,
                                   UUID ownerId,
                                   float x,
                                   float y,
                                   float size,
                                   float brightness,
                                   float alpha) {
        ResolvedHead head = resolveConfiguredHead(ownerId);
        if (head == null) {
            head = resolveAccountHead(minecraft, ownerId);
        }
        return drawResolvedHead(
                minecraft, head, x, y, size, brightness, alpha);
    }

    public static boolean drawSnapshotHead(Minecraft minecraft,
                                           UUID ownerId,
                                           String skinId,
                                           float x,
                                           float y,
                                           float size,
                                           float brightness,
                                           float alpha) {
        return drawResolvedHead(minecraft,
                resolveSnapshotHead(minecraft, ownerId, skinId),
                x, y, size, brightness, alpha);
    }

    public static boolean drawAccountHead(Minecraft minecraft,
                                          UUID ownerId,
                                          float x,
                                          float y,
                                          float size,
                                          float brightness,
                                          float alpha) {
        return drawResolvedHead(minecraft,
                resolveAccountHead(minecraft, ownerId),
                x, y, size, brightness, alpha);
    }

    public static boolean drawTintedAccountHeadBase(
            Minecraft minecraft, UUID ownerId,
            float x, float y, float size,
            float red, float green, float blue, float alpha) {
        return drawResolvedHead(minecraft,
                resolveAccountHead(minecraft, ownerId),
                x, y, size, red, green, blue, alpha, false);
    }

    public static boolean drawTintedSnapshotHeadBase(
            Minecraft minecraft, UUID ownerId, String skinId,
            float x, float y, float size,
            float red, float green, float blue, float alpha) {
        return drawResolvedHead(minecraft,
                resolveSnapshotHead(minecraft, ownerId, skinId),
                x, y, size, red, green, blue, alpha, false);
    }

    public static boolean drawNpcHead(Minecraft minecraft,
                                      String texturePath,
                                      float x,
                                      float y,
                                      float size,
                                      float brightness,
                                      float alpha) {
        return drawNpcHead(minecraft, texturePath, x, y, size,
                brightness, brightness, brightness, alpha, true);
    }

    public static boolean drawTintedNpcHeadBase(
            Minecraft minecraft, String texturePath,
            float x, float y, float size,
            float red, float green, float blue, float alpha) {
        return drawNpcHead(minecraft, texturePath, x, y, size,
                red, green, blue, alpha, false);
    }

    private static boolean drawNpcHead(Minecraft minecraft,
                                       String texturePath,
                                       float x,
                                       float y,
                                       float size,
                                       float red,
                                       float green,
                                       float blue,
                                       float alpha,
                                       boolean drawFeatures) {
        if (minecraft == null || texturePath == null
                || texturePath.length() == 0 || size <= 0.0F
                || alpha <= 0.0F) {
            return false;
        }
        LostTalesDisplayPixels.snapShift(x, y, SHIFT);
        x += SHIFT[0];
        y += SHIFT[1];
        shiftX = SHIFT[0];
        shiftY = SHIFT[1];
        try {
            ResourceLocation location = new ResourceLocation(texturePath);
            float[] dimensions = measureNpcTexture(minecraft, location);
            float imageWidth = dimensions[0];
            float imageHeight = dimensions[1];
            // 64 is the biped reference width the 8x8 face is defined against.
            float unit = imageWidth / 64.0F;
            minecraft.getTextureManager().bindTexture(location);
            // Vanilla's drawRect may have turned blending off, and a half-transparent head would
            // draw solid.
            GL11.glEnable(GL11.GL_BLEND);
            OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA,
                    GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
            GL11.glColor4f(
                    Math.min(1.0F, red), Math.min(1.0F, green),
                    Math.min(1.0F, blue), Math.min(1.0F, alpha));
            drawTexturedQuad(
                    x, y, size, size,
                    8.0F * unit, 8.0F * unit,
                    8.0F * unit, 8.0F * unit,
                    imageWidth, imageHeight);
            LostTalesUiFlatLayers.nextLayer();
            if (drawFeatures && imageHeight >= imageWidth) {
                float outerSize = size * OUTER_LAYER_SCALE;
                float outerOffset = (outerSize - size) * 0.5F;
                drawNpcExtendedOverlay(x - outerOffset, y - outerOffset,
                        outerSize, unit, imageWidth, imageHeight);
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        } finally {
            shiftX = 0.0F;
            shiftY = 0.0F;
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private static void drawNpcExtendedOverlay(float x, float y,
                                               float size, float unit,
                                               float imageWidth,
                                               float imageHeight) {
        drawTexturedQuad(
                x, y, size, size,
                8.0F * unit, 40.0F * unit,
                8.0F * unit, 8.0F * unit,
                imageWidth, imageHeight);
    }

    private static float[] measureNpcTexture(Minecraft minecraft,
                                             ResourceLocation location) {
        float[] cached = NPC_TEXTURE_SIZES.get(location.toString());
        if (cached != null) {
            return cached;
        }
        float[] measured = new float[] {64.0F, 32.0F};
        java.io.InputStream stream = null;
        try {
            stream = minecraft.getResourceManager()
                    .getResource(location).getInputStream();
            java.awt.image.BufferedImage image =
                    javax.imageio.ImageIO.read(stream);
            if (image != null && image.getWidth() > 0
                    && image.getHeight() > 0) {
                measured = new float[] {
                        image.getWidth(), image.getHeight()};
            }
        } catch (Throwable ignored) {
            // Unreadable textures fall back to the classic 64x32 layout.
        } finally {
            if (stream != null) {
                try {
                    stream.close();
                } catch (java.io.IOException ignored) {
                }
            }
        }
        NPC_TEXTURE_SIZES.put(location.toString(), measured);
        return measured;
    }

    public static void rememberAccountSkin(
            Minecraft minecraft, final UUID ownerId,
            String accountName) {
        if (minecraft == null || ownerId == null
                || accountName == null || accountName.length() == 0
                || ACCOUNT_SKINS.containsKey(ownerId)
                || !REQUESTED_ACCOUNT_SKINS.add(ownerId)) {
            return;
        }
        try {
            minecraft.func_152342_ad().func_152790_a(
                    new GameProfile(ownerId, accountName),
                    new SkinManager.SkinAvailableCallback() {
                        @Override
                        public void func_152121_a(
                                MinecraftProfileTexture.Type type,
                                ResourceLocation location) {
                            if (type == MinecraftProfileTexture.Type.SKIN
                                    && location != null) {
                                ACCOUNT_SKINS.put(ownerId, location);
                            }
                        }
                    }, true);
        } catch (RuntimeException ignored) {
            REQUESTED_ACCOUNT_SKINS.remove(ownerId);
        }
    }

    public static void beginCorner(LostTalesUiCornerCut corner) {
        cut = corner == null ? LostTalesUiCornerCut.NONE : corner;
    }

    public static void endCorner() {
        cut = LostTalesUiCornerCut.NONE;
    }

    public static void clearAccountSkinCache() {
        ACCOUNT_SKINS.clear();
        REQUESTED_ACCOUNT_SKINS.clear();
    }

    private static ResolvedHead resolveConfiguredHead(UUID ownerId) {
        CharacterAppearance appearance =
                ClientCharacterAppearanceCache.getAuthoritative(ownerId);
        return appearance == null
                ? null : resolveConfiguredHead(appearance.getSkinId());
    }

    private static ResolvedHead resolveConfiguredHead(String skinId) {
        CharacterSkinDefinition configured =
                CharacterSkinRegistry.get(skinId);
        if (configured == null || configured.isAccountSkin()) {
            return null;
        }
        return new ResolvedHead(
                new ResourceLocation(configured.getTextureLocation()),
                CharacterHeadIconLayout.forConfiguredRace(
                        configured.getRaceId()));
    }

    static ResolvedHead resolveSnapshotHead(
            Minecraft minecraft, UUID ownerId, String skinId) {
        ResolvedHead configured = resolveConfiguredHead(skinId);
        return configured == null
                ? resolveAccountHead(minecraft, ownerId) : configured;
    }

    static ResolvedHead resolveAccountHead(
            Minecraft minecraft, UUID ownerId) {
        if (minecraft != null && minecraft.theWorld != null
                && minecraft.theWorld.playerEntities != null
                && ownerId != null) {
            for (Object value : minecraft.theWorld.playerEntities) {
                if (value instanceof AbstractClientPlayer) {
                    AbstractClientPlayer player = (AbstractClientPlayer) value;
                    if (ownerId.equals(player.getUniqueID())) {
                        ResourceLocation skin =
                                LostTalesAccountSkins.resolve(player).getTexture();
                        if (skin != null) {
                            ACCOUNT_SKINS.put(ownerId, skin);
                        }
                        return new ResolvedHead(
                                skin == null ? DEFAULT_PLAYER_SKIN : skin,
                                CharacterHeadIconLayout.forAccountTexture(
                                        skin == null ? null : skin.getResourceDomain()));
                    }
                } else if (value instanceof EntityPlayer
                        && ownerId.equals(
                        ((EntityPlayer) value).getUniqueID())) {
                    break;
                }
            }
        }
        ResourceLocation cached = ownerId == null
                ? null : ACCOUNT_SKINS.get(ownerId);
        return new ResolvedHead(
                cached == null ? DEFAULT_PLAYER_SKIN : cached,
                CharacterHeadIconLayout.forAccountTexture(
                        cached == null ? null : cached.getResourceDomain()));
    }

    public static boolean drawTintedHead(Minecraft minecraft,
                                         UUID ownerId,
                                         float x,
                                         float y,
                                         float size,
                                         float red,
                                         float green,
                                         float blue,
                                         float alpha) {
        ResolvedHead head = resolveConfiguredHead(ownerId);
        if (head == null) {
            head = resolveAccountHead(minecraft, ownerId);
        }
        return drawResolvedHead(
                minecraft, head, x, y, size, red, green, blue, alpha);
    }

    private static boolean drawResolvedHead(Minecraft minecraft,
                                            ResolvedHead head,
                                            float x,
                                            float y,
                                            float size,
                                            float brightness,
                                            float alpha) {
        return drawResolvedHead(minecraft, head, x, y, size,
                brightness, brightness, brightness, alpha, true);
    }

    private static boolean drawResolvedHead(Minecraft minecraft,
                                            ResolvedHead head,
                                            float x,
                                            float y,
                                            float size,
                                            float red,
                                            float green,
                                            float blue,
                                            float alpha) {
        return drawResolvedHead(minecraft, head, x, y, size,
                red, green, blue, alpha, true);
    }

    static boolean drawResolvedHead(Minecraft minecraft,
                                    ResolvedHead head,
                                    float x,
                                    float y,
                                    float size,
                                    float red,
                                    float green,
                                    float blue,
                                    float alpha,
                                    boolean drawFeatures) {
        if (minecraft == null || head == null || size <= 0.0F
                || alpha <= 0.0F
                || (red <= 0.0F && green <= 0.0F && blue <= 0.0F)) {
            return false;
        }
        LostTalesDisplayPixels.snapShift(x, y, SHIFT);
        x += SHIFT[0];
        y += SHIFT[1];
        shiftX = SHIFT[0];
        shiftY = SHIFT[1];
        try {
            minecraft.getTextureManager().bindTexture(head.location);
            // Vanilla's drawRect may have turned blending off, and a half-transparent head would
            // draw solid.
            GL11.glEnable(GL11.GL_BLEND);
            OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA,
                    GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
            GL11.glColor4f(
                    Math.min(1.0F, red), Math.min(1.0F, green),
                    Math.min(1.0F, blue), Math.min(1.0F, alpha));
            CharacterHeadIconLayout layout = head.layout;
            drawTexturedQuad(
                    x, y, size, size,
                    layout.getFaceX(), layout.getFaceY(),
                    layout.getFaceSize(), layout.getFaceSize(),
                    64.0F, layout.getImageHeight());
            LostTalesUiFlatLayers.nextLayer();

            if (drawFeatures && (layout.getOverlayKind()
                    == CharacterHeadIconLayout.OverlayKind.MINECRAFT
                    || layout.getOverlayKind()
                    == CharacterHeadIconLayout.OverlayKind.LOTR_EXTENDED)) {
                float outerSize = size * OUTER_LAYER_SCALE;
                float outerOffset = (outerSize - size) * 0.5F;
                drawOuterOverlay(layout, x - outerOffset, y - outerOffset,
                        outerSize);
            } else if (drawFeatures && layout.getOverlayKind()
                    == CharacterHeadIconLayout.OverlayKind.LOTR_ORC_FEATURES) {
                drawOrcNose(x, y, size, layout.getImageHeight());
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        } finally {
            shiftX = 0.0F;
            shiftY = 0.0F;
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private static void drawOuterOverlay(CharacterHeadIconLayout layout,
                                         float x,
                                         float y,
                                         float size) {
        if (layout.getOverlayKind()
                == CharacterHeadIconLayout.OverlayKind.MINECRAFT) {
            drawTexturedQuad(
                    x, y, size, size,
                    40.0F, 8.0F, 8.0F, 8.0F,
                    64.0F, layout.getImageHeight());
        } else {
            drawLotrExtendedOverlay(x, y, size, layout.getFaceSize(),
                    layout.getImageHeight());
        }
    }

    private static void drawOrcNose(float x, float y, float size,
                                    float imageHeight) {
        float unit = size / 8.0F;
        drawTexturedQuad(
                x + 3.5F * unit, y + 4.0F * unit,
                unit, 2.0F * unit,
                15.0F, 18.0F, 1.0F, 2.0F,
                64.0F, imageHeight);
    }

    // Only the head's square. Some races have hair below the chin that would stretch in a square
    // portrait.
    private static void drawLotrExtendedOverlay(float x,
                                                float y,
                                                float size,
                                                float faceSize,
                                                float imageHeight) {
        drawTexturedQuad(
                x, y, size, size,
                8.0F, 40.0F, faceSize, faceSize,
                64.0F, imageHeight);
    }

    static void drawTexturedQuad(float x,
                                 float y,
                                 float width,
                                 float height,
                                 float textureX,
                                 float textureY,
                                 float textureWidth,
                                 float textureHeight,
                                 float imageWidth,
                                 float imageHeight) {
        drawTexturedQuad(x, y, width, height, textureX, textureY,
                textureWidth, textureHeight, imageWidth, imageHeight, false);
    }

    static void drawTexturedQuad(float x,
                                 float y,
                                 float width,
                                 float height,
                                 float textureX,
                                 float textureY,
                                 float textureWidth,
                                 float textureHeight,
                                 float imageWidth,
                                 float imageHeight,
                                 boolean mirrored) {
        double u0 = textureX / imageWidth;
        double u1 = (textureX + textureWidth) / imageWidth;
        if (mirrored) {
            double swap = u0;
            u0 = u1;
            u1 = swap;
        }
        double v0 = textureY / imageHeight;
        double v1 = (textureY + textureHeight) / imageHeight;
        LostTalesUiCornerCut corner = cut;
        if (corner.isNone()) {
            quad(x, y, x + width, y + height, u0, v0, u1, v1);
            return;
        }
        float right = x + width;
        float bottom = y + height;
        float firstBand = Math.min(bottom, corner.bandTop(0) + shiftY);
        if (firstBand > y) {
            quadPart(x, y, width, height, u0, v0, u1, v1,
                    x, y, right, firstBand);
        }
        for (int band = 0; band < corner.bands(); band++) {
            float top = Math.max(y, corner.bandTop(band) + shiftY);
            float end = band + 1 < corner.bands()
                    ? Math.min(bottom, corner.bandTop(band + 1) + shiftY)
                    : bottom;
            float kept = Math.min(right, corner.bandColumn(band) + shiftX);
            if (end > top && kept > x) {
                quadPart(x, y, width, height, u0, v0, u1, v1,
                        x, top, kept, end);
            }
        }
    }

    private static void quadPart(float x, float y, float width, float height,
                                 double u0, double v0, double u1, double v1,
                                 float left, float top, float right,
                                 float bottom) {
        quad(left, top, right, bottom,
                lerp(u0, u1, (left - x) / width),
                lerp(v0, v1, (top - y) / height),
                lerp(u0, u1, (right - x) / width),
                lerp(v0, v1, (bottom - y) / height));
    }

    private static double lerp(double from, double to, float share) {
        return from + (to - from) * share;
    }

    private static void quad(float left, float top, float right, float bottom,
                             double u0, double v0, double u1, double v1) {
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.addVertexWithUV(left, bottom, 0.0D, u0, v1);
        tessellator.addVertexWithUV(right, bottom, 0.0D, u1, v1);
        tessellator.addVertexWithUV(right, top, 0.0D, u1, v0);
        tessellator.addVertexWithUV(left, top, 0.0D, u0, v0);
        tessellator.draw();
    }

    static final class ResolvedHead {
        final ResourceLocation location;
        final CharacterHeadIconLayout layout;

        private ResolvedHead(ResourceLocation location,
                             CharacterHeadIconLayout layout) {
            this.location = location;
            this.layout = layout;
        }
    }
}
