package com.ninuna.losttales.progression.deed;

import com.ninuna.losttales.gui.style.LostTalesColors;
import java.util.Locale;

public enum DeedCategory {
    GROWTH(LostTalesColors.HONEY),
    JOURNEYS(LostTalesColors.FERN_GREEN),
    FOES(LostTalesColors.CRIMSON),
    TALES(LostTalesColors.STEEL_BLUE);

    private final int colour;

    DeedCategory(int colour) {
        this.colour = colour;
    }

    public String word() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String lotrName() {
        return "LOSTTALES_" + name();
    }

    public int colour() {
        return this.colour & 0xFFFFFF;
    }

    public static DeedCategory fromWord(String word) {
        for (DeedCategory category : values()) {
            if (category.word().equals(word)) {
                return category;
            }
        }
        return null;
    }
}
