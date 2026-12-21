package com.ninuna.losttales.mapmarker;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class LostTalesWaystoneVisits {
    public static final long TRAVEL_WINDOW_MILLIS = 120000L;
    private static final long NO_WINDOW = Long.MIN_VALUE;

    private static final Map<UUID, Visit> VISITS = new HashMap<UUID, Visit>();

    private LostTalesWaystoneVisits() {}

    public static synchronized void opened(UUID playerId, String markerId,
                                           int dimensionId, int x, int y,
                                           int z) {
        if (playerId != null && markerId != null) {
            VISITS.put(playerId, new Visit(markerId, dimensionId, x, y, z,
                    NO_WINDOW));
        }
    }

    public static synchronized void destinations(UUID playerId,
                                                 String markerId,
                                                 int dimensionId, int x,
                                                 int y, int z,
                                                 long nowMillis) {
        if (playerId != null && markerId != null) {
            VISITS.put(playerId, new Visit(markerId, dimensionId, x, y, z,
                    nowMillis + TRAVEL_WINDOW_MILLIS));
        }
    }

    public static synchronized boolean takeTravel(UUID playerId,
                                                  String markerId,
                                                  int dimensionId, int x,
                                                  int y, int z,
                                                  long nowMillis) {
        Visit visit = playerId == null ? null : VISITS.get(playerId);
        if (visit == null) {
            return false;
        }
        boolean open = visit.windowEnds != NO_WINDOW
                && nowMillis <= visit.windowEnds
                && visit.isAt(markerId, dimensionId, x, y, z);
        VISITS.put(playerId, new Visit(visit.markerId, visit.dimensionId,
                visit.x, visit.y, visit.z, NO_WINDOW));
        return open;
    }

    public static synchronized Visit get(UUID playerId) {
        return playerId == null ? null : VISITS.get(playerId);
    }

    public static synchronized void forget(UUID playerId) {
        if (playerId != null) {
            VISITS.remove(playerId);
        }
    }

    public static synchronized void clear() {
        VISITS.clear();
    }

    public static final class Visit {
        private final String markerId;
        private final int dimensionId;
        private final int x;
        private final int y;
        private final int z;
        private final long windowEnds;

        private Visit(String markerId, int dimensionId, int x, int y, int z,
                      long windowEnds) {
            this.markerId = markerId;
            this.dimensionId = dimensionId;
            this.x = x;
            this.y = y;
            this.z = z;
            this.windowEnds = windowEnds;
        }

        boolean isAt(String marker, int dimension, int blockX, int blockY,
                     int blockZ) {
            return this.markerId.equals(marker)
                    && this.dimensionId == dimension && this.x == blockX
                    && this.y == blockY && this.z == blockZ;
        }

        public String getMarkerId() { return this.markerId; }
        public int getDimensionId() { return this.dimensionId; }
        public int getX() { return this.x; }
        public int getY() { return this.y; }
        public int getZ() { return this.z; }
    }
}
