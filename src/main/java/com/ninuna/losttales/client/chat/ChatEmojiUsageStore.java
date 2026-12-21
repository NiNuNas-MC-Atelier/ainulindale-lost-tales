package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.character.LostTalesClientAccount;
import com.ninuna.losttales.config.LostTalesConfigFiles;
import com.ninuna.losttales.chat.emoji.ChatEmoji;
import com.ninuna.losttales.util.LostTalesTextFiles;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// Unknown emoji names are dropped on save, so a registry change can't corrupt the file.
public final class ChatEmojiUsageStore {
    static final String FOLDER = LostTalesConfigFiles.CHAT_EMOJIS;
    private static final int MAX_COUNT = 1000000;

    private static File storeFile;
    private static final Set<String> favoriteNames = new HashSet<String>();
    private static final Map<String, Integer> useCounts =
            new HashMap<String, Integer>();

    private ChatEmojiUsageStore() {}

    public static synchronized void initialize(File configDirectory) {
        initialize(configDirectory, configDirectory == null ? null
                : LostTalesClientAccount.signedInId());
    }

    static synchronized void initialize(File configDirectory, UUID accountId) {
        storeFile = configDirectory == null || accountId == null ? null
                : new File(new File(configDirectory, FOLDER), accountId + ".txt");
        favoriteNames.clear();
        useCounts.clear();
        load();
    }

    public static synchronized boolean isFavorite(ChatEmoji emoji) {
        return emoji != null && favoriteNames.contains(emoji.getName());
    }

    public static synchronized void toggleFavorite(ChatEmoji emoji) {
        if (emoji == null) {
            return;
        }
        if (!favoriteNames.remove(emoji.getName())) {
            favoriteNames.add(emoji.getName());
        }
        save();
    }

    public static synchronized void recordUse(ChatEmoji emoji) {
        if (emoji == null) {
            return;
        }
        Integer current = useCounts.get(emoji.getName());
        int count = current == null ? 0 : current.intValue();
        useCounts.put(emoji.getName(),
                Integer.valueOf(Math.min(MAX_COUNT, count + 1)));
        save();
    }

    public static synchronized List<ChatEmoji> getFavorites() {
        List<ChatEmoji> result = new ArrayList<ChatEmoji>();
        for (ChatEmoji emoji : ChatEmoji.values()) {
            if (favoriteNames.contains(emoji.getName())) {
                result.add(emoji);
            }
        }
        return result;
    }

    public static synchronized List<ChatEmoji> getFrequentlyUsed(int limit) {
        List<ChatEmoji> used = new ArrayList<ChatEmoji>();
        for (ChatEmoji emoji : ChatEmoji.values()) {
            if (useCounts.containsKey(emoji.getName())) {
                used.add(emoji);
            }
        }
        Collections.sort(used, new Comparator<ChatEmoji>() {
            @Override
            public int compare(ChatEmoji left, ChatEmoji right) {
                int byCount = countOf(right) - countOf(left);
                return byCount != 0
                        ? byCount : left.ordinal() - right.ordinal();
            }
        });
        return used.size() > Math.max(0, limit)
                ? used.subList(0, Math.max(0, limit)) : used;
    }

    private static int countOf(ChatEmoji emoji) {
        Integer count = useCounts.get(emoji.getName());
        return count == null ? 0 : count.intValue();
    }

    private static void load() {
        File file = storeFile;
        if (file == null || !file.isFile()) {
            return;
        }
        List<String> lines = LostTalesTextFiles.readLines(file,
                2 * ChatEmoji.values().length);
        if (lines != null) {
            for (String line : lines) {
                parseLine(line.trim());
            }
        }
    }

    private static void parseLine(String line) {
        String[] parts = line.split(" ");
        if (parts.length == 2 && "favorite".equals(parts[0])
                && ChatEmoji.fromName(parts[1]) != null) {
            favoriteNames.add(parts[1]);
            return;
        }
        if (parts.length == 3 && "count".equals(parts[0])
                && ChatEmoji.fromName(parts[1]) != null) {
            try {
                int count = Integer.parseInt(parts[2]);
                if (count > 0) {
                    useCounts.put(parts[1],
                            Integer.valueOf(Math.min(MAX_COUNT, count)));
                }
            } catch (NumberFormatException ignored) {
                // Broken counts are dropped.
            }
        }
    }

    private static void save() {
        File file = storeFile;
        if (file == null) {
            return;
        }
        List<String> lines = new ArrayList<String>();
        for (ChatEmoji emoji : ChatEmoji.values()) {
            if (favoriteNames.contains(emoji.getName())) {
                lines.add("favorite " + emoji.getName());
            }
        }
        for (ChatEmoji emoji : ChatEmoji.values()) {
            Integer count = useCounts.get(emoji.getName());
            if (count != null && count.intValue() > 0) {
                lines.add("count " + emoji.getName() + " " + count);
            }
        }
        LostTalesTextFiles.writeLines(file, lines);
    }
}
