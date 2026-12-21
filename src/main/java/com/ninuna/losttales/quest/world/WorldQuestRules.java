package com.ninuna.losttales.quest.world;

import com.ninuna.losttales.quest.LostTalesQuestDefinition;
import com.ninuna.losttales.quest.LostTalesQuestIds;
import com.ninuna.losttales.quest.LostTalesQuestObjectiveDefinition;
import com.ninuna.losttales.quest.LostTalesQuestObjectiveTextHelper;
import com.ninuna.losttales.quest.LostTalesQuestObjectiveType;
import com.ninuna.losttales.quest.LostTalesQuestStageDefinition;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

// A quest the whole server works on together, started by an operator.
// "world": { "days": 7, "least": 5 }. days is 1 to 365 and required, least is what a helper must
// add to be paid (1 by default).
// One stage of kills, crafts and deliveries that add up across players. The podium pays the three
// best helpers again.
public final class WorldQuestRules {
    public static final String DAYS = "days";
    public static final String LEAST = "least";
    public static final int MAX_DAYS = 365;
    public static final int MAX_GOAL = 1000000;
    public static final int MAX_HELPERS = 4096;
    public static final int MAX_ID_BYTES = LostTalesQuestIds.MAX_BYTES;
    public static final long TICKS_PER_DAY = 24000L;

    private WorldQuestRules() {}

    public static int days(LostTalesQuestDefinition quest) {
        int days = integer(quest == null ? null : quest.getWorld(), DAYS, 0);
        return days >= 1 && days <= MAX_DAYS ? days : 0;
    }

    public static int least(LostTalesQuestDefinition quest) {
        int least = integer(quest == null ? null : quest.getWorld(), LEAST, 1);
        return Math.max(1, Math.min(MAX_GOAL, least));
    }

    public static final int PODIUM_PLACES = 3;
    public static final String PODIUM_REWARD_PREFIX = "#podium#";

    public static boolean adds(LostTalesQuestObjectiveDefinition objective) {
        return LostTalesQuestObjectiveType.KILL.is(objective)
                || LostTalesQuestObjectiveType.CRAFT.is(objective)
                || LostTalesQuestObjectiveType.DELIVER.is(objective);
    }

    public static List<LostTalesQuestObjectiveDefinition> objectives(
            LostTalesQuestDefinition quest) {
        if (quest == null || quest.getStages().isEmpty()) {
            return Collections.emptyList();
        }
        return quest.getStages().get(0).getObjectives();
    }

    public static int goal(LostTalesQuestObjectiveDefinition objective) {
        return Math.max(1, Math.min(MAX_GOAL, LostTalesQuestObjectiveTextHelper
                .getObjectiveTargetCount(objective)));
    }

    public static List<String> problems(LostTalesQuestDefinition quest) {
        List<String> problems = new ArrayList<String>();
        if (quest == null || !quest.isWorldQuest()) {
            return problems;
        }
        for (String key : quest.getWorld().keySet()) {
            if (!DAYS.equals(key) && !LEAST.equals(key)) {
                problems.add("its world block has '" + key
                        + "', which is not used");
            }
        }
        if (days(quest) == 0) {
            problems.add("its world block needs 'days', 1 to " + MAX_DAYS);
        }
        String least = quest.getWorld().get(LEAST);
        if (least != null && integer(quest.getWorld(), LEAST, -1) < 1) {
            problems.add("its world block's 'least' must be a whole number"
                    + " of at least 1");
        }
        if (!LostTalesQuestDefinition.START_MODE_LOCKED.equals(
                quest.getStartMode())) {
            problems.add("a world quest is started by an operator, so its"
                    + " startMode must be 'locked'");
        }
        if (!quest.getConversation().isEmpty()) {
            problems.add("a world quest cannot have a conversation");
        }
        if (quest.getStages().size() != 1) {
            problems.add("a world quest must have exactly one stage");
            return problems;
        }
        LostTalesQuestStageDefinition stage = quest.getStages().get(0);
        if (stage == null || stage.getObjectives().isEmpty()) {
            problems.add("a world quest's stage needs an objective");
            return problems;
        }
        if (stage.getObjectives().size() > WorldQuestNbtCodec.MAX_COUNTS) {
            problems.add("a world quest can count at most "
                    + WorldQuestNbtCodec.MAX_COUNTS + " objectives");
        }
        for (LostTalesQuestObjectiveDefinition objective
                : stage.getObjectives()) {
            if (objective == null) {
                continue;
            }
            if (!adds(objective)) {
                problems.add("objective " + objective.getId() + " is a '"
                        + objective.getType() + "', but a world quest only counts kills, crafts"
                        + " and deliveries");
            }
            if (objective.getParams().containsKey("radius")) {
                problems.add("objective " + objective.getId()
                        + " has a radius, but a world quest counts its kills and crafts anywhere");
            }
            if (objective.isOptional()) {
                problems.add("objective " + objective.getId()
                        + " is optional, but all objectives of a world quest are required");
            }
            int count = LostTalesQuestObjectiveTextHelper
                    .getObjectiveTargetCount(objective);
            if (count < 1 || count > MAX_GOAL) {
                problems.add("objective " + objective.getId()
                        + " needs a count of 1 to " + MAX_GOAL);
            }
        }
        return problems;
    }

    private static int integer(Map<String, String> block, String key,
                               int fallback) {
        String value = block == null ? null : block.get(key);
        if (value == null || value.trim().length() == 0) {
            return fallback;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException notANumber) {
            return -1;
        }
    }
}
