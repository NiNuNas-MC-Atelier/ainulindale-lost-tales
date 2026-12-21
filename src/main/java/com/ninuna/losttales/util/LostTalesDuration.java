package com.ninuna.losttales.util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;

public final class LostTalesDuration {
    public static final String PREFIX = "losttales.duration.";
    public static final String JOIN_KEY = PREFIX + "join";

    public enum Unit {
        DAYS("days"),
        HOURS("hours"),
        MINUTES("minutes"),
        SECONDS("seconds");

        private final String key;

        Unit(String id) {
            this.key = PREFIX + id;
        }

        public String getKey() {
            return this.key;
        }
    }

    private final List<Unit> units;
    private final List<Long> counts;

    private LostTalesDuration(List<Unit> units, List<Long> counts) {
        this.units = units;
        this.counts = counts;
    }

    public static LostTalesDuration of(long count, Unit unit) {
        return new LostTalesDuration(Collections.<Unit>emptyList(),
                Collections.<Long>emptyList()).and(count, unit);
    }

    public LostTalesDuration and(long count, Unit unit) {
        if (unit == null) {
            throw new IllegalArgumentException("every part of a duration needs a unit");
        }
        List<Unit> units = new ArrayList<Unit>(this.units);
        List<Long> counts = new ArrayList<Long>(this.counts);
        units.add(unit);
        counts.add(Long.valueOf(count));
        return new LostTalesDuration(units, counts);
    }

    public String write(LostTalesWords words) {
        String written = words.format(this.units.get(0).getKey(), this.counts.get(0));
        for (int index = 1; index < this.units.size(); index++) {
            written = words.format(JOIN_KEY, written, words.format(
                    this.units.get(index).getKey(), this.counts.get(index)));
        }
        return written;
    }

    public String write() {
        return write(LostTalesWords.LANG);
    }

    public IChatComponent component() {
        IChatComponent written = new ChatComponentTranslation(
                this.units.get(0).getKey(), this.counts.get(0));
        for (int index = 1; index < this.units.size(); index++) {
            written = new ChatComponentTranslation(JOIN_KEY, written,
                    new ChatComponentTranslation(this.units.get(index).getKey(),
                            this.counts.get(index)));
        }
        return written;
    }
}
