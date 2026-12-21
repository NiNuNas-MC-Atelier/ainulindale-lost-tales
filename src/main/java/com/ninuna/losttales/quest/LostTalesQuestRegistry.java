package com.ninuna.losttales.quest;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerCatalog;
import cpw.mods.fml.common.FMLLog;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
public final class LostTalesQuestRegistry {
    private static final Map<String, LostTalesQuestDefinition> STATIC_QUESTS_BY_ID = new LinkedHashMap<String, LostTalesQuestDefinition>();
    private static final Map<String, LostTalesQuestDefinition> SERVER_QUESTS_BY_ID = new LinkedHashMap<String, LostTalesQuestDefinition>();
    private static final Map<String, LostTalesQuestDefinition> MISSIVES_BY_ID = new LinkedHashMap<String, LostTalesQuestDefinition>();
    private static List<LostTalesQuestDefinition> sortedQuests = Collections.emptyList();
    private static List<LostTalesQuestDefinition> blockGiven = Collections.emptyList();
    private static List<LostTalesQuestDefinition> creatureGiven = Collections.emptyList();
    private static List<LostTalesQuestDefinition> rumoured = Collections.emptyList();
    private static boolean loaded;

    private LostTalesQuestRegistry() {}

    public static synchronized void loadFromClasspath() {
        BundledQuestFiles.Result read = BundledQuestFiles.read(CLASSPATH);
        for (String problem : read.problems) {
            FMLLog.warning("[%s] Bundled quest skipped: %s",
                    LostTalesMetaData.MOD_ID, problem);
        }

        STATIC_QUESTS_BY_ID.clear();
        for (LostTalesQuestDefinition quest : read.quests) {
            STATIC_QUESTS_BY_ID.put(quest.getId(), quest);
        }
        rebuildSortedQuests();
        loaded = true;

        LostTalesMapMarkerCatalog.reloadFromClasspath();
        LostTalesMapMarkerCatalog.logQuestMarkerWarnings(sortedQuests);
    }

    public static synchronized void ensureLoaded() {
        if (!loaded) {
            loadFromClasspath();
        }
    }

    public static synchronized LostTalesQuestDefinition getQuest(String questId) {
        ensureLoaded();
        LostTalesQuestDefinition fileQuest = STATIC_QUESTS_BY_ID.get(questId);
        if (fileQuest != null) {
            return fileQuest;
        }
        LostTalesQuestDefinition serverQuest = SERVER_QUESTS_BY_ID.get(questId);
        return serverQuest != null ? serverQuest : MISSIVES_BY_ID.get(questId);
    }

    public static synchronized ServerQuestFiles.Result loadServerQuests() {
        ensureLoaded();
        ServerQuestFiles.Result result = ServerQuestFiles.read(
                ServerQuestFiles.directory(), STATIC_QUESTS_BY_ID.keySet(),
                QuestItemNames.GAME);
        SERVER_QUESTS_BY_ID.clear();
        for (LostTalesQuestDefinition quest : result.quests) {
            SERVER_QUESTS_BY_ID.put(quest.getId(), quest);
            MISSIVES_BY_ID.remove(quest.getId());
        }
        rebuildSortedQuests();
        for (String problem : result.problems) {
            FMLLog.warning("[%s] Server quest skipped: %s",
                    LostTalesMetaData.MOD_ID, problem);
        }
        if (!result.quests.isEmpty()) {
            FMLLog.info("[%s] Read %d server quest files",
                    LostTalesMetaData.MOD_ID,
                    Integer.valueOf(result.quests.size()));
            LostTalesMapMarkerCatalog.logQuestMarkerWarnings(result.quests);
        }
        return result;
    }

    public static synchronized List<String> reload() {
        BundledQuestFiles.Result bundled = BundledQuestFiles.read(CLASSPATH);
        Set<String> bundledIds = new HashSet<String>();
        for (LostTalesQuestDefinition quest : bundled.quests) {
            bundledIds.add(quest.getId());
        }
        ServerQuestFiles.Result server = ServerQuestFiles.read(
                ServerQuestFiles.directory(), bundledIds, QuestItemNames.GAME);
        STATIC_QUESTS_BY_ID.clear();
        for (LostTalesQuestDefinition quest : bundled.quests) {
            STATIC_QUESTS_BY_ID.put(quest.getId(), quest);
        }
        SERVER_QUESTS_BY_ID.clear();
        for (LostTalesQuestDefinition quest : server.quests) {
            SERVER_QUESTS_BY_ID.put(quest.getId(), quest);
            MISSIVES_BY_ID.remove(quest.getId());
        }
        loaded = true;
        rebuildSortedQuests();
        List<String> problems = new ArrayList<String>();
        for (String problem : bundled.problems) {
            FMLLog.warning("[%s] Bundled quest skipped: %s",
                    LostTalesMetaData.MOD_ID, problem);
            problems.add(problem);
        }
        for (String problem : server.problems) {
            FMLLog.warning("[%s] Server quest skipped: %s",
                    LostTalesMetaData.MOD_ID, problem);
            problems.add(problem);
        }
        LostTalesMapMarkerCatalog.logQuestMarkerWarnings(sortedQuests);
        return problems;
    }

