package com.ninuna.losttales.progression.count;

import com.ninuna.losttales.armour.ArmourWeight;
import com.ninuna.losttales.compat.lotr.LotrWeaponKinds;
import com.ninuna.losttales.progression.GrantSource;
import com.ninuna.losttales.progression.ProgressionCatalog;
import com.ninuna.losttales.progression.ProgressionService;
import com.ninuna.losttales.progression.skill.SkillAct;
import com.ninuna.losttales.progression.skill.SkillCount;
import com.ninuna.losttales.progression.skill.SkillDefinition;
import com.ninuna.losttales.progression.skill.WeaponKind;
import java.util.List;
import java.util.Map;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;

public final class SkillCounter {
    private SkillCounter() {}

    public static String key(SkillAct act, String thing) {
        return thing == null || thing.length() == 0 ? "" : act.word() + "|" + thing;
    }

    public static void act(EntityPlayerMP player, SkillAct act, Thing thing, double measure,
                           String repeatKey, boolean repeats) {
        weaponAct(player, act, thing, measure, repeatKey, repeats, null, null);
    }

    public static void weaponAct(EntityPlayerMP player, SkillAct act, Thing thing,
                                 double measure, String repeatKey, boolean repeats,
                                 WeaponKind kind, ItemStack weapon) {
        if (player == null || !(measure > 0.0D)) {
            return;
        }
        String key = repeatKey == null ? "" : repeatKey;
        for (SkillDefinition skill : ProgressionCatalog.skills()) {
            for (SkillCount count : skill.getCounts()) {
                if (count.getAct() != act || act.takesWeapons()
                        && !LotrWeaponKinds.names(count.getWeapons(), kind, weapon)) {
                    continue;
                }
                double worth = CountWorth.of(count, thing, measure);
                if (worth > 0.0D) {
                    ProgressionService.count(player, skill.getId(), key, repeats, worth,
                            GrantSource.of(act));
                }
            }
        }
    }

    public static void armourAct(EntityPlayerMP player, Thing thing,
                                 Map<ArmourWeight, Double> kept, String repeatKey) {
        if (player == null || kept == null || kept.isEmpty()) {
            return;
        }
        String key = repeatKey == null ? "" : repeatKey;
        for (SkillDefinition skill : ProgressionCatalog.skills()) {
            Double share = skill.getWeight() == null ? null : kept.get(skill.getWeight());
            if (share == null || !(share.doubleValue() > 0.0D)) {
                continue;
            }
            for (SkillCount count : skill.getCounts()) {
                if (count.getAct() != SkillAct.ARMOUR) {
                    continue;
                }
                double worth = CountWorth.of(count, thing, share.doubleValue());
                if (worth > 0.0D) {
                    ProgressionService.count(player, skill.getId(), key, true, worth);
                }
            }
        }
    }

    public static void craft(EntityPlayerMP player, Thing made, int madeCount, List<Thing> used) {
        if (player == null) {
            return;
        }
        String key = key(SkillAct.CRAFT, made.getRepeatKey());
        for (SkillDefinition skill : ProgressionCatalog.skills()) {
            for (SkillCount count : skill.getCounts()) {
                if (count.getAct() != SkillAct.CRAFT) {
                    continue;
                }
                double worth = CountWorth.ofCraft(count, made, madeCount, used);
                if (worth > 0.0D) {
                    ProgressionService.count(player, skill.getId(), key, true, worth);
                }
            }
        }
    }

    public static boolean anyCounts(SkillAct act) {
        for (SkillDefinition skill : ProgressionCatalog.skills()) {
            for (SkillCount count : skill.getCounts()) {
                if (count.getAct() == act) {
                    return true;
                }
            }
        }
        return false;
    }
}
