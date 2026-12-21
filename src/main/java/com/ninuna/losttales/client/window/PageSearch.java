package com.ninuna.losttales.client.window;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class PageSearch {

    public static final PageSearch NONE = new PageSearch("");

    private final List<String> words;

    private PageSearch(String raw) {
        List<String> found = new ArrayList<String>();
        String text = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (text.length() > 0) {
            for (String word : text.split("\\s+")) {
                if (word.length() > 0) {
                    found.add(word);
                }
            }
        }
        this.words = Collections.unmodifiableList(found);
    }

    public static PageSearch of(String raw) {
        PageSearch query = new PageSearch(raw);
        return query.isEmpty() ? NONE : query;
    }

    public boolean isEmpty() {
        return this.words.isEmpty();
    }

    public boolean matches(String... parts) {
        if (isEmpty()) {
            return true;
        }
        StringBuilder haystack = new StringBuilder();
        if (parts != null) {
            for (String part : parts) {
                if (part != null && part.length() > 0) {
                    haystack.append(part).append(' ');
                }
            }
        }
        String text = haystack.toString().toLowerCase(Locale.ROOT);
        for (int index = 0; index < this.words.size(); index++) {
            if (text.indexOf(this.words.get(index)) < 0) {
                return false;
            }
        }
        return true;
    }
}
