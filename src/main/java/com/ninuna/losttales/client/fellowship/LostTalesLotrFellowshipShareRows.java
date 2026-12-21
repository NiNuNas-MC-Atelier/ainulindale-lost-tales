package com.ninuna.losttales.client.fellowship;

import com.ninuna.losttales.fellowship.sync.FellowshipStateSnapshot;
import lotr.common.LOTRPlayerData;
import lotr.common.fellowship.LOTRFellowshipClient;

import java.util.ArrayList;
import java.util.UUID;

public final class LostTalesLotrFellowshipShareRows {
    private LostTalesLotrFellowshipShareRows() {}

    // Coremod hook where LOTR's map finds a fellowship by name. Falls back to LOTR's answer.
    public static LOTRFellowshipClient fellowshipByName(LOTRPlayerData data, String name) {
        try {
            FellowshipStateSnapshot state = ClientFellowshipStateCache.getSnapshot();
            if (state == null || !state.isAvailable()) {
                return data.getClientFellowshipByName(name);
            }
            for (LOTRFellowshipClient fellowship
                    : new ArrayList<LOTRFellowshipClient>(data.getClientFellowships())) {
                if (fellowship != null && name != null
                        && name.equalsIgnoreCase(fellowship.getName())
                        && state.mayShareInto(fellowship.getFellowshipID())) {
                    return fellowship;
                }
            }
            return null;
        } catch (RuntimeException unreadable) {
            return data.getClientFellowshipByName(name);
        }
    }

    public static boolean mayShareInto(UUID lotrFellowshipId) {
        FellowshipStateSnapshot state = ClientFellowshipStateCache.getSnapshot();
        return state == null || !state.isAvailable() || state.mayShareInto(lotrFellowshipId);
    }
}
