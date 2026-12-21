package com.ninuna.losttales.quest;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.util.LostTalesCloseables;
import com.ninuna.losttales.util.LostTalesLangFile;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class BundledQuestFiles {
    public static final String INDEX_FILE = "quests/index.json";

    private BundledQuestFiles() {}

    public interface Source {
        Reader open(String path) throws IOException;
    }

    public static final class Result {
        public final List<LostTalesQuestDefinition> quests;
        public final List<String> problems;

        Result(List<LostTalesQuestDefinition> quests, List<String> problems) {
            this.quests = Collections.unmodifiableList(quests);
            this.problems = Collections.unmodifiableList(problems);
        }
    }

    public static Result read(Source source) {
        List<String> problems = new ArrayList<String>();
        Map<String, LostTalesQuestDefinition> byId =
                new LinkedHashMap<String, LostTalesQuestDefinition>();
        Map<String, String> fileOf = new LinkedHashMap<String, String>();
        for (String file : index(source, problems)) {
            List<String> unread = new ArrayList<String>();
            LostTalesQuestDefinition quest = parse(source, file, problems,
                    unread);
            if (quest == null) {
                continue;
            }
            if (!LostTalesQuestIds.fits(quest.getId())) {
                problems.add(file + ": its id is longer than "
                        + LostTalesQuestIds.MAX_BYTES + " bytes");
                continue;
            }
            if (!LostTalesQuestWords.isKeySafe(quest.getId())) {
                problems.add(file + ": its id " + quest.getId()
                        + " cannot be used for lang keys (use only lower-case letters, digits"
                        + " and _ . / :)");
                continue;
            }
            String earlier = fileOf.get(quest.getId());
            if (earlier != null) {
                problems.add(file + ": the id " + quest.getId()
                        + " is already used by " + earlier);
                continue;
            }
            LostTalesQuestDefinition worded = LostTalesQuestWords.bundled(
                    quest, LostTalesLangFile.english());
            List<String> warnings = LostTalesQuestDefinitionValidator
                    .warningsOf(worded, unread);
            if (!warnings.isEmpty()) {
                for (String warning : warnings) {
                    problems.add(file + ": " + warning);
                }
                continue;
            }
            fileOf.put(quest.getId(), file);
            byId.put(quest.getId(), worded);
        }
        return new Result(new ArrayList<LostTalesQuestDefinition>(
                byId.values()), problems);
    }

    public static String classpathPath(String questFile) {
        String normalized = LostTalesQuestDefinitionJsonParser.normalizeQuestFile(questFile);
        int colon = normalized.indexOf(':');
        if (colon > 0) {
            return "assets/" + normalized.substring(0, colon) + "/"
                    + normalized.substring(colon + 1);
        }
        return "assets/" + LostTalesMetaData.MOD_ID + "/" + normalized;
    }

    private static List<String> index(Source source, List<String> problems) {
        Reader reader = null;
        try {
            reader = source.open(INDEX_FILE);
            if (reader == null) {
                problems.add(INDEX_FILE + " is missing, so no bundled quests are loaded");
                return Collections.emptyList();
            }
            return LostTalesQuestDefinitionJsonParser.parseQuestIndex(reader);
        } catch (IOException unreadable) {
            problems.add(INDEX_FILE + " cannot be read, so no bundled quests are loaded: "
                    + unreadable.getMessage());
        } catch (RuntimeException malformed) {
            problems.add(INDEX_FILE + " cannot be read, so no bundled quests are loaded: "
                    + malformed.getMessage());
        } finally {
            LostTalesCloseables.closeQuietly(reader);
        }
        return Collections.emptyList();
    }

    private static LostTalesQuestDefinition parse(Source source, String file,
            List<String> problems, List<String> unread) {
        Reader reader = null;
        try {
            reader = source.open(file);
            if (reader == null) {
                problems.add(file + " is in the index but missing");
                return null;
            }
            LostTalesQuestDefinition quest =
                    LostTalesQuestDefinitionJsonParser.parseQuest(reader,
                            file, unread);
            if (quest == null) {
                problems.add(file + " is not a quest");
            }
            return quest;
        } catch (IOException unreadable) {
            problems.add(file + " cannot be read: " + unreadable.getMessage());
        } catch (RuntimeException malformed) {
            problems.add(file + " is not a quest: " + malformed.getMessage());
        } finally {
            LostTalesCloseables.closeQuietly(reader);
        }
        return null;
    }
}
