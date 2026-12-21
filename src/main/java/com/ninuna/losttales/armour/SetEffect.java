package com.ninuna.losttales.armour;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public enum SetEffect {
    PROTECTION,
    SPEED,
    KNOCKBACK,
    FIRE,
    FALLS,
    ARROWS,
    POISON,
    EXPERIENCE;

    public String word() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static SetEffect fromWord(String word) {
        if (word == null) {
            return null;
        }
        for (SetEffect effect : values()) {
            if (effect.word().equals(word)) {
                return effect;
            }
        }
        return null;
    }

    public static List<String> words() {
        List<String> words = new ArrayList<String>();
        for (SetEffect effect : values()) {
            words.add(effect.word());
        }
        return words;
    }
}
