package com.ninuna.losttales.quest.missive;

import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.util.LostTalesDimensionHelper;
import com.ninuna.losttales.util.LostTalesLog;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapStorage;

public final class MissivesTaken {
    static final int LONGEST_NOTICE_DAYS = 30;

    private MissivesTaken() {}

    static long keepTicks(boolean noticesExpire) {
        return noticesExpire ? LONGEST_NOTICE_DAYS * 24000L : 0L;
    }

    public static MissiveBoardStateReason refusal(World world,
                                                  LostTalesMissiveData missive) {
        if (missive == null) {
            return MissiveBoardStateReason.DAMAGED;
        }
        if (world != null && MissiveNotice.isPast(
                missive.getGenerationWorldTime(),
                LostTalesConfig.getMissiveBoardNoticeExpirationTicks(),
                world.getTotalWorldTime())) {
            return MissiveBoardStateReason.EXPIRED;
        }
        MissivesTakenWorldData data = of(world);
        if (data == null || !data.isUsable()) {
            if (data != null && data.firstRefusal()) {
                LostTalesLog.warning("Could not read the record of taken missives in this"
                        + " world. No missive can be accepted until it can be read");
            }
            return MissiveBoardStateReason.NOT_NOW;
        }
        return data.wasTaken(missive.getQuestId())
                ? MissiveBoardStateReason.TAKEN_BEFORE : null;
    }

    public static boolean record(World world, LostTalesMissiveData missive) {
        MissivesTakenWorldData data = of(world);
        if (data == null || missive == null) {
            return false;
        }
        boolean taken = data.take(missive.getQuestId(),
                missive.getGenerationWorldTime(), world.getTotalWorldTime(),
                keepTicks(LostTalesConfig.expireMissiveBoardNotices));
        if (!taken && data.isUsable()
                && data.size() >= MissivesTakenWorldData.MAX_ENTRIES
                && data.firstRefusal()) {
            LostTalesLog.warning("The record of taken missives in this world is full (%s). No"
                    + " missive can be accepted until older ones are forgotten",
                    Integer.valueOf(MissivesTakenWorldData.MAX_ENTRIES));
        }
        return taken;
    }

    static MissivesTakenWorldData of(World world) {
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
        MissivesTakenWorldData data = (MissivesTakenWorldData) storage.loadData(
                MissivesTakenWorldData.class, MissivesTakenWorldData.DATA_NAME);
        if (data == null) {
            data = new MissivesTakenWorldData(MissivesTakenWorldData.DATA_NAME);
            storage.setData(MissivesTakenWorldData.DATA_NAME, data);
        }
        return data;
    }
}