    public static synchronized int bundledQuestCount() {
        ensureLoaded();
        return STATIC_QUESTS_BY_ID.size();
    }

    public static synchronized void clearServerQuests() {
        if (!SERVER_QUESTS_BY_ID.isEmpty()) {
            SERVER_QUESTS_BY_ID.clear();
            rebuildSortedQuests();
        }
    }

    public static synchronized LostTalesQuestDefinition getServerQuest(String questId) {
        return questId == null ? null : SERVER_QUESTS_BY_ID.get(questId);
    }

    public static synchronized Set<String> serverQuestIds() {
        return new HashSet<String>(SERVER_QUESTS_BY_ID.keySet());
    }

    public static synchronized Collection<LostTalesQuestDefinition> getQuests() {
        ensureLoaded();
        return sortedQuests;
    }

    public static synchronized List<LostTalesQuestDefinition> getBlockGivenQuests() {
        ensureLoaded();
        return blockGiven;
    }

    public static synchronized List<LostTalesQuestDefinition> getCreatureGivenQuests() {
        ensureLoaded();
        return creatureGiven;
    }

    public static synchronized List<LostTalesQuestDefinition> getRumouredQuests() {
        ensureLoaded();
        return rumoured;
    }

    public static synchronized boolean registerMissive(LostTalesQuestDefinition quest) {
        ensureLoaded();
        if (!mayRegisterMissive(quest)) {
            return false;
        }
        MISSIVES_BY_ID.put(quest.getId(), quest);
        rebuildSortedQuests();
        return true;
    }

    public static synchronized int registerMissives(Collection<LostTalesQuestDefinition> quests) {
        ensureLoaded();
        if (quests == null || quests.isEmpty()) {
            return 0;
        }
        int registered = 0;
        for (LostTalesQuestDefinition quest : quests) {
            if (mayRegisterMissive(quest)) {
                MISSIVES_BY_ID.put(quest.getId(), quest);
                registered++;
            }
        }
        if (registered > 0) {
            rebuildSortedQuests();
        }
        return registered;
    }

    private static boolean mayRegisterMissive(LostTalesQuestDefinition quest) {
        return quest != null && LostTalesQuestIds.fits(quest.getId())
                && !STATIC_QUESTS_BY_ID.containsKey(quest.getId())
                && !SERVER_QUESTS_BY_ID.containsKey(quest.getId());
    }

    public static synchronized void retainMissives(Set<String> held) {
        ensureLoaded();
        if (held != null && MISSIVES_BY_ID.keySet().retainAll(held)) {
            rebuildSortedQuests();
        }
    }

    public static synchronized void clearMissives() {
        ensureLoaded();
        if (!MISSIVES_BY_ID.isEmpty()) {
            MISSIVES_BY_ID.clear();
            rebuildSortedQuests();
        }
    }

    private static void rebuildSortedQuests() {
        LinkedHashMap<String, LostTalesQuestDefinition> merged = new LinkedHashMap<String, LostTalesQuestDefinition>();
        merged.putAll(STATIC_QUESTS_BY_ID);
        merged.putAll(SERVER_QUESTS_BY_ID);
        merged.putAll(MISSIVES_BY_ID);

        List<LostTalesQuestDefinition> sorted = new ArrayList<LostTalesQuestDefinition>(merged.values());
        Collections.sort(sorted, new Comparator<LostTalesQuestDefinition>() {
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
        sortedQuests = Collections.unmodifiableList(sorted);
        List<LostTalesQuestDefinition> blocks = new ArrayList<LostTalesQuestDefinition>();
        List<LostTalesQuestDefinition> creatures = new ArrayList<LostTalesQuestDefinition>();
        List<LostTalesQuestDefinition> rumours = new ArrayList<LostTalesQuestDefinition>();
        for (LostTalesQuestDefinition quest : sorted) {
            if (quest.isWorldQuest()) {
                continue;
            }
            if (quest.canStartFromInteraction()) {
                if (LostTalesQuestParams.value(quest.getInteraction(), "block").length() > 0) {
                    blocks.add(quest);
                }
                if (LostTalesQuestParams.value(quest.getInteraction(), "entity").length() > 0) {
                    creatures.add(quest);
                }
            }
            if (!LostTalesQuestRules.rumour(quest).isEmpty()) {
                rumours.add(quest);
            }
        }
        blockGiven = Collections.unmodifiableList(blocks);
        creatureGiven = Collections.unmodifiableList(creatures);
        rumoured = Collections.unmodifiableList(rumours);
    }

    private static final BundledQuestFiles.Source CLASSPATH =
            new BundledQuestFiles.Source() {
                @Override
                public Reader open(String path) {
                    InputStream stream = LostTalesQuestRegistry.class
                            .getClassLoader().getResourceAsStream(
                                    BundledQuestFiles.classpathPath(path));
                    return stream == null ? null
                            : new InputStreamReader(stream, StandardCharsets.UTF_8);
                }
            };
}
