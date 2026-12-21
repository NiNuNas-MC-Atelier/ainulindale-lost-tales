package com.ninuna.losttales.quest;

import com.ninuna.losttales.chat.share.ChatQuestCard;
import com.ninuna.losttales.compat.lotr.LotrQuestShareAdapter;
import com.ninuna.losttales.quest.missive.MissiveWords;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.util.StatCollector;

// Words a server's operator or LOTR gave the quest are shown as they came.
public final class LostTalesQuestCardWords {
    private LostTalesQuestCardWords() {}

    public static String title(String reference, ChatQuestCard card) {
        String id = reference == null ? "" : reference;
        switch (card.getSource()) {
            case BUNDLED:
                return LostTalesQuestWords.line(
                        LostTalesQuestWords.titleKey(id), id);
            case MISSIVE:
                return MissiveWords.title(card.getTitle());
            case LOTR:
                return card.getTitle().length() > 0 ? card.getTitle()
                        : StatCollector.translateToLocal(
                                "gui.losttales.quest.lotr.untitled");
            case LOTR_WELCOME:
                return StatCollector.translateToLocal(
                        "gui.losttales.quest.lotr.grey_wanderer");
            default:
                return card.getTitle().length() > 0 ? card.getTitle() : id;
        }
    }

    public static String objectives(String reference, ChatQuestCard card) {
        StringBuilder text = new StringBuilder();
        for (ChatQuestCard.Objective objective : card.getObjectives()) {
            String line = objectiveLine(reference, card.getSource(), objective);
            if (line.length() == 0) {
                continue;
            }
            if (text.length() > 0) {
                text.append("; ");
            }
            text.append(line);
        }
        if (text.length() == 0 && card.getSource() == ChatQuestCard.Source.BUNDLED) {
            return LostTalesQuestWords.line(
                    LostTalesQuestWords.descriptionKey(reference), "");
        }
        return text.toString();
    }

    public static String reward(ChatQuestCard card) {
        if (card.getSource() == ChatQuestCard.Source.LOTR_WELCOME) {
            return StatCollector.translateToLocal(
                    "gui.losttales.quest.lotr.reward.tutorial");
        }
        if (card.getSource() == ChatQuestCard.Source.LOTR) {
            String faction = LotrQuestShareAdapter.factionName(
                    card.getRewards().get(ChatQuestCard.LOTR_PAYMENT));
            return StatCollector.translateToLocalFormatted(
                    "gui.losttales.quest.reward.payment",
                    faction.length() > 0 ? faction : StatCollector.translateToLocal(
                            "gui.losttales.quest.reward.faction"));
        }
        String rewards = LostTalesQuestRewardText.summary(card.getRewards());
        return rewards.length() > 0 ? rewards : StatCollector.translateToLocal(
                "gui.losttales.quest.reward.pending");
    }

    static String objectiveLine(String reference, ChatQuestCard.Source source,
                                ChatQuestCard.Objective objective) {
        if (objective.getType().length() == 0) {
            return objective.getText();
        }
        Map<String, String> params = new LinkedHashMap<String, String>(
                objective.getTargets());
        params.put("count", String.valueOf(objective.getCount()));
        LostTalesQuestObjectiveDefinition definition =
                new LostTalesQuestObjectiveDefinition(objective.getId(),
                        objective.getType(), objective.getText(),
                        objective.isOptional(), params,
                        source == ChatQuestCard.Source.BUNDLED
                                ? LostTalesQuestWords.objectiveKey(reference,
                                        objective.getId())
                                : source == ChatQuestCard.Source.MISSIVE
                                        || source == ChatQuestCard.Source.MISSIVE_WRITTEN
                                ? MissiveWords.objectiveKey(objective.getType())
                                : "");
        String line = LostTalesQuestObjectiveTextHelper.describe(definition)
                + " (" + Math.min(objective.getProgress(),
                        LostTalesQuestObjectiveTextHelper.getObjectiveTargetCount(
                                definition))
                + "/" + LostTalesQuestObjectiveTextHelper.getObjectiveTargetCount(
                        definition) + ")";
        return objective.isOptional() ? line + " " + StatCollector.translateToLocal(
                "gui.losttales.quest.objective.optional") : line;
    }
}
