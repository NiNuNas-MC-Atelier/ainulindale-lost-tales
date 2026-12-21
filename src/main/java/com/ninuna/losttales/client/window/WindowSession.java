package com.ninuna.losttales.client.window;

public final class WindowSession {
    private WindowSession() {}

    // Called on the client thread once the player has left the world.
    public static void clear() {
        WindowPages.closeGamePages();
        WindowPages.forgetContents();
        WindowOpening.clear();
        TabSelection.clear();
        WindowSearch.forgetAll();
        Borderless.leaveAll();
        SubWindowPlaces.forgetOpen();
        WindowView.clear();
        WindowView.forgetPrevious();
        WindowScreen.forgetPending();
        PinnedWindows.clear();
    }
}
