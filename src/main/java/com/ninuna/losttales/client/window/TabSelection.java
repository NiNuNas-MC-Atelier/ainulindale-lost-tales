package com.ninuna.losttales.client.window;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Pointer state only, kept out of WindowLayout and gone with the session. The marks always hold the
// tab in front, so a group never leaves the input outside it.
public final class TabSelection {
    private static String windowId;
    private static final Set<WindowPage> TABS = new HashSet<WindowPage>();

    private TabSelection() {}

    public static synchronized String windowId() {
        return TABS.isEmpty() ? null : windowId;
    }

    public static synchronized boolean isSelected(WindowPage tab) {
        return tab != null && TABS.contains(tab);
    }

    public static synchronized boolean isGroup() {
        return TABS.size() > 1;
    }

    public static synchronized void selectOnly(String window, WindowPage tab) {
        TABS.clear();
        windowId = window;
        if (tab != null && window != null) {
            TABS.add(tab);
        }
    }

    public static synchronized void toggle(String window, WindowPage anchor,
                                    WindowPage tab) {
        if (tab == null || window == null) {
            return;
        }
        if (!window.equals(windowId) || TABS.isEmpty()) {
            selectOnly(window, anchor);
            TABS.add(tab);
            return;
        }
        if (tab.equals(anchor)) {
            return;
        }
        if (!TABS.remove(tab)) {
            TABS.add(tab);
        }
    }

    static synchronized void selectAll(String window, List<WindowPage> tabs) {
        TABS.clear();
        windowId = window;
        if (tabs != null && window != null) {
            TABS.addAll(tabs);
        }
        if (TABS.isEmpty()) {
            windowId = null;
        }
    }

    public static synchronized List<WindowPage> selectedIn(Window window) {
        List<WindowPage> result = new ArrayList<WindowPage>();
        if (window == null || TABS.isEmpty()
                || !window.getId().equals(windowId)) {
            return result;
        }
        List<WindowPage> tabs = window.getTabs();
        for (int index = 0; index < tabs.size(); index++) {
            if (TABS.contains(tabs.get(index))) {
                result.add(tabs.get(index));
            }
        }
        return result;
    }

    public static synchronized void prune() {
        Window window = WindowLayout.window(windowId);
        if (window == null) {
            clear();
            return;
        }
        TABS.retainAll(window.getTabs());
        if (TABS.isEmpty()) {
            windowId = null;
        }
    }

    public static synchronized void clear() {
        TABS.clear();
        windowId = null;
    }
}
