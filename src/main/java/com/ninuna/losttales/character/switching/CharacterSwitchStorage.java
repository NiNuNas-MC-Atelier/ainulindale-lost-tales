package com.ninuna.losttales.character.switching;

import com.ninuna.losttales.util.LostTalesDimensionHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;

public final class CharacterSwitchStorage {

    private CharacterSwitchStorage() {}

    public static CharacterSwitchWorldData get(World world) {
        WorldServer overworld = LostTalesDimensionHelper.overworld(world);
        MapStorage storage = overworld.mapStorage;
        CharacterSwitchWorldData data = (CharacterSwitchWorldData) storage.loadData(
                CharacterSwitchWorldData.class,
                CharacterSwitchWorldData.DATA_NAME);
        if (data == null) {
            data = new CharacterSwitchWorldData(CharacterSwitchWorldData.DATA_NAME);
            storage.setData(CharacterSwitchWorldData.DATA_NAME, data);
            data.markDirty();
        }
        return data;
    }

    public static void flush(World world) {
        LostTalesDimensionHelper.flushOverworldStorage(world);
    }
}
