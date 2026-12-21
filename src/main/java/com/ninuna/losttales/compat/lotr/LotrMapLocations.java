package com.ninuna.losttales.compat.lotr;

import com.ninuna.losttales.util.LostTalesLog;
import lotr.common.LOTRConfig;
import lotr.common.LOTRLevelData;
import lotr.common.LOTRPlayerData;
import net.minecraft.entity.player.EntityPlayer;

// An admin hidden from the map always stays hidden. LOTR's Force map locations hides everyone at 1
// and shows everyone at 2. Otherwise the player's own setting decides. Unread or unreadable data
// counts as hidden.
public final class LotrMapLocations {
    static final int FORCE_HIDDEN = 1;
    static final int FORCE_SHOWN = 2;

    private static boolean warned;

    private LotrMapLocations() {}

    public static boolean hidden(int forceMapLocations, boolean hidesOwnPlace,
                                 boolean adminHidden) {
        if (adminHidden || forceMapLocations == FORCE_HIDDEN) {
            return true;
        }
        return forceMapLocations != FORCE_SHOWN && hidesOwnPlace;
    }

    public static boolean hides(EntityPlayer player) {
        if (player == null) {
            return true;
        }
        try {
            // Before LOTR reads its player data nobody's choice is known.
            if (LOTRLevelData.needsLoad) {
                return true;
            }
            LOTRPlayerData data = LOTRLevelData.getData(player);
            if (data == null) {
                warn("no LOTR data for " + player.getCommandSenderName());
                return true;
            }
            return hidden(LOTRConfig.forceMapLocations, data.getHideMapLocation(),
                    data.getAdminHideMap());
        } catch (RuntimeException failure) {
            warn(failure.toString());
            return true;
        } catch (LinkageError error) {
            warn(error.toString());
            return true;
        }
    }

    private static synchronized void warn(String reason) {
        if (!warned) {
            warned = true;
            LostTalesLog.warning("Could not read whether a player hides on LOTR's map, so their"
                    + " location is not shared: %s", reason);
        }
    }
}
