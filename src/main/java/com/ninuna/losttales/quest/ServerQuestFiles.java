package com.ninuna.losttales.quest;

import com.ninuna.losttales.network.packet.LostTalesQuestDefinitionCodec;
import com.ninuna.losttales.util.LostTalesCloseables;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

// One JSON file each in config/losttales/quests/, same form as the bundled ones. A file is left
// out, with a log line per reason, when it's too big, unreadable, reuses an id, raises a warning or
// names a missing item.
public final class ServerQuestFiles {
    public static final String DIRECTORY = "losttales/quests";
    public static final int MAX_FILES = 256;
    public static final long MAX_FILE_BYTES = 64L * 1024L;
    public static final int MAX_SENT_BYTES = 4 * 1024 * 1024;
    private static final String MISSIVE_PATH = "missive/";

    private static File directory;

    private ServerQuestFiles() {}

    public static synchronized void configure(File modConfigurationDirectory) {
        directory = modConfigurationDirectory == null ? null
                : new File(modConfigurationDirectory, DIRECTORY);
    }

    public static synchronized File directory() {
        return directory;
    }

    public static final class Result {
        public final List<LostTalesQuestDefinition> quests;
        public final List<String> problems;

        Result(List<LostTalesQuestDefinition> quests, List<String> problems) {
            this.quests = Collections.unmodifiableList(quests);
            this.problems = Collections.unmodifiableList(problems);
        }
    }

    public static Result read(File folder, Collection<String> takenIds,
                              QuestItemNames.Items items) {
        List<LostTalesQuestDefinition> quests =
                new ArrayList<LostTalesQuestDefinition>();
        List<String> problems = new ArrayList<String>();
        if (folder == null) {
            return new Result(quests, problems);
        }
        if (!folder.isDirectory() && !folder.mkdirs() && !folder.isDirectory()) {
            problems.add("cannot create the folder " + folder.getPath());
            return new Result(quests, problems);
        }
        File[] candidates = folder.listFiles();
        if (candidates == null) {
            problems.add("cannot list the folder " + folder.getPath());
            return new Result(quests, problems);
        }
        List<File> files = new ArrayList<File>();
        for (File candidate : candidates) {
            if (candidate != null && candidate.isFile() && candidate.getName()
                    .toLowerCase(Locale.ROOT).endsWith(".json")) {
                files.add(candidate);
            }
        }
        Collections.sort(files, new Comparator<File>() {
            @Override
            public int compare(File left, File right) {
                return left.getName().compareToIgnoreCase(right.getName());
            }
        });
        if (files.size() > MAX_FILES) {
            problems.add("the folder has " + files.size()
                    + " quest files, only the first " + MAX_FILES
                    + " by name are read");
            files = new ArrayList<File>(files.subList(0, MAX_FILES));
        }
        Set<String> ids = new HashSet<String>();
        if (takenIds != null) {
            ids.addAll(takenIds);
        }
        long sent = 0L;
        for (File file : files) {
            String name = file.getName();
            if (!isDirectChild(folder, file)) {
                problems.add(name + " is outside the quest folder");
                continue;
            }
            if (file.length() > MAX_FILE_BYTES) {
                problems.add(name + " is larger than " + MAX_FILE_BYTES
                        + " bytes");
                continue;
            }
            List<String> unread = new ArrayList<String>();
            LostTalesQuestDefinition quest = parse(file, problems, unread);
            if (quest == null) {
                continue;
            }
            List<String> refusals = refusals(quest, ids, unread, items);
            if (!refusals.isEmpty()) {
                for (String refusal : refusals) {
                    problems.add(name + ": " + refusal);
                }
                continue;
            }
            int size = LostTalesQuestDefinitionCodec.encodedSize(quest);
            if (sent + size > MAX_SENT_BYTES) {
                problems.add(name + ": the server's quests would go over "
                        + MAX_SENT_BYTES + " bytes for every player who joins");
                continue;
            }
            sent += size;
            ids.add(quest.getId());
            quests.add(quest);
        }
        return new Result(quests, problems);
    }

    static List<String> refusals(LostTalesQuestDefinition quest,
            Set<String> taken, List<String> unread, QuestItemNames.Items items) {
        List<String> refusals = new ArrayList<String>();
        String id = quest.getId();
        if (taken.contains(id)) {
            refusals.add("the id " + id + " is already used by a quest");
        }
        int colon = id.indexOf(':');
        String path = (colon >= 0 ? id.substring(colon + 1) : id)
                .toLowerCase(Locale.ROOT);
        if (path.startsWith(MISSIVE_PATH)) {
            refusals.add("the id " + id + " is a missive id");
        }
        refusals.addAll(LostTalesQuestDefinitionValidator.warningsOf(quest,
                unread));
        refusals.addAll(QuestItemNames.problems(quest, items));
        if (LostTalesQuestDefinitionCodec.encodedSize(quest) < 0) {
            refusals.add("it cannot be sent to a player: an id, a name or a"
                    + " text is too long, or it holds too many stages,"
                    + " objectives or parameters");
        }
        return refusals;
    }

    private static LostTalesQuestDefinition parse(File file,
            List<String> problems, List<String> unread) {
        Reader reader = null;
        try {
            reader = new InputStreamReader(new FileInputStream(file),
                    StandardCharsets.UTF_8);
            LostTalesQuestDefinition quest = LostTalesQuestDefinitionJsonParser
                    .parseQuest(reader, "quests/" + file.getName(), unread);
            if (quest == null) {
                problems.add(file.getName() + " is not a quest");
            }
            return quest;
        } catch (IOException unreadable) {
            problems.add(file.getName() + " cannot be read: "
                    + unreadable.getMessage());
            return null;
        } catch (RuntimeException malformed) {
            problems.add(file.getName() + " is not a quest: "
                    + malformed.getMessage());
            return null;
        } finally {
            LostTalesCloseables.closeQuietly(reader);
        }
    }

    private static boolean isDirectChild(File folder, File file) {
        try {
            return folder.getCanonicalFile().equals(
                    file.getCanonicalFile().getParentFile());
        } catch (IOException unknowable) {
            return false;
        }
    }
}
