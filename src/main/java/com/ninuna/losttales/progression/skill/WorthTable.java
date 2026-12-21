package com.ninuna.losttales.progression.skill;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

// Keys are an item, block or creature id, id@meta, ore:Name, food (per hunger point) or * for
// everything else. Anything not named is worth nothing.
public final class WorthTable {
    public static final String ANY = "*";
    public static final String FOOD = "food";
    public static final String ORE_PREFIX = "ore:";
    public static final WorthTable EMPTY =
            new WorthTable(new LinkedHashMap<String, Double>());

    private final Map<String, Double> entries;

    public WorthTable(Map<String, Double> entries) {
        this.entries = Collections.unmodifiableMap(
                new LinkedHashMap<String, Double>(entries));
    }

    public Map<String, Double> entries() {
        return this.entries;
    }

    public boolean isEmpty() {
        return this.entries.isEmpty();
    }

    public Double perFood() {
        return this.entries.get(FOOD);
    }
}
