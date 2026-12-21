package com.ninuna.losttales.armour;

import java.util.Locale;

public enum ArmourWeight {
    LIGHT,
    HEAVY,
    NEITHER;

    public String word() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean counts() {
        return this != NEITHER;
    }

    public static ArmourWeight fromWord(String word) {
        if (word == null) {
            return null;
        }
        for (ArmourWeight weight : values()) {
            if (weight.word().equals(word)) {
                return weight;
            }
        }
        return null;
    }
}
