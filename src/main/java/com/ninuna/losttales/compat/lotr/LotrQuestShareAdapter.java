package com.ninuna.losttales.compat.lotr;

import com.ninuna.losttales.chat.share.ChatQuestCard;
import com.ninuna.losttales.chat.share.ChatShowcase;
import com.ninuna.losttales.quest.LostTalesQuestShareResolver;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lotr.common.LOTRLevelData;
import lotr.common.LOTRPlayerData;
import lotr.common.fac.LOTRFaction;
import lotr.common.quest.LOTRMiniQuest;
import lotr.common.quest.LOTRMiniQuestWelcome;
import net.minecraft.entity.player.EntityPlayerMP;

// Built on the server and only opens the journal. Title and progress are LOTR's server-side words,
// which clients can't find in their lang file. The paying faction travels as LOTR's code so each
// client names it.
public final class LotrQuestShareAdapter {
    private LotrQuestShareAdapter() {}

    public static ChatShowcase resolve(EntityPlayerMP sender, String reference,
            int tokenIndex) {
        UUID id = LotrQuestReference.parse(reference);
        LOTRPlayerData data = sender == null || id == null ? null
                : LOTRLevelData.getData(sender);
        LOTRMiniQuest quest = data == null ? null
                : data.getMiniQuestForID(id, false);
        if (quest == null || !quest.isActive()) {
            return null;
        }
        String category = LostTalesQuestShareResolver.fitBytes(
                LotrQuestCategory.of(quest), ChatQuestCard.MAX_CATEGORY_BYTES);
        if (quest instanceof LOTRMiniQuestWelcome) {
            return ChatShowcase.quest(tokenIndex, reference, new ChatQuestCard(
                    ChatQuestCard.Source.LOTR_WELCOME, "", category,
                    Collections.<ChatQuestCard.Objective>emptyList(),
                    Collections.<String, String>emptyMap()), false);
        }
        String objective = safe(quest.getQuestObjective());
        String progress = safe(quest.getQuestProgress());
        if (progress.length() == 0) {
            progress = objective;
        }
        List<ChatQuestCard.Objective> objectives = progress.length() == 0
                ? Collections.<ChatQuestCard.Objective>emptyList()
                : Collections.singletonList(new ChatQuestCard.Objective("", "",
                        Collections.<String, String>emptyMap(), 0, 0, false,
                        LostTalesQuestShareResolver.fitBytes(progress,
                                ChatQuestCard.MAX_OBJECTIVE_TEXT_BYTES)));
        Map<String, String> rewards = new LinkedHashMap<String, String>();
        rewards.put(ChatQuestCard.LOTR_PAYMENT, payingFaction(quest));
        // LOTR's text has no length limit, but the card does.
        return ChatShowcase.quest(tokenIndex, reference, new ChatQuestCard(
                ChatQuestCard.Source.LOTR,
                LostTalesQuestShareResolver.fitBytes(objective,
                        ChatQuestCard.MAX_TITLE_BYTES),
                category, objectives, rewards), false);
    }

    private static String payingFaction(LOTRMiniQuest quest) {
        try {
            LOTRFaction faction = quest.entityFaction;
            return faction != null && faction.isPlayableAlignmentFaction()
                    ? faction.codeName() : "";
        } catch (RuntimeException unknown) {
            return "";
        }
    }

    public static String factionName(String code) {
        if (code == null || code.length() == 0) {
            return "";
        }
        try {
            LOTRFaction faction = LOTRFaction.forName(code);
            return faction == null ? "" : safe(faction.factionName());
        } catch (RuntimeException unknown) {
            return "";
        }
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
