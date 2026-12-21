package com.ninuna.losttales.progression.skill;

import java.util.Locale;

public enum SkillAct {
    HIT(Measure.PER, 1.0D, true),
    KILL(Measure.PER, 0.5D, true),
    BLOCK(Measure.PER, 1.0D, true),
    ARMOUR(Measure.PER, 1.0D, false),
    RIDE(Measure.PER, 0.1D, false),
    FEED(Measure.PER, 1.0D, false),
    REPAIR(Measure.PER, 5.0D, false),
    BREW(Measure.PER, 2.0D, false),
    TAME(Measure.TABLE, 0.0D, false),
    BREED(Measure.TABLE, 0.0D, false),
    SMELT(Measure.TABLE, 0.0D, false),
    CRAFT(Measure.TABLE, 0.0D, false),
    HARVEST(Measure.TABLE, 0.0D, false),
    MINE(Measure.TABLE, 0.0D, false),
    QUEST(Measure.PER, 10.0D, false),
    DISCOVER(Measure.TABLE, 0.0D, false);

    public enum Measure {
        PER,
        TABLE
    }

    private final Measure measure;
    private final double defaultPer;
    private final boolean weapons;

    SkillAct(Measure measure, double defaultPer, boolean weapons) {
        this.measure = measure;
        this.defaultPer = defaultPer;
        this.weapons = weapons;
    }

    public Measure getMeasure() {
        return this.measure;
    }

    public double getDefaultPer() {
        return this.defaultPer;
    }

    public boolean takesWeapons() {
        return this.weapons;
    }

    public String word() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static SkillAct fromWord(String word) {
        if (word == null) {
            return null;
        }
        for (SkillAct act : values()) {
            if (act.word().equals(word)) {
                return act;
            }
        }
        return null;
    }
}
