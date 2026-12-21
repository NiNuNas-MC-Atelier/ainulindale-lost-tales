package com.ninuna.losttales.progression.count;

import com.ninuna.losttales.progression.skill.SkillAct;
import com.ninuna.losttales.progression.skill.SkillCount;
import com.ninuna.losttales.progression.skill.WorthTable;
import java.util.List;

public final class CountWorth {
    private CountWorth() {}

    public static double of(SkillCount count, Thing thing, double measure) {
        if (count == null || !(measure > 0.0D)) {
            return 0.0D;
        }
        if (count.getAct().getMeasure() == SkillAct.Measure.PER) {
            return Math.max(0.0D, count.getPer() * measure);
        }
        return Math.max(0.0D, tableWorth(count.getWorth(), thing) * measure);
    }

    public static double ofCraft(SkillCount count, Thing made, int madeCount,
                                 List<Thing> used) {
        if (count == null) {
            return 0.0D;
        }
        double worth = tableWorth(count.getWorth(), made) * Math.max(0, madeCount);
        if (used != null && !count.getIngredients().isEmpty()) {
            for (Thing ingredient : used) {
                worth += tableWorth(count.getIngredients(), ingredient);
            }
        }
        return Math.max(0.0D, worth);
    }

    public static double tableWorth(WorthTable table, Thing thing) {
        if (table == null || table.isEmpty() || thing == null) {
            return 0.0D;
        }
        for (String key : thing.getKeys()) {
            Double worth = table.entries().get(key);
            if (worth != null) {
                return worth.doubleValue();
            }
        }
        Double perFood = table.perFood();
        if (perFood != null && thing.getFoodPoints() > 0) {
            return perFood.doubleValue() * thing.getFoodPoints();
        }
        Double any = table.entries().get(WorthTable.ANY);
        return any == null ? 0.0D : any.doubleValue();
    }
}
