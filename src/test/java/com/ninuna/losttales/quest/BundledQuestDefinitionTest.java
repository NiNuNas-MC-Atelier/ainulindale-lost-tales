package com.ninuna.losttales.quest;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

// A broken quest JSON would otherwise only show up when a player walks into it. Reads
// quests/index.json the way the game does and fails on a missing file, a repeated id, an empty
// stage or an objective missing what its type needs.
public final class BundledQuestDefinitionTest {

    private static final String ROOT = "/assets/losttales/";
    private static final Charset UTF_8 = Charset.forName("UTF-8");

    @Test
    public void everyIndexedQuestParsesAndValidatesCleanly() {
        List<String> files = index();
        assertTrue("the index names some quests", files.size() > 0);

        BundledQuestFiles.Result read = BundledQuestFiles.read(
                new BundledQuestFiles.Source() {
                    @Override
                    public Reader open(String path) {
                        return BundledQuestDefinitionTest.open(path);
                    }
                });
        assertEquals("no bundled file is left out",
                new ArrayList<String>(), read.problems);
        assertEquals("every indexed file loads", files.size(),
                read.quests.size());
        Set<String> ids = new HashSet<String>();
        for (LostTalesQuestDefinition quest : read.quests) {
            assertTrue(quest.getId() + " has no title",
                    quest.getTitle() != null && quest.getTitle().length() > 0);
            assertTrue("two quests share the id " + quest.getId(),
                    ids.add(quest.getId()));
        }

        assertEquals("the bundled quests raise no warnings",
                new ArrayList<String>(),
                LostTalesQuestDefinitionValidator.describeWarnings(read.quests));
    }

    @Test
    public void niaIsNamedByHerRegisteredName() {
        LostTalesQuestDefinition quest = parse("quests/tutorial/meet_nia.json");
        assertEquals("losttales.Nia",
                LostTalesQuestParams.value(quest.getInteraction(), "entity"));
    }

    @Test
    public void niasTutorialEndsInADelivery() {
        LostTalesQuestDefinition quest = parse("quests/tutorial/meet_nia.json");
        assertNotNull(quest);
        LostTalesQuestStageDefinition last = quest.getStages()
                .get(quest.getStages().size() - 1);
        LostTalesQuestObjectiveDefinition objective = last.getObjectives().get(0);
        assertTrue("the last thing asked is a delivery",
                LostTalesQuestObjectiveType.DELIVER.is(objective));
        assertEquals("minecraft:stick", objective.getParam("item", ""));
        assertEquals(4, LostTalesQuestObjectiveTextHelper
                .getObjectiveTargetCount(objective));
        assertTrue("it names who receives them",
                objective.getParam("entity", "").length() > 0);
    }

    @Test
    public void thePathPaysEachNextQuestsStarter() {
        List<LostTalesQuestDefinition> path = new ArrayList<LostTalesQuestDefinition>();
        Set<String> ids = new HashSet<String>();
        for (String file : index()) {
            LostTalesQuestDefinition quest = parse(file);
            ids.add(quest.getId());
            if (file.startsWith("quests/path/survivalist/")) {
                path.add(quest);
            }
        }
        assertEquals("the Path's seven quests", 7, path.size());
        for (int index = 0; index < path.size(); index++) {
            String next = index + 1 < path.size() ? path.get(index + 1).getId() : "";
            assertEquals(path.get(index).getId() + " pays the next one's starter",
                    next, LostTalesQuestRewards.starter(path.get(index).getRewards()));
        }
        for (String file : index()) {
            String starter = LostTalesQuestRewards.starter(parse(file).getRewards());
            if (starter.length() > 0) {
                assertTrue(file + " pays the starter of a bundled quest", ids.contains(starter));
                assertTrue(starter + " starts by its starter",
                        parse(file.substring(0, file.indexOf("quests/") + 7)
                                + starter.substring(starter.indexOf(':') + 1) + ".json")
                                .canStartFromItem());
            }
        }
    }

    @Test
    public void theCheeseCacheWaitsADay() {
        LostTalesQuestDefinition quest = parse("quests/tutorial/cheese_cache.json");
        assertTrue(quest.isRepeatable());
        assertEquals(LostTalesQuestRules.TICKS_PER_DAY,
                LostTalesQuestRules.repeatAfterTicks(quest));
    }

    private static List<String> index() {
        Reader reader = open("quests/index.json");
        assertNotNull("quests/index.json is missing from the jar", reader);
        try {
            return LostTalesQuestDefinitionJsonParser.parseQuestIndex(reader);
        } finally {
            close(reader);
        }
    }

    private static LostTalesQuestDefinition parse(String file) {
        Reader reader = open(file);
        assertNotNull(file + " is named by the index but is not in the jar",
                reader);
        try {
            return LostTalesQuestDefinitionJsonParser.parseQuest(reader, file,
                    new java.util.ArrayList<String>());
        } finally {
            close(reader);
        }
    }

    private static Reader open(String file) {
        InputStream stream = BundledQuestDefinitionTest.class
                .getResourceAsStream(ROOT + file);
        return stream == null ? null : new InputStreamReader(stream, UTF_8);
    }

    private static void close(Reader reader) {
        try {
            if (reader != null) {
                reader.close();
            }
        } catch (java.io.IOException ignored) {
            // Reading a bundled file is all this test does.
        }
    }
}
