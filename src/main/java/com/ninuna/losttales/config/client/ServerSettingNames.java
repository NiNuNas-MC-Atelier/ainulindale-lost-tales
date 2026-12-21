package com.ninuna.losttales.config.client;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

final class ServerSettingNames {
    private static final Set<String> SMALL_WORDS = new HashSet<String>(
            Arrays.asList("a", "an", "and", "as", "at", "by", "for", "from",
                    "in", "of", "on", "or", "per", "the", "to", "with"));

    private ServerSettingNames() {}

    static String name(String key) {
        List<String> words = words(key == null ? "" : key);
        StringBuilder name = new StringBuilder();
        for (int index = 0; index < words.size(); index++) {
            String word = words.get(index);
            String lower = word.toLowerCase(Locale.ROOT);
            if (name.length() > 0) {
                name.append(' ');
            }
            if (index > 0 && SMALL_WORDS.contains(lower)) {
                name.append(lower);
            } else {
                name.append(Character.toUpperCase(word.charAt(0)))
                        .append(word.substring(1));
            }
        }
        return name.toString();
    }

    static String camelCase(String key) {
        List<String> words = words(key == null ? "" : key);
        StringBuilder joined = new StringBuilder();
        for (String word : words) {
            joined.append(joined.length() == 0 ? word
                    : Character.toUpperCase(word.charAt(0)) + word.substring(1));
        }
        return joined.toString();
    }

    static List<String> words(String key) {
        List<String> words = new ArrayList<String>();
        StringBuilder word = new StringBuilder();
        for (int index = 0; index < key.length(); index++) {
            char character = key.charAt(index);
            if (character == '_' || character == '-' || character == '.'
                    || Character.isWhitespace(character)) {
                add(words, word);
                continue;
            }
            if (Character.isUpperCase(character) && word.length() > 0) {
                char before = key.charAt(index - 1);
                boolean afterSmall = Character.isLowerCase(before)
                        || Character.isDigit(before);
                boolean endsRun = Character.isUpperCase(before)
                        && index + 1 < key.length()
                        && Character.isLowerCase(key.charAt(index + 1));
                if (afterSmall || endsRun) {
                    add(words, word);
                }
            }
            word.append(character);
        }
        add(words, word);
        return words;
    }

    private static void add(List<String> words, StringBuilder word) {
        if (word.length() > 0) {
            words.add(word.toString());
            word.setLength(0);
        }
    }
}
