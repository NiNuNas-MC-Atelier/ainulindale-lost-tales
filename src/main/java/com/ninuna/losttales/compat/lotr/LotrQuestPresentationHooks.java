package com.ninuna.losttales.compat.lotr;

import com.ninuna.losttales.config.LostTalesConfig;

// Asked by the coremod's patch of LOTR's quest tracker.
public final class LotrQuestPresentationHooks {
    private LotrQuestPresentationHooks() {}

    public static boolean shouldRenderNativeTracker() {
        return LostTalesConfig.showNativeLotrQuestTracker;
    }
}
