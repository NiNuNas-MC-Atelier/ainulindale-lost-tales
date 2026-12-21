package com.ninuna.losttales.quest;

import com.ninuna.losttales.util.LostTalesDimensionHelper;
import com.ninuna.losttales.util.LostTalesLog;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapStorage;

final class StartersUsed {
    enum Standing {
        UNUSED,
        USED,
        NOT_NOW
    }

    private StartersUsed() {}

    static Standing standing(World world, ItemStack starter) {
        StartersUsedWorldData data = of(world);
        if (data == null || !data.isUsable()) {
            if (data != null && data.firstRefusal()) {
                LostTalesLog.warning("Could not read the record of used quest starters in this"
                        + " world. No starter can start a quest until it can be read");
            }
            return Standing.NOT_NOW;
        }
        return data.wasUsed(QuestStarters.nonceOf(starter)) ? Standing.USED : Standing.UNUSED;
    }

    static boolean record(World world, ItemStack starter) {
        StartersUsedWorldData data = of(world);
        if (data == null) {
            return false;
        }
        boolean recorded = data.use(QuestStarters.nonceOf(starter));
        if (!recorded && data.isUsable()
                && data.size() >= StartersUsedWorldData.MAX_ENTRIES
                && data.firstRefusal()) {
            LostTalesLog.warning("The record of used quest starters in this world is full (%s)."
                    + " No starter can start a quest until there is room",
                    Integer.valueOf(StartersUsedWorldData.MAX_ENTRIES));
        }
        return recorded;
    }

    private static StartersUsedWorldData of(World world) {
        if (world == null || world.isRemote) {
            return null;
        }
        MapStorage storage;
        try {
            storage = LostTalesDimensionHelper.overworld(world).mapStorage;
        } catch (IllegalStateException noOverworld) {
            return null;
        }
        if (storage == null) {
            return null;
        }
        StartersUsedWorldData data = (StartersUsedWorldData) storage.loadData(
                StartersUsedWorldData.class, StartersUsedWorldData.DATA_NAME);
        if (data == null) {
            data = new StartersUsedWorldData(StartersUsedWorldData.DATA_NAME);
            storage.setData(StartersUsedWorldData.DATA_NAME, data);
        }
        return data;
    }
}
