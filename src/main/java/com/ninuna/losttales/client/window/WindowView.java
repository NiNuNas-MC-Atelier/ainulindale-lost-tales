package com.ninuna.losttales.client.window;

public final class WindowView {
    private static View current;
    private static View last;
    private static View previous;
    private static boolean pinnedPass;

    private WindowView() {}

    public static synchronized void forChat() {
        turnTo(Views.of(PageCategory.CHANNELS));
    }

    public static synchronized void forConsole() {
        turnTo(Views.of(PageCategory.CONSOLES));
    }

    public static synchronized void forPage(OtherPage shown) {
        turnTo(Views.of(shown == null ? PageCategory.CHANNELS
                : shown.category()));
    }

    public static synchronized void forView(View view) {
        turnTo(view == null ? Views.of(PageCategory.CHANNELS) : view);
    }

    private static void turnTo(View view) {
        View from = current != null ? current : last;
        if (from != null && from != view && Views.all().contains(from)) {
            previous = from;
        }
        current = view;
        last = view;
    }

    public static synchronized void clear() {
        current = null;
    }

    public static synchronized View shownBefore(View leaving) {
        return previous != null && previous != leaving && Views.all().contains(previous)
                ? previous : Views.of(PageCategory.CHANNELS);
    }

    public static synchronized void forgetPrevious() {
        previous = null;
        last = null;
    }

    public static synchronized View current() {
        return current;
    }

    static synchronized void beginPinnedPass() {
        pinnedPass = true;
    }

    static synchronized void endPinnedPass() {
        pinnedPass = false;
    }

    static synchronized boolean inPinnedPass() {
        return pinnedPass;
    }

    public static synchronized void show(WindowPage tab) {
        if (tab == null || current == null || shows(tab)) {
            return;
        }
        Window window = WindowLayout.windowOf(tab);
        if (window != null) {
            turnTo(WindowLayout.viewOf(window));
        }
    }

    public static synchronized View handView(WindowPage tab) {
        return current != null ? current : Views.of(tab.category());
    }

    public static synchronized boolean isOn(View view) {
        return current != null && current == view;
    }

    public static synchronized boolean isFor(OtherPage shown) {
        return shown != null && isOn(Views.of(shown.category()));
    }

    public static synchronized boolean shows(WindowPage tab) {
        if (tab == null) {
            return false;
        }
        if (pinnedPass) {
            return WindowLayout.isOnHud(tab);
        }
        if (current == null || WindowLayout.isOnGui(tab)) {
            return true;
        }
        Window window = WindowLayout.windowOf(tab);
        return window != null && WindowLayout.viewOf(window) == current;
    }

    public static boolean isShown(WindowPage tab) {
        return tab != null && tab.isAvailable() && shows(tab);
    }
}
