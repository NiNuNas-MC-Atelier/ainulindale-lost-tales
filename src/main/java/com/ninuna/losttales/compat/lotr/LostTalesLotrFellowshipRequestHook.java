package com.ninuna.losttales.compat.lotr;

import lotr.common.LOTRPlayerData;
import lotr.common.fellowship.LOTRFellowship;
import lotr.common.fellowship.LOTRFellowshipData;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

// Coremod hooks where LOTR's fellowship requests find their fellowship. Every fellowship is ours,
// so LOTR's requests are refused.
public final class LostTalesLotrFellowshipRequestHook {
    private LostTalesLotrFellowshipRequestHook() {}

    public static LOTRFellowship refuse(LOTRFellowship fellowship) {
        return null;
    }

    public static boolean refusesCreation() {
        return true;
    }

    public static LOTRFellowship shareInto(LOTRPlayerData data, String name) {
        try {
            List<LOTRFellowship> listed = new ArrayList<LOTRFellowship>();
            for (UUID id : new ArrayList<UUID>(data.getFellowshipIDs())) {
                LOTRFellowship fellowship = LOTRFellowshipData.getActiveFellowship(id);
                if (fellowship != null) {
                    listed.add(fellowship);
                }
            }
            return firstToShareInto(listed, name, LotrFellowshipMirror.heldForTheRecordIds());
        } catch (RuntimeException unreadable) {
            return data.getFellowshipByName(name);
        }
    }

    static LOTRFellowship firstToShareInto(List<LOTRFellowship> listed, String name,
                                           Set<UUID> heldForTheRecord) {
        if (name == null) {
            return null;
        }
        for (LOTRFellowship fellowship : listed) {
            if (name.equalsIgnoreCase(fellowship.getName())
                    && !heldForTheRecord.contains(fellowship.getFellowshipID())) {
                return fellowship;
            }
        }
        return null;
    }
}
