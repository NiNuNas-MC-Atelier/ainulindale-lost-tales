package com.ninuna.losttales.client.mapmarker;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.Set;
import lotr.common.world.biome.LOTRBiome;
import lotr.common.world.genlayer.LOTRGenLayerWorld;

// Everything comes from LOTR's biome image, without world access. Both checks fail closed if LOTR's
// data changes.
@SideOnly(Side.CLIENT)
enum LostTalesMapTerrain implements
        LostTalesMapDecorationPlacement.GroundSampler {
    OPEN_WATER,
    NAVIGABLE_WATER,
    FOREST,
    MOUNTAIN;

    // Well between open country and forest, so it doesn't need retuning when LOTR adjusts a biome.
    private static final int FOREST_TREES_PER_CHUNK = 6;
    private static final String MOUNTAIN_FIELD_MARKER = "mountain";

    private static Set<Integer> mountainBiomeIds;
    private static boolean mountainIdsResolved;

    @Override
    public boolean matches(int mapX, int mapY) {
        LOTRBiome biome = biomeAt(mapX, mapY);
        if (biome == null) {
            return false;
        }
        switch (this) {
            case OPEN_WATER:
                return biome == LOTRBiome.ocean || biome == LOTRBiome.lake;
            case NAVIGABLE_WATER:
                return biome == LOTRBiome.ocean || biome == LOTRBiome.lake
                        || biome == LOTRBiome.river;
            case FOREST:
                return treesPerChunk(biome) >= FOREST_TREES_PER_CHUNK;
            case MOUNTAIN:
                return isMountain(biome);
            default:
                return false;
        }
    }

    private static LOTRBiome biomeAt(int mapX, int mapY) {
        try {
            return LOTRGenLayerWorld.getBiomeOrOcean(mapX, mapY);
        } catch (Throwable ignored) {
            return null;
        }
    }

    static boolean isLand(int mapX, int mapY) {
        LOTRBiome biome = biomeAt(mapX, mapY);
        return biome != null && biome != LOTRBiome.ocean
                && biome != LOTRBiome.lake;
    }

    private static int treesPerChunk(LOTRBiome biome) {
        try {
            return biome.decorator == null
                    ? 0 : biome.decorator.treesPerChunk;
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private static boolean isMountain(LOTRBiome biome) {
        Set<Integer> ids = mountainIds();
        try {
            return ids != null
                    && ids.contains(Integer.valueOf(biome.biomeID));
        } catch (Throwable ignored) {
            return false;
        }
    }

    // Found by LOTR's own field names, so a new range needs no change here and a renamed field
    // doesn't crash.
    private static synchronized Set<Integer> mountainIds() {
        if (mountainIdsResolved) {
            return mountainBiomeIds;
        }
        mountainIdsResolved = true;
        try {
            HashSet<Integer> ids = new HashSet<Integer>();
            Field[] fields = LOTRBiome.class.getFields();
            for (int index = 0; index < fields.length; index++) {
                Field field = fields[index];
                if (!Modifier.isStatic(field.getModifiers())
                        || !LOTRBiome.class.isAssignableFrom(
                                field.getType())
                        || !field.getName().toLowerCase()
                                .contains(MOUNTAIN_FIELD_MARKER)) {
                    continue;
                }
                Object value = field.get(null);
                if (value instanceof LOTRBiome) {
                    ids.add(Integer.valueOf(((LOTRBiome)value).biomeID));
                }
            }
            mountainBiomeIds = ids.isEmpty() ? null : ids;
        } catch (Throwable ignored) {
            mountainBiomeIds = null;
        }
        return mountainBiomeIds;
    }

    static boolean isMapImageReady() {
        try {
            return LOTRGenLayerWorld.loadedBiomeImage()
                    && LOTRGenLayerWorld.imageWidth > 0
                    && LOTRGenLayerWorld.imageHeight > 0;
        } catch (Throwable ignored) {
            return false;
        }
    }

    static synchronized void clear() {
        mountainBiomeIds = null;
        mountainIdsResolved = false;
    }
}
