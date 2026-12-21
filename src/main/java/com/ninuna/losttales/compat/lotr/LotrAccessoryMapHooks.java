package com.ninuna.losttales.compat.lotr;

import com.mojang.authlib.GameProfile;
import com.ninuna.losttales.accessory.effect.AccessoryEffectService;
import com.ninuna.losttales.util.LostTalesLog;
import lotr.common.network.LOTRPacketUpdatePlayerLocations;

import java.util.UUID;

// Keeps hidden players out of LOTR's map location packet. The coremod calls
// #addPlayerLocationIfVisible in place of LOTR's addPlayerLocation. A player whose state can't be
// read is shown, as LOTR would.
public final class LotrAccessoryMapHooks {
    private static volatile boolean failureLogged;

    private LotrAccessoryMapHooks() {}

    public static void addPlayerLocationIfVisible(
            LOTRPacketUpdatePlayerLocations packet,
            GameProfile profile, double x, double z) {
        if (packet != null && profile != null && !hidden(profile)) {
            packet.addPlayerLocation(profile, x, z);
        }
    }

    private static boolean hidden(GameProfile profile) {
        try {
            UUID id = profile.getId();
            return id == null || AccessoryEffectService.isConcealed(id);
        } catch (RuntimeException failure) {
            logOnce(failure);
        } catch (LinkageError incompatible) {
            logOnce(incompatible);
        }
        return false;
    }

    private static void logOnce(Throwable failure) {
        if (failureLogged) {
            return;
        }
        failureLogged = true;
        LostTalesLog.warning("Concealment failed on LOTR's map locations, concealed players may"
                + " show there: %s", failure.toString());
    }
}
