package com.ninuna.losttales.quest;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// Touching it again within #PAUSE_TICKS does nothing, so a LOTR NPC's own talk, trade or hire goes
// through.
public final class QuestOfferPause {
    public static final long PAUSE_TICKS = 600L;

    private static final Map<UUID, long[]> PAUSES = new HashMap<UUID, long[]>();

    private QuestOfferPause() {}

    public static synchronized void offered(UUID player, int entityId, long now) {
        if (player != null) {
            PAUSES.put(player, new long[] { entityId, now + PAUSE_TICKS });
        }
    }

    public static synchronized boolean isPaused(UUID player, int entityId, long now) {
        long[] pause = player == null ? null : PAUSES.get(player);
        if (pause == null) {
            return false;
        }
        if (now >= pause[1]) {
            PAUSES.remove(player);
            return false;
        }
        return pause[0] == entityId;
    }

    public static synchronized void forget(UUID player) {
        if (player != null) {
            PAUSES.remove(player);
        }
    }

    public static synchronized void clear() {
        PAUSES.clear();
    }
}
