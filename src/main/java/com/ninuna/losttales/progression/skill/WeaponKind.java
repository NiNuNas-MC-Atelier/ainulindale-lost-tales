package com.ninuna.losttales.progression.skill;

import java.util.Locale;

// LOTR has no class for maces, so a mace is a hammer, and a halberd or longspear is a pike.
public enum WeaponKind {
    SWORD,
    DAGGER,
    BATTLEAXE,
    AXE,
    HAMMER,
    SPEAR,
    POLEARM,
    PIKE,
    LANCE,
    BOW,
    CROSSBOW,
    THROWING_AXE,
    SLING,
    BLOWGUN,
    PICKAXE,
    SHOVEL;

    public String word() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static WeaponKind fromWord(String word) {
        if (word == null) {
            return null;
        }
        for (WeaponKind kind : values()) {
            if (kind.word().equals(word)) {
                return kind;
            }
        }
        return null;
    }

    public static boolean isNamed(String word) {
        return fromWord(word) != null
                || word != null && word.indexOf(':') > 0 && word.indexOf(':') < word.length() - 1;
    }
}
