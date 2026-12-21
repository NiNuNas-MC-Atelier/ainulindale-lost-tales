package com.ninuna.losttales.progression.perk;

import com.ninuna.losttales.armour.ArmourSlot;
import com.ninuna.losttales.armour.ArmourWeight;
import com.ninuna.losttales.armour.WornArmour;
import com.ninuna.losttales.progression.ProgressionState;
import com.ninuna.losttales.progression.skill.PerkDefinition;
import com.ninuna.losttales.progression.skill.PerkEffect;
import com.ninuna.losttales.progression.skill.SkillDefinition;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

// A perk switched off or unknown to the skills in force does nothing. Armour skill perks only work
// as far as the armour worn allows (#armoured).
public final class PerkIndex {
    public static final PerkIndex EMPTY = new PerkIndex(
            new EnumMap<PerkEffect, List<TakenPerk>>(PerkEffect.class));

    private final Map<PerkEffect, List<TakenPerk>> byEffect;
    private final boolean armourPerks;
    private volatile Armoured armoured;

    private PerkIndex(Map<PerkEffect, List<TakenPerk>> byEffect) {
        this.byEffect = byEffect;
        boolean armour = false;
        for (List<TakenPerk> list : byEffect.values()) {
            for (TakenPerk perk : list) {
                armour |= perk.getSkill().getWeight() != null;
            }
        }
        this.armourPerks = armour;
    }

    public static PerkIndex of(ProgressionState state, Map<String, SkillDefinition> skills) {
        if (state == null || skills == null || state.perks().isEmpty()) {
            return EMPTY;
        }
        Map<PerkEffect, List<TakenPerk>> byEffect =
                new EnumMap<PerkEffect, List<TakenPerk>>(PerkEffect.class);
        for (Map.Entry<String, Integer> taken : state.perks().entrySet()) {
            String key = taken.getKey();
            int slash = key.indexOf('/');
            SkillDefinition skill = skills.get(key.substring(0, slash));
            PerkDefinition perk = skill == null ? null : skill.perk(key.substring(slash + 1));
            PerkEffect effect = perk == null ? null : PerkEffect.fromWord(perk.getEffect());
            if (effect == null || !perk.isEnabled()) {
                continue;
            }
            int rank = Math.min(taken.getValue().intValue(), perk.getRanks());
            List<TakenPerk> list = byEffect.get(effect);
            if (list == null) {
                list = new ArrayList<TakenPerk>();
                byEffect.put(effect, list);
            }
            list.add(new TakenPerk(skill, perk, rank));
        }
        return new PerkIndex(byEffect);
    }

    public PerkIndex armoured(WornArmour worn) {
        if (worn == null) {
            return this;
        }
        if (!this.armourPerks) {
            return this;
        }
        Armoured cached = this.armoured;
        if (cached != null && cached.key.equals(worn.key())) {
            return cached.index;
        }
        Map<PerkEffect, List<TakenPerk>> working =
                new EnumMap<PerkEffect, List<TakenPerk>>(PerkEffect.class);
        for (Map.Entry<PerkEffect, List<TakenPerk>> entry : this.byEffect.entrySet()) {
            List<TakenPerk> list = new ArrayList<TakenPerk>();
            for (TakenPerk perk : entry.getValue()) {
                double share = share(perk, entry.getKey(), worn);
                if (share > 0.0D) {
                    list.add(share == 1.0D ? perk : perk.working(share));
                }
            }
            if (!list.isEmpty()) {
                working.put(entry.getKey(), list);
            }
        }
        PerkIndex index = new PerkIndex(working, false);
        this.armoured = new Armoured(worn.key(), index);
        return index;
    }

    private PerkIndex(Map<PerkEffect, List<TakenPerk>> byEffect, boolean armourPerks) {
        this.byEffect = byEffect;
        this.armourPerks = armourPerks;
    }

    public boolean hasArmourPerks() {
        return this.armourPerks;
    }

    static double share(TakenPerk perk, PerkEffect effect, WornArmour worn) {
        ArmourWeight weight = perk.getSkill().getWeight();
        if (weight == null) {
            return 1.0D;
        }
        int pieces = worn.count(weight);
        if (effect == PerkEffect.MATCHING_SET) {
            return worn.weightSet() == weight && worn.hasCompleteSet() ? 1.0D : 0.0D;
        }
        if (effect.worksPerPiece()) {
            return pieces > 0 ? 1.0D : 0.0D;
        }
        if (perk.getPerk().getRanks() > 1) {
            return pieces / (double) ArmourSlot.values().length;
        }
        return worn.weightSet() == weight ? 1.0D : 0.0D;
    }

    public List<TakenPerk> taken(PerkEffect effect) {
        List<TakenPerk> list = this.byEffect.get(effect);
        return list == null ? Collections.<TakenPerk>emptyList() : list;
    }

    public boolean has(PerkEffect effect) {
        return !taken(effect).isEmpty();
    }

    public double total(PerkEffect effect) {
        double total = 0.0D;
        for (TakenPerk perk : taken(effect)) {
            total += perk.amount();
        }
        return total;
    }

    public double total(PerkEffect effect, WeaponMatch weapon) {
        double total = 0.0D;
        for (TakenPerk perk : taken(effect)) {
            List<String> with = perk.getPerk().getWith().isEmpty()
                    ? perk.getSkill().weapons() : perk.getPerk().getWith();
            if (with.isEmpty() || weapon != null && weapon.matches(with)) {
                total += perk.amount();
            }
        }
        return total;
    }

    public TakenPerk first(PerkEffect effect) {
        List<TakenPerk> list = taken(effect);
        return list.isEmpty() ? null : list.get(0);
    }

    public interface WeaponMatch {
        boolean matches(List<String> names);
    }

    private static final class Armoured {
        final String key;
        final PerkIndex index;

        Armoured(String key, PerkIndex index) {
            this.key = key;
            this.index = index;
        }
    }
}
