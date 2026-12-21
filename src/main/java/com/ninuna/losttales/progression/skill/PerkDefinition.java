package com.ninuna.losttales.progression.skill;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// One perk of a skill tree: the skill level each rank needs, the perk before it, its effect and
// numbers, and whether it's on. Each rank costs a perk point.
public final class PerkDefinition {
    private final String id;
    private final int[] levels;
    private final String needsPerk;
    private final int needsRank;
    private final String effect;
    private final double amount;
    private final Map<String, Double> params;
    private final List<String> with;
    private final boolean enabled;
    private final String name;
    private final String description;

    public PerkDefinition(String id, int[] levels, String needsPerk, int needsRank,
                          String effect, double amount, Map<String, Double> params,
                          List<String> with, boolean enabled, String name,
                          String description) {
        this.id = id == null ? "" : id;
        this.levels = levels == null ? new int[0] : levels.clone();
        this.needsPerk = needsPerk == null ? "" : needsPerk;
        this.needsRank = needsRank;
        this.effect = effect == null ? "" : effect;
        this.amount = amount;
        this.params = Collections.unmodifiableMap(params == null
                ? new LinkedHashMap<String, Double>()
                : new LinkedHashMap<String, Double>(params));
        this.with = Collections.unmodifiableList(with == null
                ? new ArrayList<String>() : new ArrayList<String>(with));
        this.enabled = enabled;
        this.name = name == null ? "" : name;
        this.description = description == null ? "" : description;
    }

    public String getId() {
        return this.id;
    }

    public int getRanks() {
        return this.levels.length;
    }

    public int levelFor(int rank) {
        return rank < 1 || rank > this.levels.length ? Integer.MAX_VALUE
                : this.levels[rank - 1];
    }

    public int[] getLevels() {
        return this.levels.clone();
    }

    public String getNeedsPerk() {
        return this.needsPerk;
    }

    public int getNeedsRank() {
        return this.needsRank;
    }

    public String getEffect() {
        return this.effect;
    }

    public double getAmount() {
        return this.amount;
    }

    public Map<String, Double> getParams() {
        return this.params;
    }

    public double param(String key, double fallback) {
        Double value = this.params.get(key);
        return value == null ? fallback : value.doubleValue();
    }

    public List<String> getWith() {
        return this.with;
    }

    public boolean isEnabled() {
        return this.enabled;
    }

    public String getName() {
        return this.name;
    }

    public String getDescription() {
        return this.description;
    }
}
