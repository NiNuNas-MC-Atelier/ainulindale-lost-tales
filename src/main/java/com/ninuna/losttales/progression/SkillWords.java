package com.ninuna.losttales.progression;

import com.ninuna.losttales.progression.skill.PerkDefinition;
import com.ninuna.losttales.progression.skill.SkillDefinition;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.StatCollector;

// A bundled skill's words are lang lines by id (skill.losttales.archery.name,
// skill.losttales.archery.perk.steady_draw.name). A server's own file writes its own.
public final class SkillWords {
    private SkillWords() {}

    public static String keyOf(String skillId) {
        return "skill." + skillId.replace(':', '.');
    }

    public static String nameKey(String skillId) {
        return keyOf(skillId) + ".name";
    }

    public static String descriptionKey(String skillId) {
        return keyOf(skillId) + ".description";
    }

    public static String perkNameKey(String skillId, String perkId) {
        return keyOf(skillId) + ".perk." + perkId + ".name";
    }

    public static String perkDescriptionKey(String skillId, String perkId) {
        return keyOf(skillId) + ".perk." + perkId + ".description";
    }

    public static String localName(String skillId) {
        String key = nameKey(skillId);
        if (StatCollector.canTranslate(key)) {
            return StatCollector.translateToLocal(key);
        }
        int colon = skillId.indexOf(':');
        String path = colon >= 0 ? skillId.substring(colon + 1) : skillId;
        return path.replace('_', ' ');
    }

    public static IChatComponent name(SkillDefinition skill) {
        if (skill.getName().length() > 0) {
            return new ChatComponentText(skill.getName());
        }
        return new ChatComponentTranslation(nameKey(skill.getId()));
    }

    public static IChatComponent perkName(SkillDefinition skill, PerkDefinition perk) {
        if (perk.getName().length() > 0) {
            return new ChatComponentText(perk.getName());
        }
        return new ChatComponentTranslation(perkNameKey(skill.getId(), perk.getId()));
    }
}
