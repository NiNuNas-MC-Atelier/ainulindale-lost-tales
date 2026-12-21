package com.ninuna.losttales.client.quest;

import com.ninuna.losttales.quest.world.WorldQuestView;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ClientWorldQuests {
    private static final Map<String, WorldQuestView> VIEWS =
            new LinkedHashMap<String, WorldQuestView>();
    private static boolean received;

    private ClientWorldQuests() {}

    public static synchronized void update(Collection<WorldQuestView> views) {
        Map<String, WorldQuestView> previous =
                new LinkedHashMap<String, WorldQuestView>(VIEWS);
        VIEWS.clear();
        if (views != null) {
            for (WorldQuestView view : views) {
                if (view != null) {
                    VIEWS.put(view.getQuestId(), view);
                }
            }
        }
        if (received) {
            LostTalesClientQuestBannerStore.notifyWorldQuests(previous,
                    VIEWS);
        }
        received = true;
        ClientQuestCatalog.forget();
    }

    public static synchronized WorldQuestView view(String questId) {
        return VIEWS.get(questId);
    }

    public static synchronized java.util.List<WorldQuestView> running() {
        java.util.List<WorldQuestView> running = new java.util.ArrayList<WorldQuestView>();
        for (WorldQuestView view : VIEWS.values()) {
            if (view.isRunning()) {
                running.add(view);
            }
        }
        return running;
    }

    public static boolean carriesForBoard(net.minecraft.entity.player.EntityPlayer player) {
        if (player == null || player.inventory == null) {
            return false;
        }
        for (WorldQuestView view : running()) {
            com.ninuna.losttales.quest.LostTalesQuestDefinition quest =
                    LostTalesClientQuestDefinitionStore.getQuest(view.getQuestId());
            for (com.ninuna.losttales.quest.LostTalesQuestObjectiveDefinition objective
                    : com.ninuna.losttales.quest.world.WorldQuestRules.objectives(quest)) {
                if (!com.ninuna.losttales.quest.LostTalesQuestObjectiveType.DELIVER.is(objective)
                        || !com.ninuna.losttales.quest.LostTalesQuestDefinitionValidator
                                .isBoardDelivery(objective.getParams())
                        || view.getCount(objective.getId())
                                >= com.ninuna.losttales.quest.world.WorldQuestRules.goal(objective)) {
                    continue;
                }
                for (net.minecraft.item.ItemStack stack : player.inventory.mainInventory) {
                    if (stack != null && com.ninuna.losttales.quest.LostTalesQuestObjectiveMatcher
                            .matchesItem(stack, objective)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static synchronized void clear() {
        VIEWS.clear();
        received = false;
    }
}
