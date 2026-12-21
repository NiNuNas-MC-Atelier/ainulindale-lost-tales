package com.ninuna.losttales.armour;

public final class SetBonus {
    private final SetEffect effect;
    private final double amount;
    private final String skill;

    public SetBonus(SetEffect effect, double amount, String skill) {
        this.effect = effect;
        this.amount = amount;
        this.skill = skill == null ? "" : skill;
    }

    public SetEffect getEffect() {
        return this.effect;
    }

    public double getAmount() {
        return this.amount;
    }

    public String getSkill() {
        return this.skill;
    }
}
