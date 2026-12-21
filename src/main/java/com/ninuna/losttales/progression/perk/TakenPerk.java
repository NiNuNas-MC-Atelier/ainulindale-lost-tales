package com.ninuna.losttales.progression.perk;

import com.ninuna.losttales.progression.skill.PerkDefinition;
import com.ninuna.losttales.progression.skill.SkillDefinition;

public final class TakenPerk {
    private final SkillDefinition skill;
    private final PerkDefinition perk;
    private final int rank;
    private final double share;

    public TakenPerk(SkillDefinition skill, PerkDefinition perk, int rank) {
        this(skill, perk, rank, 1.0D);
    }

    private TakenPerk(SkillDefinition skill, PerkDefinition perk, int rank, double share) {
        this.skill = skill;
        this.perk = perk;
        this.rank = rank;
        this.share = share;
    }

    TakenPerk working(double share) {
        return new TakenPerk(this.skill, this.perk, this.rank, share);
    }

    public double getShare() {
        return this.share;
    }

    public SkillDefinition getSkill() {
        return this.skill;
    }

    public PerkDefinition getPerk() {
        return this.perk;
    }

    public int getRank() {
        return this.rank;
    }

    public double amount() {
        return this.perk.getAmount() * this.rank * this.share;
    }

    public double param(String key, double fallback) {
        return this.perk.param(key, fallback);
    }
}
