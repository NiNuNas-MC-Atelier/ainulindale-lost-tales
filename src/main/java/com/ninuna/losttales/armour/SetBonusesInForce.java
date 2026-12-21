package com.ninuna.losttales.armour;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SetBonusesInForce {
    private SetBonusesInForce() {}

    public static final class Entry {
        private final ArmourWeight weight;
        private final double weightAmount;
        private final NamedSet set;

        private Entry(ArmourWeight weight, double weightAmount, NamedSet set) {
            this.weight = weight;
            this.weightAmount = weightAmount;
            this.set = set;
        }

        public boolean isWeightSet() {
            return this.set == null;
        }

        public ArmourWeight getWeight() {
            return this.weight;
        }

        public double getWeightAmount() {
            return this.weightAmount;
        }

        public NamedSet getSet() {
            return this.set;
        }

        public int effectLines() {
            return this.set == null ? 1 : this.set.getBonuses().size();
        }

        public String key() {
            return this.set == null ? "weight:" + this.weight.name() : "set:" + this.set.getId();
        }
    }

    public static List<Entry> of(WornArmour worn, ArmourSettings settings) {
        if (worn == null || settings == null) {
            return Collections.<Entry>emptyList();
        }
        List<Entry> entries = new ArrayList<Entry>();
        ArmourWeight weight = worn.weightSet();
        double amount = weight == ArmourWeight.LIGHT ? settings.getLightSpeed()
                : weight == ArmourWeight.HEAVY ? settings.getHeavyKnockback() : 0.0D;
        if (weight != null && amount > 0.0D) {
            entries.add(new Entry(weight, amount, null));
        }
        for (NamedSet set : worn.completeSets()) {
            if (!set.getBonuses().isEmpty()) {
                entries.add(new Entry(null, 0.0D, set));
            }
        }
        return entries;
    }

    public static boolean any(WornArmour worn, ArmourSettings settings) {
        return !of(worn, settings).isEmpty();
    }
}
