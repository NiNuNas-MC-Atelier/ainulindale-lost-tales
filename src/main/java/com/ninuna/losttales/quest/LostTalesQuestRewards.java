package com.ninuna.losttales.quest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Alignment as lotr:gondor*50 (comma list), coins as a whole number, a pick of up to #MAX_PICKS
// items, a starter, another quest's sealed starter, and relic pieces (a set id for all four, or
// id/slot for one). Optional objectives pay their own reward. #withOptionals lists them beside the
// quest's.
public final class LostTalesQuestRewards {
    public static final String ALIGNMENT = "alignment";
    public static final String COINS = "coins";
    public static final String PICK = "pick";
    public static final String SKILLS = "skills";
    public static final String STARTER = "starter";
    public static final String RELIC = "relic";
    public static final int MAX_SKILL_EXPERIENCE = 100000;
    public static final int MAX_PICKS = 3;
    public static final int MAX_ALIGNMENT = 1000;
    public static final int MAX_COINS = 100000;
    public static final String OPTIONAL_PREFIX = "optional.";

    private LostTalesQuestRewards() {}

    public static final class Alignment {
        private final String factionId;
        private final int amount;

        Alignment(String factionId, int amount) {
            this.factionId = factionId;
            this.amount = amount;
        }

        public String getFactionId() {
            return this.factionId;
        }

        public int getAmount() {
            return this.amount;
        }
    }

    public static List<Alignment> alignments(Map<String, String> rewards) {
        List<Alignment> alignments = new ArrayList<Alignment>();
        String written = LostTalesQuestParams.value(rewards, ALIGNMENT);
        if (written.length() == 0) {
            return alignments;
        }
        for (String part : written.split(",")) {
            int star = part.lastIndexOf('*');
            String faction = (star < 0 ? part : part.substring(0, star)).trim();
            int amount = star < 0 ? -1 : LostTalesQuestParams.parseInt(
                    part.substring(star + 1), -1);
            if (faction.length() > 0 && amount >= 1 && amount <= MAX_ALIGNMENT) {
                alignments.add(new Alignment(faction, amount));
            }
        }
        return alignments;
    }

    public static final class SkillReward {
        private final String skillId;
        private final int amount;

        SkillReward(String skillId, int amount) {
            this.skillId = skillId;
            this.amount = amount;
        }

        public String getSkillId() {
            return this.skillId;
        }

        public int getAmount() {
            return this.amount;
        }
    }

    public static List<SkillReward> skills(Map<String, String> rewards) {
        List<SkillReward> skills = new ArrayList<SkillReward>();
        String written = LostTalesQuestParams.value(rewards, SKILLS);
        if (written.length() == 0) {
            return skills;
        }
        for (String part : written.split(",")) {
            int star = part.lastIndexOf('*');
            String skill = (star < 0 ? part : part.substring(0, star)).trim();
            int amount = star < 0 ? -1 : LostTalesQuestParams.parseInt(
                    part.substring(star + 1), -1);
            if (skill.length() > 0 && amount >= 1 && amount <= MAX_SKILL_EXPERIENCE) {
                skills.add(new SkillReward(skill, amount));
            }
        }
        return skills;
    }

    public static List<String> relics(Map<String, String> rewards) {
        List<String> relics = new ArrayList<String>();
        for (String part : LostTalesQuestParams.value(rewards, RELIC).split(",")) {
            if (part.trim().length() > 0) {
                relics.add(part.trim());
            }
        }
        return relics;
    }

    public static String starter(Map<String, String> rewards) {
        String written = LostTalesQuestParams.value(rewards, STARTER);
        return isStarterId(written) ? written : "";
    }

    public static boolean isStarterId(String id) {
        if (!LostTalesQuestIds.fits(id)) {
            return false;
        }
        int colon = id.indexOf(':');
        if (colon <= 0 || colon == id.length() - 1) {
            return false;
        }
        for (int index = 0; index < id.length(); index++) {
            char c = id.charAt(index);
            if (c == ',' || Character.isWhitespace(c)) {
                return false;
            }
        }
        return true;
    }

    public static int coins(Map<String, String> rewards) {
        int coins = LostTalesQuestParams.parseInt(
                LostTalesQuestParams.value(rewards, COINS), 0);
        return Math.max(0, Math.min(MAX_COINS, coins));
    }

    public static List<LostTalesQuestItemSpec> picks(Map<String, String> rewards) {
        List<LostTalesQuestItemSpec> picks = new ArrayList<LostTalesQuestItemSpec>();
        String written = LostTalesQuestParams.value(rewards, PICK);
        if (written.length() == 0) {
            return picks;
        }
        for (String part : written.split(",")) {
            LostTalesQuestItemSpec item = LostTalesQuestItemSpec.parse(part, 1, 0);
            if (!item.isEmpty() && picks.size() < MAX_PICKS) {
                picks.add(item.rewarded());
            }
        }
        return picks;
    }

    public static Map<String, String> withOptionals(LostTalesQuestDefinition quest) {
        if (quest == null) {
            return Collections.emptyMap();
        }
        Map<String, String> all = new LinkedHashMap<String, String>(quest.getRewards());
        for (LostTalesQuestStageDefinition stage : quest.getStages()) {
            for (LostTalesQuestObjectiveDefinition objective : stage.getObjectives()) {
                if (!objective.isOptional()) {
                    continue;
                }
                for (Map.Entry<String, String> reward
                        : optionalRewards(objective).entrySet()) {
                    all.put(OPTIONAL_PREFIX + objective.getId() + "."
                            + reward.getKey(), reward.getValue());
                }
            }
        }
        return all;
    }

    public static Map<String, String> optionalRewards(
            LostTalesQuestObjectiveDefinition objective) {
        Map<String, String> rewards = new LinkedHashMap<String, String>();
        if (objective == null) {
            return rewards;
        }
        for (Map.Entry<String, String> param : objective.getParams().entrySet()) {
            String key = param.getKey();
            if (key != null && key.startsWith(LostTalesQuestDefinitionValidator.REWARD_PREFIX)
                    && key.length() > LostTalesQuestDefinitionValidator.REWARD_PREFIX.length()) {
                rewards.put(key.substring(LostTalesQuestDefinitionValidator
                        .REWARD_PREFIX.length()), param.getValue());
            }
        }
        return rewards;
    }

    public static Map<String, Map<String, String>> split(Map<String, String> rewards) {
        Map<String, Map<String, String>> blocks =
                new LinkedHashMap<String, Map<String, String>>();
        blocks.put("", new LinkedHashMap<String, String>());
        if (rewards == null) {
            return blocks;
        }
        for (Map.Entry<String, String> entry : rewards.entrySet()) {
            String key = entry.getKey() == null ? "" : entry.getKey();
            if (!key.startsWith(OPTIONAL_PREFIX)) {
                blocks.get("").put(key, entry.getValue());
                continue;
            }
            String rest = key.substring(OPTIONAL_PREFIX.length());
            int dot = rest.lastIndexOf('.');
            if (dot <= 0 || dot + 1 >= rest.length()) {
                continue;
            }
            String objective = rest.substring(0, dot);
            Map<String, String> block = blocks.get(objective);
            if (block == null) {
                block = new LinkedHashMap<String, String>();
                blocks.put(objective, block);
            }
            block.put(rest.substring(dot + 1), entry.getValue());
        }
        return blocks;
    }
}
