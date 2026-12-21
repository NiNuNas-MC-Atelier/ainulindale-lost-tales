package com.ninuna.losttales.compat.lotr;

import com.ninuna.losttales.LostTalesMetaData;
import cpw.mods.fml.common.FMLLog;
import java.lang.reflect.Field;
import lotr.common.quest.LOTRMiniQuest;
import net.minecraft.util.ChunkCoordinates;
import org.apache.commons.lang3.tuple.Pair;

// getLastLocation() only gives the coordinates. The dimension sits in the private lastLocation
// pair. The field's shape is checked once, so a LOTR version that moved it only costs a marker.
public final class LotrMiniQuestLocationAccess {

    private static final Field LAST_LOCATION = findLastLocation();
    private static boolean failureLogged;

    private LotrMiniQuestLocationAccess() {}

    public static Location lastLocation(LOTRMiniQuest quest) {
        if (quest == null || LAST_LOCATION == null) {
            return null;
        }
        Object value;
        try {
            value = LAST_LOCATION.get(quest);
        } catch (IllegalAccessException unreadable) {
            logFailure(unreadable);
            return null;
        } catch (RuntimeException unreadable) {
            logFailure(unreadable);
            return null;
        }
        if (!(value instanceof Pair)) {
            return null;
        }
        Object where = ((Pair<?, ?>)value).getLeft();
        Object dimension = ((Pair<?, ?>)value).getRight();
        if (!(where instanceof ChunkCoordinates) || !(dimension instanceof Number)) {
            return null;
        }
        return new Location((ChunkCoordinates)where,
                ((Number)dimension).intValue());
    }

    public static final class Location {
        private final ChunkCoordinates coordinates;
        private final int dimensionId;

        Location(ChunkCoordinates coordinates, int dimensionId) {
            this.coordinates = coordinates;
            this.dimensionId = dimensionId;
        }

        public ChunkCoordinates getCoordinates() { return this.coordinates; }
        public int getDimensionId() { return this.dimensionId; }
    }

    private static Field findLastLocation() {
        try {
            Field field = LOTRMiniQuest.class.getDeclaredField("lastLocation");
            if (field.getType() != Pair.class) {
                return null;
            }
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException missing) {
            return null;
        } catch (SecurityException refused) {
            return null;
        }
    }

    private static synchronized void logFailure(Throwable failure) {
        if (failureLogged) {
            return;
        }
        failureLogged = true;
        FMLLog.warning("[%s] Could not read a LOTR quest's last location"
                + " (LOTRMiniQuest.lastLocation), so its quests have no map marker (%s)",
                LostTalesMetaData.MOD_ID,
                failure == null ? "no such field" : failure.toString());
    }
}
