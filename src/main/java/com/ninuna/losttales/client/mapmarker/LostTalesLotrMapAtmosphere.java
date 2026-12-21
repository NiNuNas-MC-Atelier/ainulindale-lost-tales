package com.ninuna.losttales.client.mapmarker;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.client.motion.Motions;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import lotr.client.gui.LOTRGuiMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
final class LostTalesLotrMapAtmosphere {
    private static final int TICKS_PER_DAY = 24000;
    private static final float[] CLOUD_COVERAGE = new float[2];
    private static final float[] CLOUD_ANCHOR = new float[2];
    private static final float[] CLOUD_GROUND_ANCHOR = new float[2];
    private static final float[] CLOUD_SHADOW_POINT = new float[2];
    private static final float[] CLOUD_SHADOW_CORNERS = new float[8];
    private static final int CLOUD_LAND_CACHE_SLOTS = 1 << 14;
    private static final int CLOUD_LAND_CACHE_MASK =
            CLOUD_LAND_CACHE_SLOTS - 1;
    private static final long[] CLOUD_LAND_CACHE_KEYS =
            new long[CLOUD_LAND_CACHE_SLOTS];
    private static final float[] CLOUD_LAND_CACHE_VALUES =
            new float[CLOUD_LAND_CACHE_SLOTS];
    private static final int[] CLOUD_LAND_CACHE_FRAMES =
            new int[CLOUD_LAND_CACHE_SLOTS];
    private static int cloudLandCacheFrame = 1;
    private static boolean cloudLandCachePrepared;
    private static final int CLOUD_LAND_SAMPLES = 12;
    private static final double[] CLOUD_LAND_COS =
            new double[CLOUD_LAND_SAMPLES];
    private static final double[] CLOUD_LAND_SIN =
            new double[CLOUD_LAND_SAMPLES];
    static {
        for (int sample = 0; sample < CLOUD_LAND_SAMPLES; sample++) {
            double angle = Math.PI * 2.0D * sample / CLOUD_LAND_SAMPLES;
            CLOUD_LAND_COS[sample] = Math.cos(angle);
            CLOUD_LAND_SIN[sample] = Math.sin(angle);
        }
    }
    private static final LostTalesMapDecorationPlacement.GroundSampler
            LAND_SAMPLER =
            new LostTalesMapDecorationPlacement.GroundSampler() {
                @Override
                public boolean matches(int mapX, int mapY) {
                    return LostTalesMapTerrain.isLand(mapX, mapY);
                }
            };

    private static final float[][] DAY_SHADE = {
            {     0.0F, 0.55F, 0.35F, 0.16F, 0.10F },
            {  1200.0F, 0.55F, 0.35F, 0.16F, 0.00F },
            { 11000.0F, 0.55F, 0.35F, 0.16F, 0.00F },
            { 12300.0F, 0.52F, 0.29F, 0.13F, 0.17F },
            { 13800.0F, 0.20F, 0.16F, 0.26F, 0.28F },
            { 15200.0F, 0.07F, 0.10F, 0.24F, 0.32F },
            { 21800.0F, 0.07F, 0.10F, 0.24F, 0.32F },
            { 23000.0F, 0.45F, 0.28F, 0.18F, 0.20F },
            { 24000.0F, 0.55F, 0.35F, 0.16F, 0.10F }
    };
    private static final float MAX_SHADE_ALPHA = 0.34F;
    // Minecraft keeps one weather state per dimension and LOTR adds none, so the map shows the same
    // sky everywhere.
    private static final float[] STORM_COLOUR = { 0.30F, 0.33F, 0.40F };
    private static final float RAIN_SHADE = 0.10F;
    private static final float THUNDER_SHADE = 0.13F;
    private static final float MAX_TOTAL_ALPHA = 0.42F;
    private static final float MAX_LIGHT_ALPHA = 0.065F;
    private static final float[] DAY_LIGHT = { 1.0F, 0.91F, 0.66F };
    private static final float[] TWILIGHT_LIGHT = { 1.0F, 0.55F, 0.27F };
    private static final float[] MOON_LIGHT = { 0.48F, 0.61F, 0.92F };

    private static final ResourceLocation CLOUD_TEXTURE =
            new ResourceLocation(LostTalesMetaData.MOD_ID,
                    "textures/gui/map/cloud.png");
    private static final ResourceLocation VANILLA_RAIN_TEXTURE =
            new ResourceLocation("minecraft",
                    "textures/environment/rain.png");
    private static final ResourceLocation VANILLA_PARTICLE_TEXTURE =
            new ResourceLocation("minecraft",
                    "textures/particle/particles.png");
    private static final int CLOUD_VARIANTS = 4;
    private static final float CLOUD_WORLD_CELL = 34.0F;
    private static final float CLOUD_WORLD_WIDTH = 22.0F;
    private static final float CLOUD_ASPECT = 0.5F;
    private static final float CLOUD_JITTER = 0.45F;
    private static final float CLOUD_DENSITY = 0.5F;
    private static final float CLOUD_CLUSTER_SIZE = 260.0F;
    private static final float CLOUD_PARALLAX = 1.04F;
    // Tuned together with #CLOUD_PARALLAX, so change them together.
    private static final float CLOUD_ALTITUDE = 14.0F;
    private static final float CLOUD_SHADOW_FLAT_ALPHA = 0.018F;
    private static final float CLOUD_SHADOW_LEAN_ALPHA = 0.075F;
    private static final float DRIFT_WRAP_CELLS = 1024.0F;
    private static final float CLOUD_DRIFT = 0.028F;
    private static final float CLOUD_MIN_READABLE_WIDTH = 2.0F;
    private static final float CLOUD_MIN_SIZE = 0.72F;
    private static final float CLOUD_MAX_SIZE = 1.35F;
    private static final float CLOUD_MIN_LAYER = 0.99F;
    private static final float CLOUD_MAX_LAYER = 1.01F;
    private static final float CLOUD_SWAY_REACH = 8.0F;
    private static final float CLOUD_SWAY_MIN_SPEED = 0.00055F;
    private static final float CLOUD_SWAY_MAX_SPEED = 0.0011F;
    private static final int MIN_RAIN_DROPS_PER_CLOUD = 5;
    private static final int MIN_THUNDER_DROPS_PER_CLOUD = 9;
    private static final int MAX_RAIN_DROPS_PER_CLOUD = 36;
    private static final int MAX_THUNDER_DROPS_PER_CLOUD = 54;
    private static final float RAIN_SCREEN_AREA_PER_DROP = 750.0F;
    private static final float MAX_DENSITY_FALL_DISTANCE = 180.0F;
    private static final float RAIN_MIN_READABLE_CLOUD_WIDTH = 22.0F;
    private static final float RAIN_SCREEN_WIDTH = 16.0F;
    private static final float RAIN_FLAT_SCREEN_LENGTH = 64.0F;
    private static final float RAIN_TILTED_SCREEN_LENGTH = 88.0F;
    private static final float RAIN_MIN_SPEED = 0.055F;
    private static final float RAIN_MAX_SPEED = 0.082F;
    private static final float RAIN_FLAT_REACH_MULTIPLIER = 1.8F;
    private static final float RAIN_MIN_FLAT_REACH = 8.0F;
    private static final float RAIN_GROUND_ALIGNMENT_LEAN = 0.35F;
    private static final float RAIN_ALPHA = 0.90F;
    private static final float RAIN_IMPACT_DEPTH = 0.32F;
    private static final int RAIN_PARTICLE_FIRST_FRAME = 19;
    private static final int PARTICLE_ATLAS_COLUMNS = 16;
    private static final float RAIN_FALL_PHASE_END = 0.64F;
    private static final float SPLASH_MIN_LEAN = 0.015F;
    private static final int CLOUD_PASS = 0;
    private static final int RAIN_FALL_PASS = 1;
    private static final int RAIN_SPLASH_PASS = 2;
    private static final int LIGHTNING_PASS = 3;
    private static final int CLOUD_SHADOW_PASS = 4;
    private static final int CLOUD_LAND_MARGIN = 30;
    private static final int LIGHTNING_SEGMENTS = 6;
    private static final float LIGHTNING_ALPHA = 0.92F;
    private static final int CLOUD_CHANNEL = 64;
    private static final float[] HAZE_COLOUR = { 0.87F, 0.85F, 0.79F };
    private static final float MAX_HAZE_ALPHA = 0.3F;
    private static final int HAZE_BANDS = 8;
    private static final float MAX_FOCUS_VEIL_ALPHA = 0.038F;
    private static final int FOCUS_BANDS = 16;
    private static final int HAZE_WISPS = 7;
    private static final int HAZE_WISP_SEGMENTS = 14;
    private static final float MAX_WISP_ALPHA = 0.024F;
    private static final float[] FAIR_CLOUD =
            { 1.0F, 1.0F, 1.0F, 0.26F };
    private static final float[] RAIN_CLOUD =
            { 0.63F, 0.66F, 0.72F, 0.36F };
    private static final float[] THUNDER_CLOUD =
            { 0.42F, 0.44F, 0.51F, 0.42F };

