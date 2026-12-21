package com.ninuna.losttales.quest;

import com.ninuna.losttales.quest.missive.MissiveWords;
import com.ninuna.losttales.quest.progress.LostTalesQuestProgress;
import net.minecraft.util.StatCollector;

public final class LostTalesQuestObjectiveTextHelper {
    private LostTalesQuestObjectiveTextHelper() {}

    public static String buildObjectiveLine(LostTalesQuestProgress progress,
            LostTalesQuestObjectiveDefinition objective, boolean currentStage,
            boolean questCompleted) {
        if (objective == null) {
            return describe(null);
        }
        String line = describe(objective) + " ("
                + getObjectiveProgress(progress, objective, currentStage, questCompleted)
                + "/" + getObjectiveTargetCount(objective) + ")";
        return objective.isOptional() ? line + " "
                + StatCollector.translateToLocal("gui.losttales.quest.objective.optional")
                : line;
    }

    public static String describe(LostTalesQuestObjectiveDefinition objective) {
        if (objective == null) {
            return StatCollector.translateToLocal("gui.losttales.quest.objective.generic");
        }
        String key = objective.getDescriptionKey();
        if (MissiveWords.isObjectiveKey(key)) {
            String line = MissiveWords.objectiveLine(objective);
            if (line.length() > 0) {
                return line;
            }
        } else if (key.length() > 0 && StatCollector.canTranslate(key)) {
            return StatCollector.translateToLocal(key);
        }
        String description = objective.getDescription();
        if (description != null && description.length() > 0) {
            return description;
        }
        LostTalesQuestObjectiveType type = LostTalesQuestObjectiveType.of(objective);
        String count = String.valueOf(getObjectiveTargetCount(objective));
        switch (type) {
            case GOTO:
                return translate("goto");
            case GATHER:
            case CRAFT:
                return translate(type.canonicalName(), count, itemName(objective));
            case KILL:
                return translate("kill", count, targetName(objective,
                        getObjectiveTargetCount(objective) == 1 ? "enemy" : "enemies"));
            case TALK: {
                String who = targetName(objective, "");
                return who.length() == 0 ? translate("talk.anyone") : translate("talk", who);
            }
            case DELIVER: {
                String who = targetName(objective, "");
                return who.length() == 0 ? translate("deliver.anyone", count, itemName(objective))
                        : translate("deliver", who, count, itemName(objective));
            }
            default:
                return typeName(objective.getType());
        }
    }

    public static String typeName(String type) {
        LostTalesQuestObjectiveType known = LostTalesQuestObjectiveType.of(type);
        if (known != LostTalesQuestObjectiveType.UNKNOWN) {
            return translate("type." + known.canonicalName());
        }
        String word = type == null ? "" : type.trim();
        return word.length() == 0 ? describe(null)
                : Character.toUpperCase(word.charAt(0)) + word.substring(1);
    }

    public static int getObjectiveTargetCount(LostTalesQuestObjectiveDefinition objective) {
        if (objective == null) {
            return 1;
        }
        if (LostTalesQuestObjectiveType.of(objective).countsToOne()) {
            return 1;
        }
        return Math.max(1, LostTalesQuestParams.parseInt(
                objective.getParam("count", "1"), 1));
    }

    public static int getObjectiveProgress(LostTalesQuestProgress progress, LostTalesQuestObjectiveDefinition objective, boolean currentStage, boolean questCompleted) {
        int target = getObjectiveTargetCount(objective);
        int current = questCompleted ? target : currentStage && progress != null && objective != null ? progress.getObjectiveProgress(objective.getId()) : 0;
        return Math.min(current, target);
    }

    private static String itemName(LostTalesQuestObjectiveDefinition objective) {
        String item = objective.getParam("item", "").trim();
        if (item.length() > 0) {
            return LostTalesQuestRewardText.itemPhrase(item);
        }
        return translate(getObjectiveTargetCount(objective) == 1 ? "noun.item" : "noun.items");
    }

    private static String targetName(LostTalesQuestObjectiveDefinition objective,
            String noun) {
        String target = LostTalesQuestParams.value(objective.getParams(), "entity");
        boolean group = false;
        if (target.length() == 0) {
            target = LostTalesQuestParams.value(objective.getParams(), "group");
            group = true;
        }
        int comma = target.indexOf(',');
        if (comma >= 0) {
            target = target.substring(0, comma).trim();
        }
        if (target.length() == 0) {
            return noun.length() == 0 ? "" : translate("noun." + noun);
        }
        String groupKey = "gui.losttales.quest.objective.group."
                + target.toLowerCase(java.util.Locale.ROOT);
        if (group && StatCollector.canTranslate(groupKey)) {
            return StatCollector.translateToLocal(groupKey);
        }
        String key = "entity." + target + ".name";
        if (StatCollector.canTranslate(key)) {
            return StatCollector.translateToLocal(key);
        }
        int dot = target.lastIndexOf('.');
        if (dot >= 0 && dot + 1 < target.length()) {
            target = target.substring(dot + 1);
        }
        return target.replace('-', ' ').replace('_', ' ');
    }

    private static String translate(String key, Object... args) {
        return StatCollector.translateToLocalFormatted("gui.losttales.quest.objective." + key, args);
    }
}
