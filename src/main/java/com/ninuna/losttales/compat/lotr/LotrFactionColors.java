package com.ninuna.losttales.compat.lotr;

import com.ninuna.losttales.gui.style.LostTalesColors;
import lotr.common.fac.LOTRFaction;

// Every faction colour in the chat comes from here. LOTR's UNALIGNED is pure black, which can't be
// read on the chat, so it uses rose beige instead.
public final class LotrFactionColors {

    private LotrFactionColors() {}

    public static int forFactionId(String factionId, int fallback) {
        if (LotrCharacterAdapter.UNALIGNED_FACTION_ID.equals(
                LotrCharacterAdapter.normalizeFactionId(factionId))) {
            return readable(0, fallback);
        }
        int color = LotrCharacterAdapter.getInstance().getFactionColor(factionId, fallback);
        return readable(color, fallback);
    }

    public static int forFaction(LOTRFaction faction, int fallback) {
        if (faction == null) {
            return fallback & 0xFFFFFF;
        }
        try {
            return readable(faction.getFactionColor() & 0xFFFFFF, fallback);
        } catch (LinkageError incompatible) {
            return fallback & 0xFFFFFF;
        } catch (RuntimeException failed) {
            return fallback & 0xFFFFFF;
        }
    }

    private static int readable(int color, int fallback) {
        if ((color & 0xFFFFFF) == 0 && (fallback & 0xFFFFFF) != 0) {
            return LostTalesColors.rgb(LostTalesColors.ROSE_BEIGE);
        }
        return color & 0xFFFFFF;
    }
}
