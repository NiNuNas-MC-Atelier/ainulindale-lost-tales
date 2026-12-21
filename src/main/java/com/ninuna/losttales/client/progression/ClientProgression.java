package com.ninuna.losttales.client.progression;

import com.ninuna.losttales.progression.ProgressionSnapshot;
import com.ninuna.losttales.progression.ProgressionState;
import com.ninuna.losttales.progression.skill.SkillDefinition;
import com.ninuna.losttales.progression.perk.PerkIndex;
import com.ninuna.losttales.progression.deed.DeedSummary;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ClientProgression {
    private static List<SkillDefinition> skills = Collections.<SkillDefinition>emptyList();
    private static Map<String, SkillDefinition> skillsById =
            Collections.<String, SkillDefinition>emptyMap();
    private static ProgressionSnapshot snapshot;
    private static int changes;
    private static PerkIndex perkIndex;
    private static List<DeedSummary> deeds = Collections.<DeedSummary>emptyList();

    private ClientProgression() {}

    public static void setDeeds(List<DeedSummary> sent) {
        deeds = Collections.unmodifiableList(new ArrayList<DeedSummary>(sent));
        changes++;
    }

    public static List<DeedSummary> deeds() {
        return deeds;
    }

    public static void setSkills(List<SkillDefinition> sent) {
        List<SkillDefinition> copy = new ArrayList<SkillDefinition>(sent);
        Map<String, SkillDefinition> byId = new LinkedHashMap<String, SkillDefinition>();
        for (SkillDefinition skill : copy) {
            byId.put(skill.getId(), skill);
        }
        skills = Collections.unmodifiableList(copy);
        skillsById = Collections.unmodifiableMap(byId);
        perkIndex = null;
        changes++;
    }

    public static void setSnapshot(ProgressionSnapshot sent) {
        snapshot = sent;
        perkIndex = null;
        changes++;
    }

    public static List<SkillDefinition> skills() {
        return skills;
    }

    public static SkillDefinition skill(String id) {
        return skillsById.get(id);
    }

    public static ProgressionSnapshot snapshot() {
        return snapshot;
    }

    public static ProgressionState state() {
        return snapshot == null ? new ProgressionState() : snapshot.view();
    }

    public static PerkIndex perkIndex() {
        if (perkIndex == null) {
            perkIndex = PerkIndex.of(state(), skillsById);
        }
        return perkIndex;
    }

    public static int changes() {
        return changes;
    }

    public static void clear() {
        skills = Collections.<SkillDefinition>emptyList();
        skillsById = Collections.<String, SkillDefinition>emptyMap();
        deeds = Collections.<DeedSummary>emptyList();
        snapshot = null;
        perkIndex = null;
        changes++;
    }
}
