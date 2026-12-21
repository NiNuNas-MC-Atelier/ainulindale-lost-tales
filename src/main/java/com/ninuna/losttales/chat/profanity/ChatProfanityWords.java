package com.ninuna.losttales.chat.profanity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Words are stored with letter runs collapsed, so fuuuck matches fuck but as doesn't match ass.
public final class ChatProfanityWords {
    public static final int MAX_WORDS = 256;
    public static final int MAX_WORD_LENGTH = 24;
    public static final int MAX_ENTRY_BYTES = (2 * MAX_WORD_LENGTH + 1) * 3;

    public static final ChatProfanityWords NONE = new ChatProfanityWords(
            Collections.<String, Entry>emptyMap());

    static final class Entry {
        final String word;
        final String collapsed;
        final int[] runs;
        final String replacement;

        Entry(String word, String replacement) {
            this.word = word;
            this.collapsed = collapse(word);
            this.runs = runsOf(word);
            this.replacement = replacement;
        }
    }

    private final Map<String, Entry> byCollapsed;

    private ChatProfanityWords(Map<String, Entry> byCollapsed) {
        this.byCollapsed = byCollapsed;
    }

    public static ChatProfanityWords parse(String[] lines, int limit,
                                           List<String> warnings) {
        Map<String, Entry> entries = new LinkedHashMap<String, Entry>();
        if (lines == null) {
            return new ChatProfanityWords(entries);
        }
        for (int index = 0; index < lines.length; index++) {
            String line = lines[index] == null ? "" : lines[index].trim();
            if (line.length() == 0 || line.charAt(0) == '#') {
                continue;
            }
            int equals = line.indexOf('=');
            String word = lowercase(equals < 0 ? line
                    : line.substring(0, equals).trim());
            String replacement = equals < 0 ? ""
                    : lowercase(line.substring(equals + 1).trim());
            if (!isWord(word) || !isWord(replacement)) {
                warn(warnings, "Profanity entry '" + line + "' is not word=replacement, with"
                        + " both made of letters and up to "
                        + MAX_WORD_LENGTH + " long, skipped");
                continue;
            }
            Entry entry = new Entry(word, replacement);
            if (entries.containsKey(entry.collapsed)) {
                warn(warnings, "Profanity entry '" + line + "' has a word that is already"
                        + " listed (" + entries.get(entry.collapsed).word
                        + "), skipped");
                continue;
            }
            if (entries.size() >= limit) {
                warn(warnings, "Profanity entry '" + line + "' is past the limit of "
                        + limit + " words a list can hold, so it and the rest were skipped");
                break;
            }
            entries.put(entry.collapsed, entry);
        }
        return new ChatProfanityWords(entries);
    }

    public ChatProfanityWords plus(ChatProfanityWords other) {
        if (other == null || other.isEmpty()) {
            return this;
        }
        if (isEmpty()) {
            return other;
        }
        Map<String, Entry> merged = new LinkedHashMap<String, Entry>(this.byCollapsed);
        merged.putAll(other.byCollapsed);
        return new ChatProfanityWords(merged);
    }

    public boolean isEmpty() {
        return this.byCollapsed.isEmpty();
    }

    public int size() {
        return this.byCollapsed.size();
    }

    public List<String> entries() {
        List<String> lines = new ArrayList<String>(this.byCollapsed.size());
        for (Entry entry : this.byCollapsed.values()) {
            lines.add(entry.word + "=" + entry.replacement);
        }
        return lines;
    }

    Entry lookup(String collapsed, int[] runs) {
        Entry entry = this.byCollapsed.get(collapsed);
        if (entry == null || runs.length != entry.runs.length) {
            return null;
        }
        for (int index = 0; index < runs.length; index++) {
            if (runs[index] < entry.runs[index]) {
                return null;
            }
        }
        return entry;
    }

    static String collapse(String word) {
        StringBuilder collapsed = new StringBuilder(word.length());
        for (int index = 0; index < word.length(); index++) {
            char letter = word.charAt(index);
            if (index == 0 || letter != word.charAt(index - 1)) {
                collapsed.append(letter);
            }
        }
        return collapsed.toString();
    }

    static int[] runsOf(String word) {
        List<Integer> runs = new ArrayList<Integer>();
        int length = 0;
        for (int index = 0; index < word.length(); index++) {
            length++;
            if (index + 1 == word.length()
                    || word.charAt(index + 1) != word.charAt(index)) {
                runs.add(Integer.valueOf(length));
                length = 0;
            }
        }
        int[] lengths = new int[runs.size()];
        for (int index = 0; index < lengths.length; index++) {
            lengths[index] = runs.get(index).intValue();
        }
        return lengths;
    }

    static String lowercase(String text) {
        StringBuilder lowered = new StringBuilder(text.length());
        for (int index = 0; index < text.length(); index++) {
            lowered.append(Character.toLowerCase(text.charAt(index)));
        }
        return lowered.toString();
    }

    private static boolean isWord(String text) {
        if (text.length() == 0 || text.length() > MAX_WORD_LENGTH) {
            return false;
        }
        for (int index = 0; index < text.length(); index++) {
            if (!Character.isLetter(text.charAt(index))) {
                return false;
            }
        }
        return true;
    }

    private static void warn(List<String> warnings, String message) {
        if (warnings != null) {
            warnings.add(message);
        }
    }
}
