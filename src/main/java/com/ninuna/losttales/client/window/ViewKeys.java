package com.ninuna.losttales.client.window;

final class ViewKeys {
    enum Act {
        PASS,
        SWAP,
        CLOSE
    }

    private ViewKeys() {}

    static Act act(boolean viewKey, boolean modified, boolean typedIn,
                   boolean types, boolean pageOwns, boolean onItsView) {
        if (!viewKey || modified || typedIn && types || pageOwns) {
            return Act.PASS;
        }
        return onItsView ? Act.CLOSE : Act.SWAP;
    }
}
