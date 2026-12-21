package com.ninuna.losttales.client.quest;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.client.mapmarker.LostTalesClientMapMarkerStore;
import com.ninuna.losttales.quest.LostTalesQuestDefinition;
import com.ninuna.losttales.quest.LostTalesQuestMarkerHelper;
import com.ninuna.losttales.quest.LostTalesQuestWords;
import com.ninuna.losttales.quest.ServerQuestFiles;
import cpw.mods.fml.common.FMLLog;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.resources.IResourceManager;
public final class LostTalesClientQuestDefinitionStore {
    private static final Map<String, LostTalesQuestDefinition> STATIC_QUESTS = new LinkedHashMap<String, LostTalesQuestDefinition>();
    private static final Map<String, LostTalesQuestDefinition> SERVER_QUESTS = new LinkedHashMap<String, LostTalesQuestDefinition>();
    private static final Map<String, LostTalesQuestDefinition> MISSIVES = new LinkedHashMap<String, LostTalesQuestDefinition>();
    private static volatile List<LostTalesQuestDefinition> quests = Collections.emptyList();
    private static volatile boolean loaded;

    private LostTalesClientQuestDefinitionStore() {}

    public static synchronized List<LostTalesQuestDefinition> getQuests() {
        return quests;
    }

    public static synchronized LostTalesQuestDefinition getQuest(String id) {
        if (id == null) return null;
        LostTalesQuestDefinition staticQuest = STATIC_QUESTS.get(id);
        if (staticQuest != null) {
            return staticQuest;
        }
        LostTalesQuestDefinition serverQuest = SERVER_QUESTS.get(id);
        return serverQuest != null ? serverQuest : MISSIVES.get(id);
    }

    public static synchronized void ensureLoaded(IResourceManager resourceManager) {
        if (!loaded) {
            reloadFromResources(resourceManager);
        }
    }

    public static synchronized void reloadFromResources(IResourceManager resourceManager) {
        List<LostTalesQuestDefinition> loadedQuests = LostTalesQuestDefinitionResourceLoader.loadQuests(resourceManager);
        STATIC_QUESTS.clear();
        for (LostTalesQuestDefinition quest : loadedQuests) {
            if (quest != null && quest.getId() != null && quest.getId().length() > 0) {
                STATIC_QUESTS.put(quest.getId(), quest);
            }
        }
        rebuildQuestList();
        loaded = true;
        logMissingMarkerWarnings(quests);
    }

    public static synchronized void setMissiveDefinitions(Collection<LostTalesQuestDefinition> missives) {
        MISSIVES.clear();
        if (missives != null) {
            for (LostTalesQuestDefinition quest : missives) {
                if (quest != null && quest.getId() != null && quest.getId().length() > 0) {
                    MISSIVES.put(quest.getId(), quest);
                }
            }
        }
        rebuildQuestList();
    }

    public static synchronized void addServerQuestDefinitions(boolean replace,
            Collection<LostTalesQuestDefinition> serverQuests) {
        if (replace) {
            SERVER_QUESTS.clear();
        }
        if (serverQuests != null) {
            for (LostTalesQuestDefinition quest : serverQuests) {
                if (quest != null && quest.getId() != null
                        && quest.getId().length() > 0
                        && !STATIC_QUESTS.containsKey(quest.getId())
                        && (SERVER_QUESTS.containsKey(quest.getId())
                                || SERVER_QUESTS.size()
                                        < ServerQuestFiles.MAX_FILES)) {
                    SERVER_QUESTS.put(quest.getId(), quest);
                }
            }
        }
        rebuildQuestList();
    }

    public static synchronized void clearServerSentDefinitions() {
        if (!MISSIVES.isEmpty() || !SERVER_QUESTS.isEmpty()) {
            MISSIVES.clear();
            SERVER_QUESTS.clear();
            rebuildQuestList();
        }
    }

    private static void rebuildQuestList() {
        LinkedHashMap<String, LostTalesQuestDefinition> merged = new LinkedHashMap<String, LostTalesQuestDefinition>();
        merged.putAll(MISSIVES);
        merged.putAll(SERVER_QUESTS);
        merged.putAll(STATIC_QUESTS);

        ArrayList<LostTalesQuestDefinition> rebuilt = new ArrayList<LostTalesQuestDefinition>(merged.values());
        Collections.sort(rebuilt, new Comparator<LostTalesQuestDefinition>() {
            @Override
            public int compare(LostTalesQuestDefinition left, LostTalesQuestDefinition right) {
                String leftTitle = LostTalesQuestWords.title(left);
                String rightTitle = LostTalesQuestWords.title(right);
                int titleCompare = leftTitle.compareToIgnoreCase(rightTitle);
                if (titleCompare != 0) {
                    return titleCompare;
                }
                String leftId = left == null || left.getId() == null ? "" : left.getId();
                String rightId = right == null || right.getId() == null ? "" : right.getId();
                return leftId.compareToIgnoreCase(rightId);
            }
        });
        quests = Collections.unmodifiableList(rebuilt);
    }

    private static void logMissingMarkerWarnings(List<LostTalesQuestDefinition> loadedQuests) {
        if (loadedQuests == null || loadedQuests.isEmpty()
                || LostTalesClientMapMarkerStore.getAllMarkers().isEmpty()) {
            return;
        }

        for (LostTalesQuestDefinition quest : loadedQuests) {
            if (quest == null) {
                continue;
            }
            for (String markerId : LostTalesQuestMarkerHelper.collectStaticQuestMarkerIds(quest)) {
                if (!LostTalesClientMapMarkerStore.hasSharedMarker(markerId)) {
                    FMLLog.warning("[%s] Client quest %s names a missing map marker id: %s",
                            LostTalesMetaData.MOD_ID, quest.getId(), markerId);
                }
            }
        }
    }
}
