package com.ninuna.losttales.client.mapmarker;

import com.ninuna.losttales.client.motion.Motions;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.Arrays;
import lotr.client.gui.LOTRGuiMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class LostTalesMapDecorationRenderer {
    private static final float[] VISIBLE_COVERAGE = new float[2];
    private static final float[] SITE_ANCHOR = new float[2];
    private static final class Scattered {
        private static final int BROAD = 0;
        private static final int SHORE = 1;
        private static final int COASTAL_WATER = 2;
        private final LostTalesMapDecorationSprite sprite;
        private final LostTalesMapTerrain terrain;
        private final int probeRadius;
        private final int placement;
        private final float cell;
        private final float density;
        private final float clusterSize;
        private final float drift;
        private final boolean shadow;
        private final int channel;
        private final LostTalesMapDecorationSites sites =
                new LostTalesMapDecorationSites();
        private final LostTalesMapDecorationSites.SiteRule rule;

        private Scattered(LostTalesMapDecorationSprite sprite,
                          LostTalesMapTerrain terrain, int probeRadius,
                          int placement, float cell, float density,
                          float clusterSize, float drift, boolean shadow,
                          int channel) {
            this.sprite = sprite;
            this.terrain = terrain;
            this.probeRadius = probeRadius;
            this.placement = placement;
            this.cell = cell;
            this.density = density;
            this.clusterSize = clusterSize;
            this.drift = drift;
            this.shadow = shadow;
            this.channel = channel;
            this.rule = new LostTalesMapDecorationSites.SiteRule() {
                @Override
                public boolean hasSite(int cellX, int cellY) {
                    return LostTalesMapDecorationPlacement.hasClusteredSite(
                            cellX, cellY, Scattered.this.channel,
                            Scattered.this.density, Scattered.this.cell,
                            Scattered.this.clusterSize);
                }

                @Override
                public void position(int cellX, int cellY, float[] result) {
                    result[0] = LostTalesMapDecorationPlacement.siteX(
                            cellX, cellY, Scattered.this.channel,
                            Scattered.this.cell, SITE_JITTER);
                    result[1] = LostTalesMapDecorationPlacement.siteY(
                            cellX, cellY, Scattered.this.channel,
                            Scattered.this.cell, SITE_JITTER);
                }

                @Override
                public boolean isGround(float mapX, float mapY) {
                    return Scattered.this.isSite((int)mapX, (int)mapY);
                }
            };
        }

        private boolean isSite(int mapX, int mapY) {
            if (this.placement == SHORE) {
                return LostTalesMapDecorationPlacement.isShoreSite(
                        this.terrain, mapX, mapY, this.probeRadius);
            }
            if (this.placement == COASTAL_WATER) {
                float weight = LostTalesMapDecorationPlacement
                        .coastalWaterWeight(
                                this.terrain, mapX, mapY, this.probeRadius);
                return weight > 0.0F && LostTalesLotrMapAtmosphere.cellNoise(
                        mapX, mapY, this.channel + 31) < weight;
            }
            return LostTalesMapDecorationPlacement.isBroadSite(
                    this.terrain, mapX, mapY, this.probeRadius);
        }
    }

    private static final float FLOATING_MAX_ALPHA = 0.9F;
    private static final float SIZE_VARIATION = 0.16F;
    private static final float MAX_SITE_SCALE = 1.0F + SIZE_VARIATION;
    private static final float SHADOW_SHEAR_X = 0.7F;
    private static final float SHADOW_DROP_Y = 0.16F;
    private static final float SHADOW_ALPHA = 0.3F;
    private static final float FULL_LUMINANCE = 1.0F;
    private static final float STANDING_GAIN = 0.35F;
    private static final int CHANNEL_BASE = 4096;
    private static final int CHANNELS_PER_KIND = 64;
    private static final int CHANNEL_NAVIGABLE = CHANNEL_BASE - 2;

    private static final Scattered[] SCATTERED = {
            new Scattered(LostTalesMapDecorationSprite.WAVE,
                    LostTalesMapTerrain.OPEN_WATER, 84,
                    Scattered.COASTAL_WATER,
                    11.0F, 0.78F, 120.0F, 0.0F, false, CHANNEL_BASE),
            new Scattered(LostTalesMapDecorationSprite.TREE,
                    LostTalesMapTerrain.FOREST, 2, Scattered.BROAD,
                    11.0F, 0.8F, 120.0F, 0.0F, true,
                    CHANNEL_BASE + CHANNELS_PER_KIND),
            new Scattered(LostTalesMapDecorationSprite.MOUNTAIN,
                    LostTalesMapTerrain.MOUNTAIN, 2, Scattered.BROAD,
                    15.0F, 0.65F, 170.0F, 0.0F, true,
                    CHANNEL_BASE + CHANNELS_PER_KIND * 2),
            new Scattered(LostTalesMapDecorationSprite.SHIP,
                    LostTalesMapTerrain.NAVIGABLE_WATER, 3, Scattered.SHORE,
                    30.0F, 0.5F, 240.0F, 6.0F, false,
                    CHANNEL_BASE + CHANNELS_PER_KIND * 3),
            new Scattered(LostTalesMapDecorationSprite.SHIP,
                    LostTalesMapTerrain.OPEN_WATER, 3, Scattered.BROAD,
                    150.0F, 0.1F, 900.0F, 6.0F, false,
                    CHANNEL_BASE + CHANNELS_PER_KIND * 4)
    };
    private static final float SITE_JITTER = 0.42F;

    // Worked out from the world clock, so it's the same on every client. With animations off, the
    // ship stays put.
    private static final float SHIP_DRIFT_RADIANS_PER_TICK = 0.0021F;
    private static final float TWO_PI = (float)(Math.PI * 2.0D);

    private LostTalesMapDecorationRenderer() {}

    public static void clearCache() {
        siteKeys = new long[SITE_CACHE_SLOTS];
        siteAnswers = new boolean[SITE_CACHE_SLOTS];
        for (int index = 0; index < SCATTERED.length; index++) {
            SCATTERED[index].sites.clear();
        }
        LostTalesMapTerrain.clear();
        spriteCount = 0;
        spriteFields = new float[INITIAL_SPRITE_CAPACITY * SPRITE_STRIDE];
        spriteArt = new LostTalesMapDecorationSprite[
                INITIAL_SPRITE_CAPACITY];
        spriteOrder = new long[INITIAL_SPRITE_CAPACITY];
        shadowCount = 0;
        shadowFields = new float[INITIAL_SPRITE_CAPACITY * SHADOW_STRIDE];
        shadowArt = new LostTalesMapDecorationSprite[
                INITIAL_SPRITE_CAPACITY];
    }

    static void render(LOTRGuiMap gui, long worldTime,
                       float posX, float posY, float zoomScale,
                       int viewportXMin, int viewportXMax,
                       int viewportYMin, int viewportYMax) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.getTextureManager() == null
                || !(zoomScale > 0.0F)
                || !LostTalesMapTerrain.isMapImageReady()) {
            return;
        }
        float centerX = (viewportXMin + viewportXMax) * 0.5F;
        float centerY = (viewportYMin + viewportYMax) * 0.5F;
        LostTalesLotrMapRotation.visibleCoverage(
                viewportXMax - viewportXMin, viewportYMax - viewportYMin,
                LostTalesLotrMapRotation.degreesOf(gui),
                LostTalesLotrMapRotation.leanOf(gui), VISIBLE_COVERAGE);
        float reachX = VISIBLE_COVERAGE[0] * 0.5F / zoomScale;
        float reachY = VISIBLE_COVERAGE[1] * 0.5F / zoomScale;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_CURRENT_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_TEXTURE_BIT);
        boolean clipped = LostTalesLotrMapLayout.beginViewportClip(
                viewportXMin, viewportXMax, viewportYMin, viewportYMax);
        try {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA,
                    GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
            spriteCount = 0;
            shadowCount = 0;
            frameLeanSine = LostTalesLotrMapRotation.leanSine(gui);
            for (int index = 0; index < SCATTERED.length; index++) {
                collectScattered(gui, SCATTERED[index], worldTime,
                        posX, posY, zoomScale, centerX, centerY,
                        reachX, reachY,
                        viewportXMin, viewportXMax,
                        viewportYMin, viewportYMax);
            }
            flushShadows(minecraft);
            flushSprites(minecraft);
        } catch (Throwable ignored) {
            // Decoration matters least, since the map itself is already drawn.
        } finally {
            spriteCount = 0;
            shadowCount = 0;
            LostTalesLotrMapLayout.endViewportClip(clipped);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            GL11.glPopAttrib();
        }
    }

    private static void collectScattered(
            LOTRGuiMap gui, Scattered kind,
            long worldTime, float posX, float posY, float zoomScale,
            float centerX, float centerY, float reachX, float reachY,
            int viewportXMin, int viewportXMax,
            int viewportYMin, int viewportYMax) {
        float worldWidth = kind.sprite.getWorldWidth();
        if (kind.sprite.visibilityAlpha(maximumDrawnWidth(
                worldWidth, zoomScale)) <= 0.0F) {
            return;
        }
        LostTalesMapDecorationSites sites = kind.sites;
        sites.advance(kind.rule, kind.cell,
                mapImageWidth(), mapImageHeight());
        float worldHeight = kind.sprite.getWorldHeight();
        float margin = worldWidth + kind.drift;
        float minX = posX - reachX - margin;
        float maxX = posX + reachX + margin;
        float minY = posY - reachY - margin;
        float maxY = posY + reachY + margin;
        int found = sites.getCount();
        for (int index = 0; index < found; index++) {
            float mapX = sites.getX(index);
            float mapY = sites.getY(index);
            if (mapX < minX || mapX > maxX || mapY < minY || mapY > maxY) {
                continue;
            }
            collectScatteredSite(gui, kind,
                    sites.getCellX(index), sites.getCellY(index),
                    mapX, mapY, maximumAlpha(kind.sprite),
                    worldTime, posX, posY,
                    zoomScale, centerX, centerY,
                    worldWidth, worldHeight, SITE_ANCHOR,
                    viewportXMin, viewportXMax,
                    viewportYMin, viewportYMax);
        }
    }

    static float maximumAlpha(LostTalesMapDecorationSprite sprite) {
        return sprite != null && sprite.getStanding() > 0.0F
                ? 1.0F : FLOATING_MAX_ALPHA;
    }

    private static int mapImageWidth() {
        return LostTalesLotrMapRotation.mapImageWidth();
    }

    private static int mapImageHeight() {
        return LostTalesLotrMapRotation.mapImageHeight();
    }

    private static void collectScatteredSite(
            LOTRGuiMap gui, Scattered kind,
            int cellX, int cellY, float mapX, float mapY, float alpha,
            long worldTime, float posX, float posY, float zoomScale,
            float centerX, float centerY, float worldWidth, float worldHeight,
            float[] anchor, int viewportXMin, int viewportXMax,
            int viewportYMin, int viewportYMax) {
        boolean mirror = LostTalesMapDecorationPlacement.siteMirror(
                cellX, cellY, kind.channel);
        if (kind.drift > 0.0F && Motions.flourishes()) {
            float heading = LostTalesLotrMapAtmosphere.cellNoise(
                    cellX, cellY, kind.channel + 7) * TWO_PI;
            float phase = LostTalesLotrMapAtmosphere.cellNoise(
                    cellX, cellY, kind.channel + 8) * TWO_PI;
            float reach = navigableReach(mapX, mapY, heading, kind.drift);
            if (reach > 0.0F) {
                // Double, since years of ticks would make a float angle step visibly.
                double angle = worldTime * (double)SHIP_DRIFT_RADIANS_PER_TICK
                        + phase;
                float alongX = (float)Math.cos(heading);
                float alongY = (float)Math.sin(heading);
                float travelled = (float)Math.sin(angle) * reach;
                mapX += alongX * travelled;
                mapY += alongY * travelled;
                float speedX = alongX * (float)Math.cos(angle);
                if (speedX != 0.0F) {
                    mirror = speedX < 0.0F;
                }
            }
        }
        collectStanding(gui, kind.sprite, mapX, mapY,
                frameFor(kind, cellX, cellY, worldTime), alpha, mirror,
                LostTalesMapDecorationPlacement.siteScale(
                        cellX, cellY, kind.channel, SIZE_VARIATION),
                kind.shadow, posX, posY, zoomScale, centerX, centerY,
                worldWidth, worldHeight, anchor, viewportXMin, viewportXMax,
                viewportYMin, viewportYMax);
    }

    private static int frameFor(
            Scattered kind, int cellX, int cellY, long worldTime) {
        if (kind.sprite.isAnimated()) {
            return kind.sprite.frameAt(worldTime,
                    LostTalesMapDecorationPlacement.sitePhase(
                            cellX, cellY, kind.channel));
        }
        return LostTalesMapDecorationPlacement.siteVariant(
                cellX, cellY, kind.channel, kind.sprite.getVariants());
    }

    // Checked at both ends of the swell, so a ship either has room for its whole run or stays put.
    private static float navigableReach(
            float mapX, float mapY, float heading, float drift) {
        float alongX = (float)Math.cos(heading) * drift;
        float alongY = (float)Math.sin(heading) * drift;
        if (isNavigable(mapX + alongX, mapY + alongY)
                && isNavigable(mapX - alongX, mapY - alongY)
                && isNavigable(mapX + alongX * 0.5F, mapY + alongY * 0.5F)
                && isNavigable(mapX - alongX * 0.5F, mapY - alongY * 0.5F)) {
            return drift;
        }
        return 0.0F;
    }

    private static void collectStanding(
            LOTRGuiMap gui,
            LostTalesMapDecorationSprite sprite,
            float mapX, float mapY, int frame, float alpha, boolean mirror,
            float sizeScale, boolean shadow, float posX, float posY,
            float zoomScale, float centerX, float centerY,
            float worldWidth, float worldHeight,
            float[] anchor, int viewportXMin, int viewportXMax,
            int viewportYMin, int viewportYMax) {
        anchor[0] = (mapX - posX) * zoomScale + centerX;
        anchor[1] = (mapY - posY) * zoomScale + centerY;
        float depth = LostTalesLotrMapRotation.rotateAndProject(anchor, gui);
        float screenX = anchor[0];
        float screenY = anchor[1];
        float drawn = zoomScale * sizeScale * depth;
        float width = worldWidth * drawn;
        float visibility = sprite.visibilityAlpha(width);
        if (visibility <= 0.0F) {
            return;
        }
        float height = worldHeight * drawn;
        float left = screenX - width * 0.5F;
        float right = left + width;
        float stretch = standingStretch(sprite);
        float bottom = screenY + sprite.footOffset(height) * stretch;
        float top = bottom - height * stretch;
        if (right < viewportXMin || left > viewportXMax
                || bottom < viewportYMin || top > viewportYMax) {
            return;
        }
        alpha *= visibility;
        float uMin = (float)sprite.frameUMin(frame);
        float uMax = (float)sprite.frameUMax(frame);
        if (mirror) {
            float swap = uMin;
            uMin = uMax;
            uMax = swap;
        }
        int order = depthOf(screenY);
        if (shadow) {
            collectShadow(sprite, left, bottom, right, top, alpha,
                    uMin, uMax,
                    viewportXMin, viewportXMax,
                    viewportYMin, viewportYMax);
        }
        addQuad(sprite, left, bottom, right, bottom, right, top, left, top,
                alpha, FULL_LUMINANCE, uMin, uMax, order);
    }

    // Only a vertical scale, so every pixel stays crisp with nearest filtering.
    private static float standingStretch(
            LostTalesMapDecorationSprite sprite) {
        float standing = sprite.getStanding();
        if (standing <= 0.0F) {
            return 1.0F;
        }
        return 1.0F + STANDING_GAIN * standing * frameLeanSine;
    }

    private static void collectShadow(
            LostTalesMapDecorationSprite sprite,
            float left, float bottom, float right, float top, float alpha,
            float uMin, float uMax,
            int viewportXMin, int viewportXMax,
            int viewportYMin, int viewportYMax) {
        positionShadowQuad(left, bottom, right, top,
                frameLeanSine, SHADOW_QUAD);
        if (isOffViewport(SHADOW_QUAD, viewportXMin, viewportXMax,
                viewportYMin, viewportYMax)) {
            return;
        }
        addShadowQuad(sprite, SHADOW_QUAD[0], SHADOW_QUAD[1],
                SHADOW_QUAD[2], SHADOW_QUAD[3],
                SHADOW_QUAD[4], SHADOW_QUAD[5],
                SHADOW_QUAD[6], SHADOW_QUAD[7],
                alpha * SHADOW_ALPHA, uMin, uMax);
    }

    static void positionShadowQuad(
            float left, float bottom, float right, float top,
            float leanSine, float[] result) {
        if (result == null || result.length < 8) {
            return;
        }
        float height = Math.max(0.0F, bottom - top);
        float lean = Math.max(0.0F, Math.min(1.0F, leanSine));
        float shear = height * SHADOW_SHEAR_X * lean;
        float drop = height * SHADOW_DROP_Y * lean;
        result[0] = left;
        result[1] = bottom;
        result[2] = right;
        result[3] = bottom;
        result[4] = right + shear;
        result[5] = top + drop;
        result[6] = left + shear;
        result[7] = top + drop;
    }

    private static boolean isOffViewport(
            float[] quad, int viewportXMin, int viewportXMax,
            int viewportYMin, int viewportYMax) {
        float minX = Math.min(Math.min(quad[0], quad[2]),
                Math.min(quad[4], quad[6]));
        float maxX = Math.max(Math.max(quad[0], quad[2]),
                Math.max(quad[4], quad[6]));
        float minY = Math.min(Math.min(quad[1], quad[3]),
                Math.min(quad[5], quad[7]));
        float maxY = Math.max(Math.max(quad[1], quad[3]),
                Math.max(quad[5], quad[7]));
        return maxX < viewportXMin || minX > viewportXMax
                || maxY < viewportYMin || minY > viewportYMax;
    }

    // Parallel arrays that outlive the frame, so this render path makes no garbage.
    private static final int SPRITE_STRIDE = 12;
    // Scratch array so thousands of shadows don't make thousands of arrays. Only used on the render
    // thread.
    private static final float[] SHADOW_QUAD = new float[8];
    private static final int INITIAL_SPRITE_CAPACITY = 1024;
    private static final int SHADOW_STRIDE = 12;
    private static float[] shadowFields =
            new float[INITIAL_SPRITE_CAPACITY * SHADOW_STRIDE];
    private static LostTalesMapDecorationSprite[] shadowArt =
            new LostTalesMapDecorationSprite[INITIAL_SPRITE_CAPACITY];
    private static int shadowCount;
    private static float frameLeanSine;
    private static final int MAX_SPRITES = 1 << 16;
    private static float[] spriteFields =
            new float[INITIAL_SPRITE_CAPACITY * SPRITE_STRIDE];
    private static LostTalesMapDecorationSprite[] spriteArt =
            new LostTalesMapDecorationSprite[INITIAL_SPRITE_CAPACITY];
    private static long[] spriteOrder = new long[INITIAL_SPRITE_CAPACITY];
    private static int spriteCount;
    private static final int ORDER_INDEX_BITS = 20;
    private static final long ORDER_INDEX_MASK =
            (1L << ORDER_INDEX_BITS) - 1L;
    private static final float DEPTH_STEPS_PER_PIXEL = 8.0F;
    private static final float DEPTH_ORIGIN = 32768.0F;
    private static final int MAX_DEPTH = (1 << 21) - 1;

    private static void addShadowQuad(
            LostTalesMapDecorationSprite sprite,
            float x0, float y0, float x1, float y1,
            float x2, float y2, float x3, float y3, float alpha,
            float uMin, float uMax) {
        if (shadowCount >= MAX_SPRITES) {
            return;
        }
        int required = (shadowCount + 1) * SHADOW_STRIDE;
        if (required > shadowFields.length) {
            int capacity = Math.min(MAX_SPRITES, shadowArt.length * 2);
            shadowFields = Arrays.copyOf(shadowFields,
                    capacity * SHADOW_STRIDE);
            shadowArt = Arrays.copyOf(shadowArt, capacity);
        }
        int field = shadowCount * SHADOW_STRIDE;
        shadowFields[field] = x0;
        shadowFields[field + 1] = y0;
        shadowFields[field + 2] = x1;
        shadowFields[field + 3] = y1;
        shadowFields[field + 4] = x2;
        shadowFields[field + 5] = y2;
        shadowFields[field + 6] = x3;
        shadowFields[field + 7] = y3;
        shadowFields[field + 8] = alpha;
        shadowFields[field + 9] = 0.0F;
        shadowFields[field + 10] = uMin;
        shadowFields[field + 11] = uMax;
        shadowArt[shadowCount] = sprite;
        shadowCount++;
    }

    private static void addQuad(
            LostTalesMapDecorationSprite sprite,
            float x0, float y0, float x1, float y1,
            float x2, float y2, float x3, float y3,
            float alpha, float luminance, float uMin, float uMax,
            int depth) {
        if (spriteCount >= MAX_SPRITES) {
            return;
        }
        if (spriteCount >= spriteArt.length) {
            growSpriteBuffer();
        }
        int field = spriteCount * SPRITE_STRIDE;
        spriteFields[field] = x0;
        spriteFields[field + 1] = y0;
        spriteFields[field + 2] = x1;
        spriteFields[field + 3] = y1;
        spriteFields[field + 4] = x2;
        spriteFields[field + 5] = y2;
        spriteFields[field + 6] = x3;
        spriteFields[field + 7] = y3;
        spriteFields[field + 8] = alpha;
        spriteFields[field + 9] = luminance;
        spriteFields[field + 10] = uMin;
        spriteFields[field + 11] = uMax;
        spriteArt[spriteCount] = sprite;
        spriteOrder[spriteCount] =
                ((long)depth << ORDER_INDEX_BITS) | spriteCount;
        spriteCount++;
    }

    static int depthOf(float screenY) {
        int depth = (int)((screenY + DEPTH_ORIGIN) * DEPTH_STEPS_PER_PIXEL);
        return Math.max(0, Math.min(MAX_DEPTH, depth));
    }

    private static void growSpriteBuffer() {
        int capacity = Math.min(MAX_SPRITES, spriteArt.length * 2);
        float[] fields = new float[capacity * SPRITE_STRIDE];
        System.arraycopy(spriteFields, 0, fields, 0, spriteFields.length);
        spriteFields = fields;
        LostTalesMapDecorationSprite[] art =
                new LostTalesMapDecorationSprite[capacity];
        System.arraycopy(spriteArt, 0, art, 0, spriteArt.length);
        spriteArt = art;
        long[] order = new long[capacity];
        System.arraycopy(spriteOrder, 0, order, 0, spriteOrder.length);
        spriteOrder = order;
    }

    // Drawn furthest first across every kind, so a tree behind a mountain doesn't cut through it.
    // Batched by texture.
    private static void flushSprites(Minecraft minecraft) {
        if (spriteCount <= 0) {
            return;
        }
        Arrays.sort(spriteOrder, 0, spriteCount);
        Tessellator tessellator = Tessellator.instance;
        LostTalesMapDecorationSprite bound = null;
        boolean drawing = false;
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        try {
            for (int index = 0; index < spriteCount; index++) {
                int sprite = (int)(spriteOrder[index] & ORDER_INDEX_MASK);
                LostTalesMapDecorationSprite art = spriteArt[sprite];
                if (art != bound) {
                    if (drawing) {
                        tessellator.draw();
                    }
                    bind(minecraft, art);
                    bound = art;
                    tessellator.startDrawingQuads();
                    drawing = true;
                }
                emitQuad(tessellator, sprite * SPRITE_STRIDE);
            }
        } finally {
            if (drawing) {
                tessellator.draw();
            }
        }
    }

    private static void flushShadows(Minecraft minecraft) {
        if (shadowCount <= 0) {
            return;
        }
        Tessellator tessellator = Tessellator.instance;
        LostTalesMapDecorationSprite bound = null;
        boolean drawing = false;
        try {
            for (int index = 0; index < shadowCount; index++) {
                LostTalesMapDecorationSprite art = shadowArt[index];
                if (art != bound) {
                    if (drawing) {
                        tessellator.draw();
                    }
                    bind(minecraft, art);
                    bound = art;
                    tessellator.startDrawingQuads();
                    drawing = true;
                }
                int field = index * SHADOW_STRIDE;
                emitQuad(tessellator, shadowFields, field);
            }
        } finally {
            if (drawing) {
                tessellator.draw();
            }
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private static void emitQuad(Tessellator tessellator, int field) {
        emitQuad(tessellator, spriteFields, field);
    }

    private static void emitQuad(
            Tessellator tessellator, float[] fields, int field) {
        double uMin = fields[field + 10];
        double uMax = fields[field + 11];
        float luminance = fields[field + 9];
        tessellator.setColorRGBA_F(luminance, luminance, luminance,
                fields[field + 8]);
        tessellator.addVertexWithUV(fields[field],
                fields[field + 1], 0.0D, uMin, 1.0D);
        tessellator.addVertexWithUV(fields[field + 2],
                fields[field + 3], 0.0D, uMax, 1.0D);
        tessellator.addVertexWithUV(fields[field + 4],
                fields[field + 5], 0.0D, uMax, 0.0D);
        tessellator.addVertexWithUV(fields[field + 6],
                fields[field + 7], 0.0D, uMin, 0.0D);
    }

    private static void bind(
            Minecraft minecraft, LostTalesMapDecorationSprite sprite) {
        minecraft.getTextureManager().bindTexture(sprite.getTexture());
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D,
                GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D,
                GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
    }

    private static boolean isNavigable(float mapX, float mapY) {
        int pixelX = (int)mapX;
        int pixelY = (int)mapY;
        long key = siteKey(CHANNEL_NAVIGABLE, pixelX, pixelY);
        int slot = findSlot(key);
        if (siteKeys[slot] == key) {
            return siteAnswers[slot];
        }
        return remember(slot, key,
                LostTalesMapTerrain.NAVIGABLE_WATER.matches(pixelX, pixelY));
    }

    // Open addressing over flat arrays. A Map with boxed Long keys would make tens of thousands of
    // objects a frame. Key zero means empty.
    private static final int SITE_CACHE_SLOTS = 1 << 17;
    private static final int SITE_CACHE_MASK = SITE_CACHE_SLOTS - 1;
    private static final int MAX_PROBES = 8;
    private static long[] siteKeys = new long[SITE_CACHE_SLOTS];
    private static boolean[] siteAnswers = new boolean[SITE_CACHE_SLOTS];

    private static int findSlot(long key) {
        int slot = (int)(key ^ (key >>> 32)) & SITE_CACHE_MASK;
        for (int probe = 0; probe < MAX_PROBES; probe++) {
            long held = siteKeys[slot];
            if (held == key || held == 0L) {
                return slot;
            }
            slot = (slot + 1) & SITE_CACHE_MASK;
        }
        return slot;
    }

    private static boolean remember(int slot, long key, boolean answer) {
        siteKeys[slot] = key;
        siteAnswers[slot] = answer;
        return answer;
    }

    private static long siteKey(int channel, int mapX, int mapY) {
        return ((long)channel << 48)
                ^ ((long)(mapX & 0xFFFFFF) << 24) ^ (mapY & 0xFFFFFF);
    }

    private static float maximumDrawnWidth(
            float worldWidth, float zoomScale) {
        return worldWidth * zoomScale
                * MAX_SITE_SCALE;
    }

}
