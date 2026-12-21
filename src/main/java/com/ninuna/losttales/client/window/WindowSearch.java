package com.ninuna.losttales.client.window;

import java.util.HashMap;
import java.util.Map;

public final class WindowSearch {
    private static final Map<String, String> WORDS = new HashMap<String, String>();
    private static final Map<String, Integer> CLEARED = new HashMap<String, Integer>();
    private static int turn;
    private static int epoch;
    private static String windowId;
    private static String copyId;

    private WindowSearch() {}

    public static synchronized boolean isOpen() {
        return windowId != null;
    }

    public static synchronized boolean isOpenOn(String id) {
        return windowId != null && windowId.equals(id);
    }

    public static synchronized String windowId() {
        return windowId;
    }

    public static synchronized String query() {
        return copyId == null ? "" : wordsOf(copyId);
    }

    public static synchronized String wordsOf(WindowPage copy) {
        return copy == null ? "" : wordsOf(copy.id());
    }

    public static synchronized String wordsOf(String id) {
        String words = id == null ? null : WORDS.get(id);
        return words == null ? "" : words;
    }

    public static String wordsIn(String windowId) {
        return wordsOf(frontOf(windowId));
    }

    public static WindowPage frontOf(String windowId) {
        Window window = windowId == null ? null : WindowLayout.window(windowId);
        return window == null ? null
                : WindowFrame.activeTab(window, WindowFrame.visibleTabs(window));
    }

    public static synchronized int generation(String id) {
        Integer cleared = id == null ? null : CLEARED.get(id);
        return cleared == null ? 0 : cleared.intValue();
    }

    public static synchronized int epoch() {
        return epoch;
    }

    public static synchronized void open(String id, WindowPage copy) {
        if (id == null || copy == null) {
            return;
        }
        windowId = id;
        copyId = copy.id();
    }

    public static synchronized boolean typesFor(WindowPage copy) {
        return copy != null && copy.id().equals(copyId);
    }

    public static synchronized void release() {
        windowId = null;
        copyId = null;
    }

    public static synchronized void releaseUnless(String activeWindowId) {
        if (windowId != null && !windowId.equals(activeWindowId)) {
            release();
        }
    }

    public static synchronized void setQuery(String text) {
        if (copyId != null) {
            setWords(copyId, text);
        }
    }

    static synchronized void setWords(String id, String text) {
        if (id == null) {
            return;
        }
        if (text == null || text.length() == 0) {
            WORDS.remove(id);
        } else {
            WORDS.put(id, text);
        }
    }

    public static synchronized void clear(String id) {
        if (id == null) {
            return;
        }
        WORDS.remove(id);
        CLEARED.put(id, Integer.valueOf(++turn));
    }

    public static synchronized void forget(WindowPage copy) {
        if (copy != null) {
            clear(copy.id());
        }
    }

    public static synchronized void forgetAll() {
        WORDS.clear();
        CLEARED.clear();
        epoch++;
        release();
    }
}