    private LostTalesLotrMapAtmosphere() {
    }

    static float[] timeOfDayShade(long worldTime) {
        long ticks = worldTime % TICKS_PER_DAY;
        if (ticks < 0L) {
            ticks += TICKS_PER_DAY;
        }
        float time = ticks;
        for (int index = 1; index < DAY_SHADE.length; index++) {
            float[] to = DAY_SHADE[index];
            if (time > to[0]) {
                continue;
            }
            float[] from = DAY_SHADE[index - 1];
            float span = to[0] - from[0];
            float eased = span <= 0.0F
                    ? 0.0F : smoothstep((time - from[0]) / span);
            return new float[] {
                    mix(from[1], to[1], eased),
                    mix(from[2], to[2], eased),
                    mix(from[3], to[3], eased),
                    Math.min(MAX_SHADE_ALPHA,
                            mix(from[4], to[4], eased))
            };
        }
        float[] last = DAY_SHADE[DAY_SHADE.length - 1];
        return new float[] {
                last[1], last[2], last[3],
                Math.min(MAX_SHADE_ALPHA, last[4])
        };
    }

    // Layered like two panes of glass, not added, so a storm at midnight can't make the map
    // unreadable.
    static float[] shadeFor(long worldTime, float rain, float thunder) {
        float[] shade = timeOfDayShade(worldTime);
        float storm = Math.max(0.0F, Math.min(1.0F, rain)) * RAIN_SHADE
                + Math.max(0.0F, Math.min(1.0F, thunder)) * THUNDER_SHADE;
        if (storm <= 0.0F) {
            return shade;
        }
        float combined = shade[3] + storm * (1.0F - shade[3]);
        if (combined <= 0.0F) {
            return shade;
        }
        float stormShare = storm * (1.0F - shade[3]) / combined;
        return new float[] {
                mix(shade[0], STORM_COLOUR[0], stormShare),
                mix(shade[1], STORM_COLOUR[1], stormShare),
                mix(shade[2], STORM_COLOUR[2], stormShare),
                Math.min(MAX_TOTAL_ALPHA, combined)
        };
    }

    static float[] lightingFor(long worldTime) {
        float time = (float)(worldTime % TICKS_PER_DAY);
        if (time < 0.0F) {
            time += TICKS_PER_DAY;
        }
        double angle = time / TICKS_PER_DAY * Math.PI * 2.0D;
        float elevation = (float)Math.sin(angle);
        float sun = Math.max(0.0F, elevation);
        float moon = Math.max(0.0F, -elevation);
        float dawnDistance = Math.min(time, TICKS_PER_DAY - time);
        float duskDistance = Math.abs(time - TICKS_PER_DAY * 0.5F);
        float dawn = 1.0F - smoothstep(dawnDistance / 1900.0F);
        float dusk = 1.0F - smoothstep(duskDistance / 1900.0F);
        float twilight = Math.max(dawn, dusk);
        float dayAmount = 0.026F * sun;
        float moonAmount = 0.019F * moon;
        float twilightAmount = 0.056F * twilight;
        float total = Math.min(MAX_LIGHT_ALPHA,
                dayAmount + moonAmount + twilightAmount);
        if (total <= 0.0F) {
            return new float[] { 1.0F, 1.0F, 1.0F, 0.0F, 0.0F };
        }
        float red = (DAY_LIGHT[0] * dayAmount
                + MOON_LIGHT[0] * moonAmount
                + TWILIGHT_LIGHT[0] * twilightAmount) / total;
        float green = (DAY_LIGHT[1] * dayAmount
                + MOON_LIGHT[1] * moonAmount
                + TWILIGHT_LIGHT[1] * twilightAmount) / total;
        float blue = (DAY_LIGHT[2] * dayAmount
                + MOON_LIGHT[2] * moonAmount
                + TWILIGHT_LIGHT[2] * twilightAmount) / total;
        float side = twilight <= 0.001F ? 0.0F
                : (dawn >= dusk ? -1.0F : 1.0F);
        return new float[] {
                clamp01(red), clamp01(green), clamp01(blue), total, side
        };
    }

    static float cellNoise(int cellX, int cellY, int channel) {
        int hash = cellX * 0x27D4EB2D;
        hash ^= (cellY + 0x165667B1) * 0x9E3779B1;
        hash ^= (channel + 0x6C078965) * 0x85EBCA6B;
        hash ^= hash >>> 15;
        hash *= 0x2545F491;
        hash ^= hash >>> 13;
        return (hash >>> 8) / (float)(1 << 24);
    }

    static float skyScale(float zoomScale) {
        return zoomScale * CLOUD_PARALLAX;
    }

    static float cloudDrift(long worldTime, float cell) {
        float period = cell * DRIFT_WRAP_CELLS;
        if (!(period > 0.0F)) {
            return 0.0F;
        }
        double drifted = worldTime * (double)CLOUD_DRIFT;
        double wrapped = drifted % period;
        if (wrapped < 0.0D) {
            wrapped += period;
        }
        return (float)wrapped;
    }

    private static float smoothstep(float value) {
        float clamped = Math.max(0.0F, Math.min(1.0F, value));
        return clamped * clamped * (3.0F - 2.0F * clamped);
    }

    private static float mix(float from, float to, float amount) {
        return from + (to - from) * amount;
    }

