package com.ninuna.losttales.quest;

import java.util.Map;

// returnTo: giver (hand in to the giver) or board (any missive board). timeLimit and repeatAfter:
// in-game days, 0.05 to #MAX_DAYS.
// failOn: death and giverKilled, comma separated. podium: a world quest's reward block for its
// three best helpers.
// rumour: a line, the creatures that tell it (entity or group) and a marker. A stage's next names
// the next stage or end, and choices (two or three, each a say and a next) end it on a choice.
public final class LostTalesQuestRules {
    public static final String RETURN_TO = "returnTo";
    public static final String RETURN_GIVER = "giver";
    public static final String RETURN_BOARD = "board";
    public static final String TIME_LIMIT = "timeLimit";
    public static final String FAIL_ON = "failOn";
    public static final String FAIL_DEATH = "death";
    public static final String FAIL_GIVER_KILLED = "giverKilled";
    public static final String REPEAT_AFTER = "repeatAfter";
    public static final String PODIUM = "podium";
    public static final String RUMOUR = "rumour";
    public static final String RUMOUR_PREFIX = "rumour.";
    public static final String NEXT = "next";
    public static final String END = "end";
    public static final String ASK = "ask";
    public static final String CHOICES = "choices";
    public static final String CHOICE_PREFIX = "choice.";
    public static final int MAX_CHOICES = 3;
    public static final String PODIUM_PREFIX = "podium.";
    public static final double MAX_DAYS = 365.0D;
    public static final double MIN_DAYS = 0.05D;
    public static final long TICKS_PER_DAY = 24000L;

    private LostTalesQuestRules() {}

    public static String returnTo(LostTalesQuestDefinition quest) {
        return quest == null ? "" : LostTalesQuestParams.value(quest.getRules(), RETURN_TO);
    }

    public static boolean waitsForHandIn(LostTalesQuestDefinition quest) {
        String returnTo = returnTo(quest);
        return RETURN_GIVER.equals(returnTo) || RETURN_BOARD.equals(returnTo);
    }

    public static boolean returnsToGiver(LostTalesQuestDefinition quest) {
        return RETURN_GIVER.equals(returnTo(quest));
    }

    public static boolean returnsToBoard(LostTalesQuestDefinition quest) {
        return RETURN_BOARD.equals(returnTo(quest));
    }

    public static long timeLimitTicks(Map<String, String> rules) {
        return daysAsTicks(LostTalesQuestParams.value(rules, TIME_LIMIT));
    }

    public static long repeatAfterTicks(LostTalesQuestDefinition quest) {
        return quest == null ? 0L : daysAsTicks(
                LostTalesQuestParams.value(quest.getRules(), REPEAT_AFTER));
    }

    private static long daysAsTicks(String written) {
        Double days = LostTalesQuestParams.parseNumber(written);
        if (days == null || days.isNaN() || days.doubleValue() < MIN_DAYS
                || days.doubleValue() > MAX_DAYS) {
            return 0L;
        }
        return Math.round(days.doubleValue() * TICKS_PER_DAY);
    }

    public static Map<String, String> rumour(LostTalesQuestDefinition quest) {
        Map<String, String> rumour = new java.util.LinkedHashMap<String, String>();
        if (quest == null) {
            return rumour;
        }
        for (Map.Entry<String, String> rule : quest.getRules().entrySet()) {
            if (rule.getKey().startsWith(RUMOUR_PREFIX)
                    && rule.getKey().length() > RUMOUR_PREFIX.length()) {
                rumour.put(rule.getKey().substring(RUMOUR_PREFIX.length()),
                        rule.getValue());
            }
        }
        return rumour;
    }

    public static Map<String, String> podiumRewards(LostTalesQuestDefinition quest) {
        Map<String, String> rewards = new java.util.LinkedHashMap<String, String>();
        if (quest == null) {
            return rewards;
        }
        for (Map.Entry<String, String> rule : quest.getRules().entrySet()) {
            if (rule.getKey().startsWith(PODIUM_PREFIX)
                    && rule.getKey().length() > PODIUM_PREFIX.length()) {
                rewards.put(rule.getKey().substring(PODIUM_PREFIX.length()),
                        rule.getValue());
            }
        }
        return rewards;
    }

    public static final class Choice {
        private final String next;

        Choice(String next) {
            this.next = next;
        }

        public String getNext() {
            return this.next;
        }
    }

    public static java.util.List<Choice> choices(LostTalesQuestStageDefinition stage) {
        java.util.List<Choice> choices = new java.util.ArrayList<Choice>();
        if (stage == null) {
            return choices;
        }
        for (int index = 0; index < MAX_CHOICES; index++) {
            String next = LostTalesQuestParams.value(stage.getRules(),
                    CHOICE_PREFIX + index + ".next");
            if (next.length() == 0) {
                break;
            }
            choices.add(new Choice(next));
        }
        return choices;
    }

    public static int nextStageIndex(LostTalesQuestDefinition quest, int stageIndex) {
        java.util.List<LostTalesQuestStageDefinition> stages = quest.getStages();
        String next = stageIndex < 0 || stageIndex >= stages.size() ? ""
                : LostTalesQuestParams.value(stages.get(stageIndex).getRules(), NEXT);
        return next.length() == 0 ? stageIndex + 1 : stageIndexOf(quest, next);
    }

    public static int stageIndexOf(LostTalesQuestDefinition quest, String stageId) {
        java.util.List<LostTalesQuestStageDefinition> stages = quest.getStages();
        if (stageId == null || stageId.length() == 0) {
            return stages.size();
        }
        for (int index = 0; index < stages.size(); index++) {
            if (stageId.equals(stages.get(index).getId())) {
                return index;
            }
        }
        return stages.size();
    }

    public static boolean failsOn(LostTalesQuestDefinition quest, String event) {
        if (quest == null || event == null) {
            return false;
        }
        for (String part : LostTalesQuestParams.value(quest.getRules(), FAIL_ON).split(",")) {
            if (event.equals(part.trim())) {
                return true;
            }
        }
        return false;
    }

    public static boolean sharesWithFellowship(LostTalesQuestDefinition quest,
                                               LostTalesQuestObjectiveDefinition objective) {
        if (quest == null || objective == null
                || com.ninuna.losttales.quest.missive.MissiveWords.isMissive(quest.getWords())) {
            return false;
        }
        String value = LostTalesQuestParams.value(objective.getParams(), "fellowshipShared");
        return value.length() == 0 || Boolean.parseBoolean(value);
    }
}
