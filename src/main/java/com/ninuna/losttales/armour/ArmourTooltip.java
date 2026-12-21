package com.ninuna.losttales.armour;

import java.util.ArrayList;
import java.util.List;

public final class ArmourTooltip {
    private static final String COUNT = "§e";
    private static final String NAME = "§r§7";
    private static final String IN_FORCE = "§9  ";
    private static final String NOT_YET = "§8  ";
    private static final String SLOT = "§8>§o ";
    private static final String SLOT_COUNTED = "§e>§o ";

    private ArmourTooltip() {}

    public interface Words {
        String weightSet(ArmourWeight weight);

        String setName(NamedSet set);

        String bonus(SetBonus bonus);

        String weightBonus(ArmourWeight weight, double amount);

        String slow(double share);

        String slotItem(ArmourSlot slot);
    }

    public static List<String> lines(Words words, WornArmour worn, ArmourCatalogue catalogue,
                                     ArmourSettings settings, ArmourWeight weight,
                                     ArmourSlot slot, String itemId, String relicId) {
        List<String> lines = new ArrayList<String>();
        List<NamedSet> sets = catalogue.setsOf(slot, itemId, relicId);
        if (weight.counts()) {
            int count = worn.count(weight);
            lines.add(COUNT + "[" + count + "/4] " + NAME + words.weightSet(weight));
            double amount = weight == ArmourWeight.LIGHT ? settings.getLightSpeed()
                    : settings.getHeavyKnockback();
            if (amount > 0.0D) {
                lines.add((count >= 4 ? IN_FORCE : NOT_YET) + words.weightBonus(weight, amount));
            }
            if (weight == ArmourWeight.HEAVY && slot != null && settings.slowOf(slot) > 0.0D) {
                lines.add(NOT_YET + words.slow(settings.slowOf(slot)));
            }
            for (ArmourSlot each : ArmourSlot.values()) {
                lines.add((worn.weight(each) == weight ? SLOT_COUNTED : SLOT)
                        + words.slotItem(each));
            }
        }
        for (NamedSet set : sets) {
            int count = worn.count(set);
            lines.add(COUNT + "[" + count + "/4] " + NAME + words.setName(set));
            for (SetBonus bonus : set.getBonuses()) {
                lines.add((count >= 4 ? IN_FORCE : NOT_YET) + words.bonus(bonus));
            }
        }
        return lines;
    }

    public static boolean tells(ArmourCatalogue catalogue, ArmourWeight weight, ArmourSlot slot,
                                String itemId, String relicId) {
        return weight.counts() || !catalogue.setsOf(slot, itemId, relicId).isEmpty();
    }
}
