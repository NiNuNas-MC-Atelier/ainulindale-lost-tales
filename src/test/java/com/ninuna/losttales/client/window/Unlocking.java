package com.ninuna.losttales.client.window;

// A new player's windows open locked, and a locked window keeps its place, size and tabs. Nothing
// is written, and the layout's listener isn't told.
public final class Unlocking {
    private Unlocking() {}

    public static Window of(Window window) {
        window.setLocked(false);
        return window;
    }

    public static void all() {
        for (Window window : WindowLayout.windows()) {
            window.setLocked(false);
        }
    }
}
