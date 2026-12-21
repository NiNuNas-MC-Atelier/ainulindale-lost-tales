package com.ninuna.losttales.client.chat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;

final class ChatSentHistory {
    // Same as vanilla's single history.
    static final int MAX_ENTRIES_PER_PAGE = 100;
    static final int MAX_PAGES = 64;

    private final LinkedHashMap<ConversationPage, ArrayList<String>> entries =
            new LinkedHashMap<ConversationPage, ArrayList<String>>();
    private ConversationPage browsing;
    private int cursor;
    private String pending = "";

    void record(ConversationPage page, String text) {
        endBrowse();
        String line = text == null ? "" : text.trim();
        if (page == null || line.length() == 0) {
            return;
        }
        ArrayList<String> lines = this.entries.remove(page);
        if (lines == null) {
            lines = new ArrayList<String>();
            while (this.entries.size() >= MAX_PAGES) {
                Iterator<ConversationPage> oldest = this.entries.keySet().iterator();
                oldest.next();
                oldest.remove();
            }
        }
        lines.add(line);
        while (lines.size() > MAX_ENTRIES_PER_PAGE) {
            lines.remove(0);
        }
        this.entries.put(page, lines);
    }

    String step(ConversationPage page, int direction, String fieldText) {
        if (page == null || direction == 0) {
            return null;
        }
        List<String> lines = entries(page);
        if (!page.equals(this.browsing)) {
            if (lines.isEmpty()) {
                return null;
            }
            this.browsing = page;
            this.cursor = lines.size();
            this.pending = fieldText == null ? "" : fieldText;
        }
        int next = Math.max(0, Math.min(lines.size(), this.cursor + direction));
        if (next == this.cursor) {
            return null;
        }
        if (next == lines.size()) {
            String restored = this.pending;
            endBrowse();
            return restored;
        }
        this.cursor = next;
        return lines.get(next);
    }

    void endBrowse() {
        this.browsing = null;
        this.cursor = 0;
        this.pending = "";
    }

    void forgetConversations() {
        Iterator<ConversationPage> pages = this.entries.keySet().iterator();
        while (pages.hasNext()) {
            if (pages.next().isWhisper()) {
                pages.remove();
            }
        }
        if (this.browsing != null && this.browsing.isWhisper()) {
            endBrowse();
        }
    }

    void clear() {
        this.entries.clear();
        endBrowse();
    }

    void forget(ConversationPage page) {
        this.entries.remove(page);
        if (page != null && page.equals(this.browsing)) {
            endBrowse();
        }
    }

    List<String> entries(ConversationPage page) {
        ArrayList<String> lines = page == null ? null : this.entries.get(page);
        return lines == null ? Collections.<String>emptyList()
                : Collections.unmodifiableList(lines);
    }
}
