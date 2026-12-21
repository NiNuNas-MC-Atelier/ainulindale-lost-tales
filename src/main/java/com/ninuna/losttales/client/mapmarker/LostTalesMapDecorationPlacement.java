package com.ninuna.losttales.client.mapmarker;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
final class LostTalesMapDecorationPlacement {
    static final int PROBE_SAMPLES = 16;
    private static final double[] PROBE_COS = new double[PROBE_SAMPLES];
    private static final double[] PROBE_SIN = new double[PROBE_SAMPLES];
    static {
        for (int sample = 0; sample < PROBE_SAMPLES; sample++) {
            double angle = Math.PI * 2.0D * sample / PROBE_SAMPLES;
            PROBE_COS[sample] = Math.cos(angle);
            PROBE_SIN[sample] = Math.sin(angle);
        }
    }
    static final int MIN_MATCHING_SAMPLES = 10;

    private LostTalesMapDecorationPlacement() {}

    interface GroundSampler {
        boolean matches(int mapX, int mapY);
    }

    // Two rings, since one can't tell a sea from a river.
    static boolean isBroadSite(
            GroundSampler sampler, int mapX, int mapY, int radius) {
        if (sampler == null || radius <= 0
                || !sampler.matches(mapX, mapY)) {
            return false;
        }
        return isMostly(sampler, mapX, mapY, radius)
                && isMostly(sampler, mapX, mapY, radius * 2);
    }

    // Ships need water with land in sight. A ship in the middle of the sea is just a speck.
    static boolean isShoreSite(
            GroundSampler sampler, int mapX, int mapY, int radius) {
        if (sampler == null || radius <= 0
                || !sampler.matches(mapX, mapY)) {
            return false;
        }
        int water = countRing(sampler, mapX, mapY, radius);
        return water >= MIN_SHORE_WATER && water <= MAX_SHORE_WATER;
    }

    static final int MIN_SHORE_WATER = 4;
    static final int MAX_SHORE_WATER = 13;

    static float coastalWaterWeight(
            GroundSampler water, int mapX, int mapY, int radius) {
        if (water == null || radius <= 0 || !water.matches(mapX, mapY)) {
            return 0.0F;
        }
        final int rings = 6;
        for (int ring = 1; ring <= rings; ring++) {
            float probeRadius = radius * ring / (float)rings;
            int land = 0;
            for (int sample = 0; sample < PROBE_SAMPLES; sample++) {
                int probeX = mapX + (int)Math.round(
                        PROBE_COS[sample] * probeRadius);
                int probeY = mapY + (int)Math.round(
                        PROBE_SIN[sample] * probeRadius);
                if (!water.matches(probeX, probeY)) {
                    land++;
                }
            }
            if (land > 0) {
                float nearness = 1.0F - (ring - 0.5F) / rings;
                float coverage = land / (float)PROBE_SAMPLES;
                return nearness * nearness
                        * (0.72F + coverage * 0.28F);
            }
        }
        return 0.0F;
    }

    private static boolean isMostly(
            GroundSampler sampler, int mapX, int mapY, int radius) {
        return countRing(sampler, mapX, mapY, radius)
                >= MIN_MATCHING_SAMPLES;
    }

    private static int countRing(
            GroundSampler sampler, int mapX, int mapY, int radius) {
        int matching = 0;
        for (int sample = 0; sample < PROBE_SAMPLES; sample++) {
            int probeX = mapX + (int)Math.round(
                    PROBE_COS[sample] * radius);
            int probeY = mapY + (int)Math.round(
                    PROBE_SIN[sample] * radius);
            if (sampler.matches(probeX, probeY)) {
                matching++;
            }
        }
        return matching;
    }

    static boolean hasSite(int cellX, int cellY, int channel, float density) {
        return LostTalesLotrMapAtmosphere.cellNoise(
                cellX, cellY, channel) < density;
    }

    static boolean hasClusteredSite(int cellX, int cellY, int channel,
                                    float density, float cell,
                                    float clusterSize) {
        float weight = clusterWeight(
                (cellX + 0.5F) * cell, (cellY + 0.5F) * cell,
                channel, clusterSize);
        return hasSite(cellX, cellY, channel,
                Math.min(1.0F, density * weight));
    }

    private static final float MIN_CLUSTER_WEIGHT = 0.04F;
    private static final float MAX_CLUSTER_WEIGHT = 2.0F;

    static float clusterWeight(
            float mapX, float mapY, int channel, float clusterSize) {
        if (!(clusterSize > 0.0F)) {
            return 1.0F;
        }
        float broad = valueNoise(
                mapX / clusterSize, mapY / clusterSize, channel + 11);
        float fine = valueNoise(
                mapX / (clusterSize * 0.35F), mapY / (clusterSize * 0.35F),
                channel + 12);
        float field = broad * 0.68F + fine * 0.32F;
        return MIN_CLUSTER_WEIGHT
                + (MAX_CLUSTER_WEIGHT - MIN_CLUSTER_WEIGHT) * field * field;
    }

    private static float valueNoise(float x, float y, int channel) {
        int cellX = (int)Math.floor(x);
        int cellY = (int)Math.floor(y);
        float alongX = smoothstep(x - cellX);
        float alongY = smoothstep(y - cellY);
        float top = mix(
                LostTalesLotrMapAtmosphere.cellNoise(cellX, cellY, channel),
                LostTalesLotrMapAtmosphere.cellNoise(
                        cellX + 1, cellY, channel), alongX);
        float bottom = mix(
                LostTalesLotrMapAtmosphere.cellNoise(
                        cellX, cellY + 1, channel),
                LostTalesLotrMapAtmosphere.cellNoise(
                        cellX + 1, cellY + 1, channel), alongX);
        return mix(top, bottom, alongY);
    }

    private static float smoothstep(float value) {
        float clamped = Math.max(0.0F, Math.min(1.0F, value));
        return clamped * clamped * (3.0F - 2.0F * clamped);
    }

    private static float mix(float from, float to, float amount) {
        return from + (to - from) * amount;
    }

    static float siteX(int cellX, int cellY, int channel,
                       float cell, float jitter) {
        return (cellX + 0.5F + offset(cellX, cellY, channel + 1, jitter))
                * cell;
    }

    static float siteY(int cellX, int cellY, int channel,
                       float cell, float jitter) {
        return (cellY + 0.5F + offset(cellX, cellY, channel + 2, jitter))
                * cell;
    }

    static int sitePhase(int cellX, int cellY, int channel) {
        return (int)(LostTalesLotrMapAtmosphere.cellNoise(
                cellX, cellY, channel + 3) * 997.0F);
    }

    static int siteVariant(int cellX, int cellY, int channel, int variants) {
        if (variants <= 1) {
            return 0;
        }
        return (int)(LostTalesLotrMapAtmosphere.cellNoise(
                cellX, cellY, channel + 4) * variants) % variants;
    }

    static float siteScale(
            int cellX, int cellY, int channel, float spread) {
        return 1.0F + (LostTalesLotrMapAtmosphere.cellNoise(
                cellX, cellY, channel + 5) - 0.5F) * 2.0F * spread;
    }

    static boolean siteMirror(int cellX, int cellY, int channel) {
        return LostTalesLotrMapAtmosphere.cellNoise(
                cellX, cellY, channel + 6) < 0.5F;
    }

    private static float offset(
            int cellX, int cellY, int channel, float jitter) {
        return (LostTalesLotrMapAtmosphere.cellNoise(cellX, cellY, channel)
                - 0.5F) * 2.0F * jitter;
    }
}
