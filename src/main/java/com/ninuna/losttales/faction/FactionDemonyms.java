package com.ninuna.losttales.faction;

import com.ninuna.losttales.compat.lotr.LotrCharacterAdapter;
import com.ninuna.losttales.util.LostTalesWords;
import java.util.Locale;

// What a faction's people are called, like a Galadhrim Miner for Lothlórien. LOTR has no such
// string, so the exceptions are lang lines like losttales.faction.demonym.LOTHLORIEN=Galadhrim. A
// faction without one keeps its name, which fits Gondor, Mordor and the like.
public final class FactionDemonyms {
    private static final String KEY_PREFIX = "losttales.faction.demonym.";

    private FactionDemonyms() {}

    public static String of(String factionId, String factionDisplayName) {
        return of(LostTalesWords.LANG, factionId, factionDisplayName);
    }

    public static String of(LostTalesWords words, String factionId,
                            String factionDisplayName) {
        String fallback = factionDisplayName == null
                ? "" : factionDisplayName.trim();
        String key = keyFor(factionId);
        if (key.length() == 0) {
            return fallback;
        }
        String demonym = words.format(key);
        if (demonym == null || demonym.length() == 0
                || demonym.equals(key)) {
            return fallback;
        }
        demonym = demonym.trim();
        return demonym.length() == 0 ? fallback : demonym;
    }

    // The code name is the part after lotr:, upper case, as LOTR keys its faction strings.
    static String keyFor(String factionId) {
        String normalized = LotrCharacterAdapter.normalizeFactionId(factionId);
        if (normalized.length() == 0) {
            return "";
        }
        String codeName = normalized.substring(
                LotrCharacterAdapter.ID_PREFIX.length());
        return KEY_PREFIX + codeName.toUpperCase(Locale.ROOT);
    }
}
