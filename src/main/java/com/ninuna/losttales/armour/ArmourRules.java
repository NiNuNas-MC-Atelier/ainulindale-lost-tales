package com.ninuna.losttales.armour;

import com.ninuna.losttales.progression.perk.PerkIndex;
import com.ninuna.losttales.progression.perk.TakenPerk;
import com.ninuna.losttales.progression.skill.PerkEffect;

public final class ArmourRules {
    private ArmourRules() {}

    public static final class Harm {
        final boolean armourApplies;
        final boolean fire;
        final boolean fall;
        final boolean missile;

        public Harm(boolean armourApplies, boolean fire, boolean fall, boolean missile) {
            this.armourApplies = armourApplies;
            this.fire = fire;
            this.fall = fall;
            this.missile = missile;
        }
    }

    public static double speed(WornArmour worn, PerkIndex perks, ArmourSettings settings) {
        double speed = worn.weightSet() == ArmourWeight.LIGHT ? settings.getLightSpeed() : 0.0D;
        speed += perks.total(PerkEffect.SPEED);
        speed += worn.bonus(SetEffect.SPEED);
        double kept = 1.0D - Math.min(1.0D, perks.total(PerkEffect.CONDITIONING));
        return speed - worn.slowdown(settings) * kept;
    }

    public static double footing(WornArmour worn, PerkIndex perks, ArmourSettings settings) {
        double footing = worn.weightSet() == ArmourWeight.HEAVY
                ? settings.getHeavyKnockback() : 0.0D;
        footing += perks.total(PerkEffect.KNOCKBACK);
        footing += worn.bonus(SetEffect.KNOCKBACK);
        return Math.max(0.0D, Math.min(1.0D, footing));
    }

    public static double left(WornArmour worn, PerkIndex perks, Harm harm, boolean standingFirm) {
        double left = 1.0D;
        if (harm.armourApplies) {
            for (PerkEffect effect : new PerkEffect[] { PerkEffect.WEIGHT_PROTECTION,
                    PerkEffect.PROTECTION, PerkEffect.MATCHING_SET }) {
                left = lessen(left, perks, effect);
            }
            left *= worn.left(SetEffect.PROTECTION);
            if (standingFirm) {
                left = lessen(left, perks, PerkEffect.STANDING_FIRM);
            }
        }
        if (harm.fire) {
            left *= worn.left(SetEffect.FIRE);
        }
        if (harm.fall) {
            left *= worn.left(SetEffect.FALLS);
        }
        if (harm.missile) {
            left *= worn.left(SetEffect.ARROWS);
        }
        return left;
    }

    public static boolean unnoticed(double distanceSq, double noticeRange, double share,
                                    boolean struck, boolean endsOnStrike) {
        if (struck && endsOnStrike) {
            return false;
        }
        double notice = noticeRange * (1.0D - Math.max(0.0D, Math.min(1.0D, share)));
        return distanceSq > notice * notice;
    }

    private static double lessen(double left, PerkIndex perks, PerkEffect effect) {
        for (TakenPerk perk : perks.taken(effect)) {
            left *= 1.0D - Math.min(1.0D, perk.amount());
        }
        return left;
    }
}
