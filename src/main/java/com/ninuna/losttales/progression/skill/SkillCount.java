package com.ninuna.losttales.progression.skill;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SkillCount {
    private final SkillAct act;
    private final double per;
    private final List<String> weapons;
    private final WorthTable worth;
    private final WorthTable ingredients;

    public SkillCount(SkillAct act, double per, List<String> weapons,
                      WorthTable worth, WorthTable ingredients) {
        this.act = act;
        this.per = per;
        this.weapons = Collections.unmodifiableList(weapons == null
                ? new ArrayList<String>() : new ArrayList<String>(weapons));
        this.worth = worth == null ? WorthTable.EMPTY : worth;
        this.ingredients = ingredients == null ? WorthTable.EMPTY : ingredients;
    }

    public SkillAct getAct() {
        return this.act;
    }

    public double getPer() {
        return this.per;
    }

    public List<String> getWeapons() {
        return this.weapons;
    }

    public WorthTable getWorth() {
        return this.worth;
    }

    public WorthTable getIngredients() {
        return this.ingredients;
    }
}
