package com.ninuna.losttales.util;

import java.util.Locale;
import lotr.common.LOTRDimension;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;

public final class LostTalesDimensionHelper {
    private LostTalesDimensionHelper() {}

    // Throws when neither is there, since a store can't be read from nowhere.
    public static WorldServer overworld(World world) {
        MinecraftServer server = MinecraftServer.getServer();
        if (server != null) {
            WorldServer overworld = server.worldServerForDimension(0);
            if (overworld != null) {
                return overworld;
            }
        }
        if (world instanceof WorldServer && world.provider.dimensionId == 0) {
            return (WorldServer)world;
        }
        throw new IllegalStateException(
                "Unable to resolve the server overworld for world storage");
    }

    public static void flushOverworldStorage(World world) {
        overworld(world).mapStorage.saveAllData();
    }

    public static int parseDimensionId(String dimensionName, int fallback) {
        if (dimensionName == null || dimensionName.length() == 0) {
            return fallback;
        }

        String normalized = dimensionName.toLowerCase(Locale.ROOT).trim();
        try {
            return Integer.parseInt(normalized);
        } catch (NumberFormatException ignored) {}

        if ("minecraft:overworld".equals(normalized) || "overworld".equals(normalized)) {
            return 0;
        }
        if ("minecraft:the_nether".equals(normalized) || "minecraft:nether".equals(normalized) || "the_nether".equals(normalized) || "nether".equals(normalized)) {
            return -1;
        }
        if ("minecraft:the_end".equals(normalized) || "minecraft:end".equals(normalized) || "the_end".equals(normalized) || "end".equals(normalized)) {
            return 1;
        }
        if ("lotr:middle_earth".equals(normalized) || "lotr:middle-earth".equals(normalized) || "middle_earth".equals(normalized) || "middle-earth".equals(normalized) || "middleearth".equals(normalized)) {
            return LOTRDimension.MIDDLE_EARTH.dimensionID;
        }
        if ("lotr:utumno".equals(normalized) || "utumno".equals(normalized)) {
            return LOTRDimension.UTUMNO.dimensionID;
        }

        return fallback;
    }
}