    static void render(LOTRGuiMap gui, long worldTime,
                       float rain, float thunder,
                       float posX, float posY, float zoomScale,
                       int viewportXMin, int viewportXMax,
                       int viewportYMin, int viewportYMax) {
        int width = viewportXMax - viewportXMin;
        int height = viewportYMax - viewportYMin;
        if (width <= 0 || height <= 0 || !(zoomScale > 0.0F)) {
            return;
        }
        float[] shade = shadeFor(worldTime, rain, thunder);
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

            if (shade[3] > 0.002F) {
                drawShade(shade, viewportXMin, viewportXMax,
                        viewportYMin, viewportYMax);
            }
            float[] light = lightingFor(worldTime);
            float weather = Math.max(clamp01(rain), clamp01(thunder));
            light[3] *= 1.0F - weather * 0.68F;
            if (light[3] > 0.001F) {
                drawDirectionalLight(light, viewportXMin, viewportXMax,
                        viewportYMin, viewportYMax);
            }
        } finally {
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            GL11.glPopAttrib();
        }
    }

    static void renderClouds(LOTRGuiMap gui, long worldTime,
                             float rain, float thunder,
                             float posX, float posY, float zoomScale,
                             int viewportXMin, int viewportXMax,
                             int viewportYMin, int viewportYMax) {
        if (!(zoomScale > 0.0F)) {
            return;
        }
        if (!cloudLandCachePrepared) {
            beginCloudLandCacheFrame();
        }
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_CURRENT_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_LIGHTING_BIT | GL11.GL_TEXTURE_BIT);
        try {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA,
                    GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            drawSky(gui, worldTime, rain, thunder, posX, posY, zoomScale,
                    viewportXMin, viewportXMax,
                    viewportYMin, viewportYMax);
        } finally {
            cloudLandCachePrepared = false;
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            GL11.glPopAttrib();
        }
    }

    static void renderCloudShadows(
            LOTRGuiMap gui, long worldTime,
            float rain, float thunder,
            float posX, float posY, float zoomScale,
            int viewportXMin, int viewportXMax,
            int viewportYMin, int viewportYMax) {
        if (!(zoomScale > 0.0F)) {
            return;
        }
        beginCloudLandCacheFrame();
        cloudLandCachePrepared = true;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_CURRENT_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_LIGHTING_BIT | GL11.GL_TEXTURE_BIT);
        try {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA,
                    GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
            Minecraft minecraft = Minecraft.getMinecraft();
            if (minecraft == null || minecraft.getTextureManager() == null) {
                return;
            }
            minecraft.getTextureManager().bindTexture(CLOUD_TEXTURE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D,
                    GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D,
                    GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            boolean clipped = LostTalesLotrMapLayout.beginViewportClip(
                    viewportXMin, viewportXMax,
                    viewportYMin, viewportYMax);
            try {
                Tessellator tessellator = Tessellator.instance;
                tessellator.startDrawingQuads();
                try {
                    drawCloudLayer(tessellator, gui, worldTime,
                            animationTicks(), rain, thunder,
                            posX, posY, zoomScale,
                            viewportXMin, viewportXMax,
                            viewportYMin, viewportYMax,
                            CLOUD_SHADOW_PASS);
                } finally {
                    tessellator.draw();
                }
            } finally {
                LostTalesLotrMapLayout.endViewportClip(clipped);
            }
        } finally {
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            GL11.glPopAttrib();
        }
    }

    // The cloud's position goes through the sheet's projection, but the cloud faces the reader.
    // Through the sheet matrix it would lie flat and shear with the lean.
    private static void drawSky(
            LOTRGuiMap gui, long worldTime,
            float rain, float thunder, float posX, float posY,
            float zoomScale, int viewportXMin, int viewportXMax,
            int viewportYMin, int viewportYMax) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.getTextureManager() == null) {
            return;
        }
        boolean clipped = LostTalesLotrMapLayout.beginViewportClip(
                viewportXMin, viewportXMax, viewportYMin, viewportYMax);
        try {
            Tessellator tessellator = Tessellator.instance;
            double animationTime = animationTicks();
            if (rain > 0.0F || thunder > 0.0F) {
                GL11.glEnable(GL11.GL_TEXTURE_2D);
                minecraft.getTextureManager().bindTexture(
                        VANILLA_RAIN_TEXTURE);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D,
                        GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D,
                        GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
                tessellator.startDrawingQuads();
                try {
                    drawCloudLayer(tessellator, gui, worldTime,
                            animationTime, rain, thunder,
                            posX, posY, zoomScale,
                            viewportXMin, viewportXMax,
                            viewportYMin, viewportYMax, RAIN_FALL_PASS);
                } finally {
                    tessellator.draw();
                }

                if (LostTalesLotrMapRotation.leanSine(gui)
                        > SPLASH_MIN_LEAN) {
                    minecraft.getTextureManager().bindTexture(
                            VANILLA_PARTICLE_TEXTURE);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D,
                            GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D,
                            GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
                    tessellator.startDrawingQuads();
                    try {
                        drawCloudLayer(tessellator, gui, worldTime,
                                animationTime, rain, thunder,
                                posX, posY, zoomScale,
                                viewportXMin, viewportXMax,
                                viewportYMin, viewportYMax,
                                RAIN_SPLASH_PASS);
                    } finally {
                        tessellator.draw();
                    }
                }
            }
            if (thunder > 0.0F) {
                GL11.glDisable(GL11.GL_TEXTURE_2D);
                tessellator.startDrawingQuads();
                try {
                    drawCloudLayer(tessellator, gui, worldTime,
                            animationTime, rain, thunder,
                            posX, posY, zoomScale,
                            viewportXMin, viewportXMax,
                            viewportYMin, viewportYMax, LIGHTNING_PASS);
                } finally {
                    tessellator.draw();
                }
            }
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            minecraft.getTextureManager().bindTexture(CLOUD_TEXTURE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D,
                    GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D,
                    GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            tessellator.startDrawingQuads();
            try {
                drawCloudLayer(tessellator, gui, worldTime,
                        animationTime, rain, thunder,
                        posX, posY, zoomScale,
                        viewportXMin, viewportXMax,
                        viewportYMin, viewportYMax, CLOUD_PASS);
            } finally {
                tessellator.draw();
            }
        } finally {
            LostTalesLotrMapLayout.endViewportClip(clipped);
        }
    }

    private static void drawCloudLayer(
            Tessellator tessellator, LOTRGuiMap gui, long worldTime,
            double animationTime,
            float rain, float thunder, float posX, float posY,
            float zoomScale, int viewportXMin, int viewportXMax,
            int viewportYMin, int viewportYMax, int pass) {
        float scale = skyScale(zoomScale);
        float coverageScale = pass == CLOUD_SHADOW_PASS
                ? zoomScale : scale * CLOUD_MIN_LAYER;
        float minimumReadableWidth = pass == RAIN_FALL_PASS
                || pass == RAIN_SPLASH_PASS
                ? RAIN_MIN_READABLE_CLOUD_WIDTH
                : CLOUD_MIN_READABLE_WIDTH;
        if (!(scale > 0.0F)
                || LostTalesMapProjectedVisibility.alpha(
                        CLOUD_WORLD_WIDTH * scale * CLOUD_MAX_SIZE,
                        minimumReadableWidth) <= 0.0F) {
            return;
        }
        float drift = cloudDrift(worldTime, CLOUD_WORLD_CELL);
        float centerX = (viewportXMin + viewportXMax) * 0.5F;
        float centerY = (viewportYMin + viewportYMax) * 0.5F;
        LostTalesLotrMapRotation.visibleCoverage(
                viewportXMax - viewportXMin, viewportYMax - viewportYMin,
                LostTalesLotrMapRotation.degreesOf(gui),
                LostTalesLotrMapRotation.leanOf(gui), CLOUD_COVERAGE);
        float reachX = CLOUD_COVERAGE[0] * 0.5F
                / coverageScale
                + CLOUD_WORLD_WIDTH * CLOUD_MAX_SIZE + CLOUD_SWAY_REACH;
        float reachY = CLOUD_COVERAGE[1] * 0.5F
                / coverageScale
                + CLOUD_WORLD_WIDTH * CLOUD_MAX_SIZE + CLOUD_SWAY_REACH;
        float cell = CLOUD_WORLD_CELL;
        float visibleXMin = posX - reachX;
        float visibleXMax = posX + reachX;
        float visibleYMin = posY - reachY;
        float visibleYMax = posY + reachY;
        int cellXMin = (int)Math.floor((visibleXMin + drift) / cell);
        int cellXMax = (int)Math.ceil((visibleXMax + drift) / cell);
        int cellYMin = (int)Math.floor(visibleYMin / cell);
        int cellYMax = (int)Math.ceil(visibleYMax / cell);
        float leanSine = LostTalesLotrMapRotation.leanSine(gui);
        for (int cellX = cellXMin; cellX <= cellXMax; cellX++) {
            for (int cellY = cellYMin; cellY <= cellYMax; cellY++) {
                drawCloudSite(tessellator, gui, cellX, cellY,
                        rain, thunder, worldTime, animationTime,
                        drift, posX, posY,
                        scale, zoomScale, leanSine,
                        centerX, centerY, CLOUD_ANCHOR,
                        viewportXMin, viewportXMax,
                        viewportYMin, viewportYMax, pass);
            }
        }
    }

    private static void drawCloudSite(
            Tessellator tessellator, LOTRGuiMap gui,
            int cellX, int cellY,
            float rain, float thunder, long worldTime, double animationTime,
            float drift, float posX, float posY,
            float scale, float groundScale, float leanSine,
            float centerX, float centerY,
            float[] anchor,
            int viewportXMin, int viewportXMax,
            int viewportYMin, int viewportYMax, int pass) {
        if (!LostTalesMapDecorationPlacement.hasClusteredSite(
                cellX, cellY, CLOUD_CHANNEL, CLOUD_DENSITY,
                CLOUD_WORLD_CELL, CLOUD_CLUSTER_SIZE)) {
            return;
        }
        float mapX = LostTalesMapDecorationPlacement.siteX(
                cellX, cellY, CLOUD_CHANNEL, CLOUD_WORLD_CELL,
                CLOUD_JITTER) - drift;
        float mapY = LostTalesMapDecorationPlacement.siteY(
                cellX, cellY, CLOUD_CHANNEL, CLOUD_WORLD_CELL,
                CLOUD_JITTER);
        float size = mix(CLOUD_MIN_SIZE, CLOUD_MAX_SIZE,
                cellNoise(cellX, cellY, CLOUD_CHANNEL + 4));
        float layer = mix(CLOUD_MIN_LAYER, CLOUD_MAX_LAYER,
                cellNoise(cellX, cellY, CLOUD_CHANNEL + 5));
        float speed = mix(CLOUD_SWAY_MIN_SPEED, CLOUD_SWAY_MAX_SPEED,
                cellNoise(cellX, cellY, CLOUD_CHANNEL + 6));
        float phase = cellNoise(
                cellX, cellY, CLOUD_CHANNEL + 7)
                * (float)(Math.PI * 2.0D);
        if (Motions.flourishes()) {
            mapX += (float)Math.sin(worldTime * (double)speed + phase)
                    * CLOUD_SWAY_REACH;
        }
        float landWeight = cachedCloudLandWeight(
                cellX, cellY, Math.round(mapX), Math.round(mapY));
        if (landWeight <= 0.0F || cellNoise(
                cellX, cellY, CLOUD_CHANNEL + 10) >= landWeight) {
            return;
        }
        float localScale = scale * layer;
        anchor[0] = (mapX - posX) * localScale + centerX;
        anchor[1] = (mapY - posY) * localScale + centerY;
        CLOUD_GROUND_ANCHOR[0] = (mapX - posX) * groundScale + centerX;
        CLOUD_GROUND_ANCHOR[1] = (mapY - posY) * groundScale + centerY;
        float groundX = CLOUD_GROUND_ANCHOR[0];
        float groundY = CLOUD_GROUND_ANCHOR[1];
        LostTalesLotrMapRotation.rotateAndProject(
                CLOUD_GROUND_ANCHOR, gui);
        float depth = LostTalesLotrMapRotation.rotateAndProject(anchor, gui);
        float width = CLOUD_WORLD_WIDTH * localScale * size * depth;
        float height = width * CLOUD_ASPECT;
        float groundWidth = CLOUD_WORLD_WIDTH * groundScale * size;
        float groundHeight = groundWidth * CLOUD_ASPECT;
        float visibility = LostTalesMapProjectedVisibility.alpha(
                width, CLOUD_MIN_READABLE_WIDTH);
        float screenY = anchor[1]
                - CLOUD_ALTITUDE * localScale * leanSine * depth;
        if (visibility <= 0.0F) {
            return;
        }
        if (pass == CLOUD_SHADOW_PASS) {
            float groundCullRadius = groundWidth * 0.65F;
            if (CLOUD_GROUND_ANCHOR[0] + groundCullRadius < viewportXMin
                    || CLOUD_GROUND_ANCHOR[0]
                            - groundCullRadius > viewportXMax
                    || CLOUD_GROUND_ANCHOR[1]
                            + groundCullRadius < viewportYMin
                    || CLOUD_GROUND_ANCHOR[1]
                            - groundCullRadius > viewportYMax) {
                return;
            }
            int variant = (int)(cellNoise(
                    cellX, cellY, CLOUD_CHANNEL + 3) * CLOUD_VARIANTS)
                    % CLOUD_VARIANTS;
            float[] weather = resolveWeather(
                    cellX, cellY, CLOUD_CHANNEL, rain, thunder);
            drawCloudShadow(tessellator, gui,
                    groundX, groundY,
                    groundWidth, groundHeight, variant,
                    cloudShadowAlpha(weather[3],
                            LostTalesLotrMapRotation.leanOf(gui))
                            * visibility);
            return;
        }
        float rainTop = screenY + height * 0.12F;
        float fallDistance = rainFallDistance(
                height, CLOUD_GROUND_ANCHOR[1] - rainTop, leanSine);
        if (pass == RAIN_FALL_PASS || pass == RAIN_SPLASH_PASS) {
            float rainVisibility = rainVisibility(width);
            float impactDepth = rainImpactDepth(height, leanSine);
            float precipitation = precipitationStrength(
                    cellX, cellY, CLOUD_CHANNEL, rain, thunder);
            float rainHalfWidth = Math.max(width, groundWidth) * 0.5F;
            float rainMinX = Math.min(
                    anchor[0], CLOUD_GROUND_ANCHOR[0]) - rainHalfWidth;
            float rainMaxX = Math.max(
                    anchor[0], CLOUD_GROUND_ANCHOR[0]) + rainHalfWidth;
            if (rainVisibility <= 0.0F || precipitation <= 0.0F
                    || rainMaxX < viewportXMin
                    || rainMinX > viewportXMax) {
                return;
            }
            if (rainTop + fallDistance + impactDepth < viewportYMin
                    || rainTop > viewportYMax) {
                return;
            }
            float rainAlignment = rainGroundAlignment(leanSine);
            float rainImpactX = mix(
                    anchor[0], CLOUD_GROUND_ANCHOR[0], rainAlignment);
            float rainImpactWidth = mix(
                    width, groundWidth, rainAlignment);
            drawRain(tessellator, cellX, cellY, animationTime,
                    anchor[0], rainImpactX, rainTop,
                    width, rainImpactWidth, height, fallDistance,
                    leanSine, precipitation, thunder, rainVisibility,
                    pass == RAIN_SPLASH_PASS);
            return;
        }
        if (pass == LIGHTNING_PASS) {
            float flash = lightningFlash(
                    cellX, cellY, animationTime, thunder);
            if (flash <= 0.0F
                    || anchor[0] + width * 0.5F < viewportXMin
                    || anchor[0] - width * 0.5F > viewportXMax
                    || rainTop + fallDistance < viewportYMin
                    || rainTop > viewportYMax) {
                return;
            }
            drawLightning(tessellator, cellX, cellY,
                    anchor[0], rainTop, fallDistance,
                    width, flash * visibility);
            return;
        }
        if (anchor[0] + width * 0.5F < viewportXMin
                || anchor[0] - width * 0.5F > viewportXMax
                || screenY + height * 0.5F < viewportYMin
                || screenY - height * 0.5F > viewportYMax) {
            return;
        }
        int variant = (int)(cellNoise(
                cellX, cellY, CLOUD_CHANNEL + 3) * CLOUD_VARIANTS)
                % CLOUD_VARIANTS;
        float[] weather = resolveWeather(
                cellX, cellY, CLOUD_CHANNEL, rain, thunder);
        drawCloud(tessellator, anchor[0], screenY,
                width, height, variant, weather, visibility);
    }

    private static void beginCloudLandCacheFrame() {
        cloudLandCacheFrame++;
        if (cloudLandCacheFrame != 0) {
            return;
        }
        for (int slot = 0; slot < CLOUD_LAND_CACHE_SLOTS; slot++) {
            CLOUD_LAND_CACHE_FRAMES[slot] = 0;
        }
        cloudLandCacheFrame = 1;
    }

    private static float cachedCloudLandWeight(
            int cellX, int cellY, int mapX, int mapY) {
        long key = ((long)cellX << 32) ^ (cellY & 0xFFFFFFFFL);
        int hash = cellX * 0x1F1F1F1F ^ cellY * 0x5F356495;
        int slot = (hash ^ (hash >>> 16)) & CLOUD_LAND_CACHE_MASK;
        if (CLOUD_LAND_CACHE_FRAMES[slot] == cloudLandCacheFrame
                && CLOUD_LAND_CACHE_KEYS[slot] == key) {
            return CLOUD_LAND_CACHE_VALUES[slot];
        }
        float value = cloudLandWeight(
                LAND_SAMPLER, mapX, mapY, CLOUD_LAND_MARGIN);
        CLOUD_LAND_CACHE_KEYS[slot] = key;
        CLOUD_LAND_CACHE_VALUES[slot] = value;
        CLOUD_LAND_CACHE_FRAMES[slot] = cloudLandCacheFrame;
        return value;
    }

    static float cloudLandWeight(
            LostTalesMapDecorationPlacement.GroundSampler land,
            int mapX, int mapY, int margin) {
        if (land == null || margin < 0) {
            return 0.0F;
        }
        if (land.matches(mapX, mapY)) {
            return 1.0F;
        }
        if (margin == 0) {
            return 0.0F;
        }
        final int rings = 5;
        for (int ring = 1; ring <= rings; ring++) {
            float radius = margin * ring / (float)rings;
            int matches = 0;
            for (int sample = 0; sample < CLOUD_LAND_SAMPLES; sample++) {
                int probeX = mapX + (int)Math.round(
                        CLOUD_LAND_COS[sample] * radius);
                int probeY = mapY + (int)Math.round(
                        CLOUD_LAND_SIN[sample] * radius);
                if (land.matches(probeX, probeY)) {
                    matches++;
                }
            }
            if (matches > 0) {
                float nearness = 1.0F - (ring - 1) / (float)rings;
                float coverage = matches / (float)CLOUD_LAND_SAMPLES;
                return clamp01(nearness * nearness
                        * (0.72F + coverage * 0.28F));
            }
        }
        return 0.0F;
    }

    private static double animationTicks() {
        return System.nanoTime() * 0.000000020D;
    }

    static float precipitationStrength(
            int cellX, int cellY, int seed, float rain, float thunder) {
        float weather = Math.max(clamp01(rain), clamp01(thunder));
        if (weather <= 0.0F) {
            return 0.0F;
        }
        float local = mix(0.72F, 1.0F,
                cellNoise(cellX, cellY, seed + 26));
        float strength = smoothstep(weather) * local;
        return Math.min(1.0F,
                strength + clamp01(thunder) * 0.18F * strength);
    }

    static float rainFallDistance(
            float cloudHeight, float cloudToGround, float leanSine) {
        float height = Math.max(0.0F, cloudHeight);
        float flat = Math.max(RAIN_MIN_FLAT_REACH,
                height * RAIN_FLAT_REACH_MULTIPLIER);
        float projected = Math.max(0.0F, cloudToGround);
        return mix(flat, projected, rainGroundAlignment(leanSine));
    }

    static float rainGroundAlignment(float leanSine) {
        return smoothstep(clamp01(
                leanSine / RAIN_GROUND_ALIGNMENT_LEAN));
    }

    static float rainPhase(
            int cellX, int cellY, int drop, double animationTime) {
        float offset = cellNoise(
                cellX, cellY, CLOUD_CHANNEL + 80 + drop * 2);
        float speed = mix(RAIN_MIN_SPEED, RAIN_MAX_SPEED,
                cellNoise(cellX, cellY,
                        CLOUD_CHANNEL + 81 + drop * 2));
        double cycles = offset + animationTime * speed;
        return (float)(cycles - Math.floor(cycles));
    }

    static float rainScreenWidth(float projectedCloudWidth) {
        return RAIN_SCREEN_WIDTH;
    }

    static float rainScreenLength(
            float projectedCloudWidth, float leanSine) {
        return mix(RAIN_FLAT_SCREEN_LENGTH,
                RAIN_TILTED_SCREEN_LENGTH, clamp01(leanSine));
    }

    static float rainVisibility(float projectedCloudWidth) {
        return LostTalesMapProjectedVisibility.alpha(
                projectedCloudWidth, RAIN_MIN_READABLE_CLOUD_WIDTH);
    }

    static float rainImpactDepth(float projectedCloudHeight, float leanSine) {
        return Math.max(0.0F, projectedCloudHeight)
                * RAIN_IMPACT_DEPTH * clamp01(leanSine);
    }

    static float rainImpactOffset(
            float ovalDepth, float normalizedX, float depthNoise) {
        float x = Math.max(-1.0F, Math.min(1.0F, normalizedX));
        float verticalReach = Math.max(0.0F, ovalDepth)
                * (float)Math.sqrt(Math.max(0.0F, 1.0F - x * x));
        return (clamp01(depthNoise) * 2.0F - 1.0F) * verticalReach;
    }

    static int rainDropCount(
            float projectedCloudWidth, float fallDistance, float thunder,
            float visibility) {
        float visible = clamp01(visibility);
        if (visible <= 0.0F) {
            return 0;
        }
        float storm = smoothstep(clamp01(thunder));
        int minimum = Math.round(mix(MIN_RAIN_DROPS_PER_CLOUD,
                MIN_THUNDER_DROPS_PER_CLOUD, storm));
        int maximum = Math.round(mix(MAX_RAIN_DROPS_PER_CLOUD,
                MAX_THUNDER_DROPS_PER_CLOUD, storm));
        float area = Math.max(0.0F, projectedCloudWidth)
                * Math.min(MAX_DENSITY_FALL_DISTANCE,
                Math.max(RAIN_FLAT_SCREEN_LENGTH, fallDistance));
        int density = (int)Math.ceil(area / RAIN_SCREEN_AREA_PER_DROP
                * mix(1.0F, 1.55F, storm));
        int fullCount = Math.max(minimum, Math.min(maximum, density));
        return Math.max(1, (int)Math.ceil(fullCount * visible));
    }

    private static void drawRain(
            Tessellator tessellator, int cellX, int cellY,
            double animationTime,
            float centerX, float impactCenterX, float topY,
            float cloudWidth, float impactWidth,
            float cloudHeight, float fallDistance,
            float leanSine, float precipitation, float thunder,
            float visibility,
            boolean splashPass) {
        int drops = rainDropCount(
                cloudWidth, fallDistance, thunder, visibility);
        float baseWidth = rainScreenWidth(cloudWidth);
        float lean = clamp01(leanSine);
        float baseLength = rainScreenLength(cloudWidth, lean);
        float slant = mix(1.4F, 3.8F, lean);
        float splashMix = smoothstep(
                (lean - SPLASH_MIN_LEAN) / 0.12F);
        float readableVisibility = clamp01(visibility);
        for (int drop = 0; drop < drops; drop++) {
            float phase = rainPhase(cellX, cellY, drop, animationTime);
            float offset = cellNoise(
                    cellX, cellY, CLOUD_CHANNEL + 140 + drop);
            float normalizedX = (offset - 0.5F) * 2.0F;
            float topX = centerX
                    + normalizedX * cloudWidth * 0.41F;
            float impactX = impactCenterX
                    + normalizedX * impactWidth * 0.41F;
            float impactOffset = rainImpactOffset(
                    rainImpactDepth(cloudHeight, lean), normalizedX,
                    cellNoise(cellX, cellY,
                            CLOUD_CHANNEL + 260 + drop));
            float dropFallDistance = Math.max(
                    0.0F, fallDistance + impactOffset);
            int frame = RAIN_PARTICLE_FIRST_FRAME
                    + (int)(cellNoise(cellX, cellY,
                            CLOUD_CHANNEL + 180 + drop) * 4.0F) % 4;
            boolean splashing = splashMix > 0.0F
                    && phase >= RAIN_FALL_PHASE_END;
            if (splashPass) {
                if (!splashing) {
                    continue;
                }
                float splash = (phase - RAIN_FALL_PHASE_END)
                        / (1.0F - RAIN_FALL_PHASE_END);
                drawRainSplash(tessellator, impactX,
                        topY + dropFallDistance,
                        baseWidth, splash, splashMix,
                        precipitation * readableVisibility, frame);
                continue;
            }
            if (splashing) {
                continue;
            }
            float fallPhase = splashMix > 0.0F
                    ? Math.min(1.0F, phase / RAIN_FALL_PHASE_END) : phase;
            float edge = smoothstep(Math.min(1.0F, fallPhase * 7.0F));
            if (splashMix <= 0.0F) {
                edge *= smoothstep(Math.min(1.0F,
                        (1.0F - fallPhase) * 7.0F));
            }
            float alpha = RAIN_ALPHA * precipitation
                    * readableVisibility * edge;
            if (alpha <= 0.001F) {
                continue;
            }
            float y = topY + fallPhase * dropFallDistance;
            float remaining = Math.max(0.0F,
                    topY + dropFallDistance - y);
            float length = Math.min(baseLength, remaining);
            if (length <= 0.05F) {
                continue;
            }
            float width = baseWidth
                    * (1.0F + fallPhase * lean * 0.28F);
            float x = mix(topX, impactX, fallPhase);
            float endPhase = dropFallDistance <= 0.0F
                    ? fallPhase : Math.min(1.0F,
                            fallPhase + length / dropFallDistance);
            float bottomX = mix(topX, impactX, endPhase) - slant;
            tessellator.setColorRGBA_F(1.0F, 1.0F, 1.0F, alpha);
            addRainTextureQuad(tessellator,
                    x, y, x + width, y,
                    bottomX + width, y + length,
                    bottomX, y + length);
        }
    }

    private static void drawRainSplash(
            Tessellator tessellator, float x, float groundY,
            float dropWidth, float progress, float lean,
            float strength, int frame) {
        float clamped = clamp01(progress);
        float eased = smoothstep(clamped);
        float fade = 1.0F - smoothstep(
                Math.max(0.0F, (clamped - 0.58F) / 0.42F));
        float alpha = RAIN_ALPHA * strength * lean * fade;
        if (alpha <= 0.001F) {
            return;
        }
        float spread = 0.9F + eased * 4.4F;
        float rise = (0.7F + (float)Math.sin(Math.PI * eased) * 4.3F)
                * lean;
        tessellator.setColorRGBA_F(1.0F, 1.0F, 1.0F, alpha);
        float particleSize = Math.max(2.8F,
                Math.min(3.6F, dropWidth * 0.62F));
        addVanillaParticleRect(tessellator, frame,
                x - spread - particleSize * 0.5F,
                groundY - rise - particleSize * 0.5F,
                particleSize, particleSize);
        addVanillaParticleRect(tessellator, frame,
                x + spread - particleSize * 0.5F,
                groundY - rise - particleSize * 0.5F,
                particleSize, particleSize);
    }

    private static void addRainTextureQuad(
            Tessellator tessellator,
            float x0, float y0, float x1, float y1,
            float x2, float y2, float x3, float y3) {
        tessellator.addVertexWithUV(x0, y0, 0.0D, 0.0D, 0.0D);
        tessellator.addVertexWithUV(x1, y1, 0.0D, 1.0D, 0.0D);
        tessellator.addVertexWithUV(x2, y2, 0.0D, 1.0D, 1.0D);
        tessellator.addVertexWithUV(x3, y3, 0.0D, 0.0D, 1.0D);
    }

    private static void addVanillaParticleRect(
            Tessellator tessellator, int frame,
            float x, float y, float width, float height) {
        addVanillaParticleQuad(tessellator, frame,
                x, y, x + width, y,
                x + width, y + height, x, y + height);
    }

    private static void addVanillaParticleQuad(
            Tessellator tessellator, int frame,
            float x0, float y0, float x1, float y1,
            float x2, float y2, float x3, float y3) {
        int column = frame % PARTICLE_ATLAS_COLUMNS;
        int row = frame / PARTICLE_ATLAS_COLUMNS;
        double uMin = column / (double)PARTICLE_ATLAS_COLUMNS;
        double uMax = (column + 1) / (double)PARTICLE_ATLAS_COLUMNS;
        double vMin = row / (double)PARTICLE_ATLAS_COLUMNS;
        double vMax = (row + 1) / (double)PARTICLE_ATLAS_COLUMNS;
        tessellator.addVertexWithUV(x0, y0, 0.0D, uMin, vMin);
        tessellator.addVertexWithUV(x1, y1, 0.0D, uMax, vMin);
        tessellator.addVertexWithUV(x2, y2, 0.0D, uMax, vMax);
        tessellator.addVertexWithUV(x3, y3, 0.0D, uMin, vMax);
    }

    static float lightningFlash(
            int cellX, int cellY, double animationTime, float thunder) {
        float storm = clamp01(thunder);
        if (storm <= 0.0F || cellNoise(
                cellX, cellY, CLOUD_CHANNEL + 220)
                > 0.08F + storm * 0.2F) {
            return 0.0F;
        }
        float period = mix(52.0F, 105.0F, cellNoise(
                cellX, cellY, CLOUD_CHANNEL + 221));
        float offset = cellNoise(
                cellX, cellY, CLOUD_CHANNEL + 222) * period;
        double cycles = (animationTime + offset) / period;
        float phase = (float)(cycles - Math.floor(cycles));
        float first = 1.0F - smoothstep(Math.min(1.0F, phase / 0.028F));
        float secondDistance = Math.abs(phase - 0.065F);
        float second = secondDistance >= 0.018F ? 0.0F
                : (1.0F - smoothstep(secondDistance / 0.018F)) * 0.62F;
        return Math.max(first, second) * smoothstep(storm);
    }

    private static void drawLightning(
            Tessellator tessellator, int cellX, int cellY,
            float centerX, float topY, float fallDistance,
            float cloudWidth, float flash) {
        float alpha = LIGHTNING_ALPHA * clamp01(flash);
        if (alpha <= 0.001F || fallDistance <= 0.0F) {
            return;
        }
        float startX = centerX + (cellNoise(
                cellX, cellY, CLOUD_CHANNEL + 230) - 0.5F)
                * cloudWidth * 0.28F;
        float endX = startX + (cellNoise(
                cellX, cellY, CLOUD_CHANNEL + 231) - 0.5F)
                * cloudWidth * 0.22F;
        float lastX = startX;
        float lastY = topY;
        tessellator.setColorRGBA_F(0.86F, 0.92F, 1.0F, alpha);
        for (int segment = 1; segment <= LIGHTNING_SEGMENTS; segment++) {
            float progress = segment / (float)LIGHTNING_SEGMENTS;
            float nextX = mix(startX, endX, progress);
            if (segment < LIGHTNING_SEGMENTS) {
                nextX += (cellNoise(cellX, cellY,
                        CLOUD_CHANNEL + 232 + segment) - 0.5F)
                        * cloudWidth * 0.13F;
            }
            float nextY = topY + fallDistance * progress;
            addBoltSegment(tessellator,
                    lastX, lastY, nextX, nextY,
                    Math.max(0.65F, cloudWidth * 0.018F));
            lastX = nextX;
            lastY = nextY;
        }
        float flare = Math.max(2.0F, cloudWidth * 0.08F) * alpha;
        tessellator.setColorRGBA_F(0.9F, 0.95F, 1.0F, alpha * 0.55F);
        tessellator.addVertex(endX, lastY - flare, 0.0D);
        tessellator.addVertex(endX + flare, lastY, 0.0D);
        tessellator.addVertex(endX, lastY + flare, 0.0D);
        tessellator.addVertex(endX - flare, lastY, 0.0D);
    }

    private static void addBoltSegment(
            Tessellator tessellator,
            float fromX, float fromY, float toX, float toY,
            float thickness) {
        float dx = toX - fromX;
        float dy = toY - fromY;
        float length = (float)Math.sqrt(dx * dx + dy * dy);
        if (!(length > 0.0F)) {
            return;
        }
        float nx = -dy / length * thickness * 0.5F;
        float ny = dx / length * thickness * 0.5F;
        tessellator.addVertex(fromX + nx, fromY + ny, 0.0D);
        tessellator.addVertex(toX + nx, toY + ny, 0.0D);
        tessellator.addVertex(toX - nx, toY - ny, 0.0D);
        tessellator.addVertex(fromX - nx, fromY - ny, 0.0D);
    }

    private static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    static float cloudShadowAlpha(float cloudAlpha, float lean) {
        float leanAmount = smoothstep(clamp01(lean));
        float weatherWeight = 0.72F + 0.28F
                * clamp01(cloudAlpha / THUNDER_CLOUD[3]);
        return (CLOUD_SHADOW_FLAT_ALPHA
                + CLOUD_SHADOW_LEAN_ALPHA * leanAmount) * weatherWeight;
    }

    private static void drawCloudShadow(
            Tessellator tessellator, LOTRGuiMap gui,
            float centerX, float centerY,
            float width, float height, int variant, float alpha) {
        float halfWidth = width * 0.5F;
        float halfHeight = height * 0.5F;
        projectShadowCorner(gui, centerX - halfWidth,
                centerY + halfHeight, 0);
        projectShadowCorner(gui, centerX + halfWidth,
                centerY + halfHeight, 2);
        projectShadowCorner(gui, centerX + halfWidth,
                centerY - halfHeight, 4);
        projectShadowCorner(gui, centerX - halfWidth,
                centerY - halfHeight, 6);
        double uMin = variant / (double)CLOUD_VARIANTS;
        double uMax = (variant + 1.0D) / CLOUD_VARIANTS;
        tessellator.setColorRGBA_F(0.0F, 0.0F, 0.0F, alpha);
        tessellator.addVertexWithUV(CLOUD_SHADOW_CORNERS[0],
                CLOUD_SHADOW_CORNERS[1], 0.0D, uMin, 1.0D);
        tessellator.addVertexWithUV(CLOUD_SHADOW_CORNERS[2],
                CLOUD_SHADOW_CORNERS[3], 0.0D, uMax, 1.0D);
        tessellator.addVertexWithUV(CLOUD_SHADOW_CORNERS[4],
                CLOUD_SHADOW_CORNERS[5], 0.0D, uMax, 0.0D);
        tessellator.addVertexWithUV(CLOUD_SHADOW_CORNERS[6],
                CLOUD_SHADOW_CORNERS[7], 0.0D, uMin, 0.0D);
    }

    private static void projectShadowCorner(
            LOTRGuiMap gui, float x, float y, int output) {
        CLOUD_SHADOW_POINT[0] = x;
        CLOUD_SHADOW_POINT[1] = y;
        LostTalesLotrMapRotation.rotate(CLOUD_SHADOW_POINT, gui);
        CLOUD_SHADOW_CORNERS[output] = CLOUD_SHADOW_POINT[0];
        CLOUD_SHADOW_CORNERS[output + 1] = CLOUD_SHADOW_POINT[1];
    }

    private static void drawCloud(
            Tessellator tessellator, float centerX, float centerY,
            float width, float height, int variant, float[] weather,
            float visibility) {
        float halfWidth = width * 0.5F;
        float halfHeight = height * 0.5F;
        double uMin = variant / (double)CLOUD_VARIANTS;
        double uMax = (variant + 1.0D) / CLOUD_VARIANTS;
        tessellator.setColorRGBA_F(
                weather[0], weather[1], weather[2],
                weather[3] * visibility);
        tessellator.addVertexWithUV(centerX - halfWidth,
                centerY + halfHeight, 0.0D, uMin, 1.0D);
        tessellator.addVertexWithUV(centerX + halfWidth,
                centerY + halfHeight, 0.0D, uMax, 1.0D);
        tessellator.addVertexWithUV(centerX + halfWidth,
                centerY - halfHeight, 0.0D, uMax, 0.0D);
        tessellator.addVertexWithUV(centerX - halfWidth,
                centerY - halfHeight, 0.0D, uMin, 0.0D);
    }

    static float hazeStrength(float lean, float far) {
        float clampedLean = Math.max(0.0F, Math.min(1.0F, lean));
        if (clampedLean <= 0.0F || !(far > 0.0F)) {
            return 0.0F;
        }
        return MAX_HAZE_ALPHA * clampedLean
                * smoothstep(Math.min(1.0F, far));
    }

    static float focusSoftness(float lean, float screenShare) {
        float clampedLean = clamp01(lean);
        if (clampedLean <= 0.0F) {
            return 0.0F;
        }
        float share = clamp01(screenShare);
        float distance = Math.abs(share - 0.56F);
        float outsideFocus = (distance - 0.24F) / 0.32F;
        return MAX_FOCUS_VEIL_ALPHA * clampedLean
                * smoothstep(outsideFocus);
    }

    static void renderDistanceHaze(
            LOTRGuiMap gui, long worldTime, float rain, float thunder,
            int viewportXMin, int viewportXMax,
            int viewportYMin, int viewportYMax) {
        float lean = LostTalesLotrMapRotation.leanOf(gui);
        float centerY = (viewportYMin + viewportYMax) * 0.5F;
        float reach = centerY - viewportYMin;
        if (lean <= 0.0F || !(reach > 0.0F)
                || viewportXMax <= viewportXMin) {
            return;
        }
        float[] shade = shadeFor(worldTime, rain, thunder);
        float towardsNight = Math.min(1.0F, shade[3] / MAX_TOTAL_ALPHA);
        float red = mix(HAZE_COLOUR[0], shade[0], towardsNight);
        float green = mix(HAZE_COLOUR[1], shade[1], towardsNight);
        float blue = mix(HAZE_COLOUR[2], shade[2], towardsNight);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_CURRENT_BIT | GL11.GL_DEPTH_BUFFER_BIT);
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
            try {
                for (int band = 0; band < HAZE_BANDS; band++) {
                    float topShare = 1.0F - band / (float)HAZE_BANDS;
                    float bottomShare =
                            1.0F - (band + 1) / (float)HAZE_BANDS;
                    float top = centerY - reach * topShare;
                    float bottom = centerY - reach * bottomShare;
                    float topAlpha = hazeStrength(lean, topShare);
                    float bottomAlpha = hazeStrength(lean, bottomShare);
                    tessellator.setColorRGBA_F(
                            red, green, blue, bottomAlpha);
                    tessellator.addVertex(viewportXMin, bottom, 0.0D);
                    tessellator.addVertex(viewportXMax, bottom, 0.0D);
                    tessellator.setColorRGBA_F(red, green, blue, topAlpha);
                    tessellator.addVertex(viewportXMax, top, 0.0D);
                    tessellator.addVertex(viewportXMin, top, 0.0D);
                }
            } finally {
                tessellator.draw();
            }
            drawFocusVeil(tessellator, red, green, blue, lean,
                    viewportXMin, viewportXMax,
                    viewportYMin, viewportYMax);
            drawHazeWisps(tessellator, red, green, blue, lean, worldTime,
                    viewportXMin, viewportXMax,
                    viewportYMin, centerY);
        } finally {
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            GL11.glPopAttrib();
        }
    }

    private static void drawFocusVeil(
            Tessellator tessellator, float red, float green, float blue,
            float lean, int xMin, int xMax, int yMin, int yMax) {
        float height = yMax - yMin;
        if (!(height > 0.0F)) {
            return;
        }
        tessellator.startDrawingQuads();
        for (int band = 0; band < FOCUS_BANDS; band++) {
            float topShare = band / (float)FOCUS_BANDS;
            float bottomShare = (band + 1) / (float)FOCUS_BANDS;
            float top = yMin + height * topShare;
            float bottom = yMin + height * bottomShare;
            tessellator.setColorRGBA_F(red, green, blue,
                    focusSoftness(lean, bottomShare));
            tessellator.addVertex(xMin, bottom, 0.0D);
            tessellator.addVertex(xMax, bottom, 0.0D);
            tessellator.setColorRGBA_F(red, green, blue,
                    focusSoftness(lean, topShare));
            tessellator.addVertex(xMax, top, 0.0D);
            tessellator.addVertex(xMin, top, 0.0D);
        }
        tessellator.draw();
    }

    private static void drawHazeWisps(
            Tessellator tessellator, float red, float green, float blue,
            float lean, long worldTime,
            int xMin, int xMax, int yMin, float centerY) {
        float width = xMax - xMin;
        float height = centerY - yMin;
        if (!(width > 0.0F) || !(height > 0.0F)) {
            return;
        }
        tessellator.startDrawing(GL11.GL_TRIANGLES);
        for (int wisp = 0; wisp < HAZE_WISPS; wisp++) {
            float phase = cellNoise(wisp, 17, CLOUD_CHANNEL + 300)
                    * (float)(Math.PI * 2.0D);
            float drift = (float)Math.sin(
                    worldTime * 0.00032D + phase) * width * 0.055F;
            float centerX = xMin + width * mix(0.08F, 0.92F,
                    cellNoise(wisp, 23, CLOUD_CHANNEL + 301)) + drift;
            float wispY = yMin + height * mix(0.10F, 0.88F,
                    cellNoise(wisp, 29, CLOUD_CHANNEL + 302));
            float radiusX = width * mix(0.075F, 0.17F,
                    cellNoise(wisp, 31, CLOUD_CHANNEL + 303));
            float radiusY = height * mix(0.045F, 0.12F,
                    cellNoise(wisp, 37, CLOUD_CHANNEL + 304));
            float alpha = MAX_WISP_ALPHA * clamp01(lean)
                    * mix(0.55F, 1.0F,
                    cellNoise(wisp, 41, CLOUD_CHANNEL + 305));
            for (int segment = 0;
                 segment < HAZE_WISP_SEGMENTS; segment++) {
                double angle0 = Math.PI * 2.0D
                        * segment / HAZE_WISP_SEGMENTS;
                double angle1 = Math.PI * 2.0D
                        * (segment + 1) / HAZE_WISP_SEGMENTS;
                tessellator.setColorRGBA_F(red, green, blue, alpha);
                tessellator.addVertex(centerX, wispY, 0.0D);
                tessellator.setColorRGBA_F(red, green, blue, 0.0F);
                tessellator.addVertex(
                        centerX + Math.cos(angle0) * radiusX,
                        wispY + Math.sin(angle0) * radiusY, 0.0D);
                tessellator.addVertex(
                        centerX + Math.cos(angle1) * radiusX,
                        wispY + Math.sin(angle1) * radiusY, 0.0D);
            }
        }
        tessellator.draw();
    }

    private static void drawShade(float[] shade, int xMin, int xMax,
                                  int yMin, int yMax) {
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.setColorRGBA_F(shade[0], shade[1], shade[2], shade[3]);
        tessellator.addVertex(xMin, yMax, 0.0D);
        tessellator.addVertex(xMax, yMax, 0.0D);
        tessellator.addVertex(xMax, yMin, 0.0D);
        tessellator.addVertex(xMin, yMin, 0.0D);
        tessellator.draw();
    }

    private static void drawDirectionalLight(
            float[] light, int xMin, int xMax, int yMin, int yMax) {
        float side = light[4];
        float left = light[3] * (side < 0.0F ? 1.0F
                : side > 0.0F ? 0.18F : 0.72F);
        float right = light[3] * (side > 0.0F ? 1.0F
                : side < 0.0F ? 0.18F : 0.72F);
        float bottomFactor = side == 0.0F ? 0.30F : 0.58F;
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.setColorRGBA_F(light[0], light[1], light[2],
                left * bottomFactor);
        tessellator.addVertex(xMin, yMax, 0.0D);
        tessellator.setColorRGBA_F(light[0], light[1], light[2],
                right * bottomFactor);
        tessellator.addVertex(xMax, yMax, 0.0D);
        tessellator.setColorRGBA_F(light[0], light[1], light[2], right);
        tessellator.addVertex(xMax, yMin, 0.0D);
        tessellator.setColorRGBA_F(light[0], light[1], light[2], left);
        tessellator.addVertex(xMin, yMin, 0.0D);
        tessellator.draw();
    }

    // Each cloud has a fixed number and rain is a threshold against it, so a front rolls in cloud
    // by cloud. Regional weather would go here if we ever get it.
    static float[] resolveWeather(
            int cellX, int cellY, int seed, float rain, float thunder) {
        float wetness = cellNoise(cellX, cellY, seed + 26);
        if (wetness < Math.max(0.0F, Math.min(1.0F, thunder))) {
            return THUNDER_CLOUD;
        }
        if (wetness < Math.max(0.0F, Math.min(1.0F, rain))) {
            return RAIN_CLOUD;
        }
        return FAIR_CLOUD;
    }
}
