package com.ninuna.losttales.gui.hud.quest;

import com.ninuna.losttales.config.LostTalesConfig;

public final class QuestHudSwitches {
    public final boolean tracker;
    public final boolean banners;
    public final boolean worldLabels;

    private QuestHudSwitches(boolean tracker, boolean banners,
                             boolean worldLabels) {
        this.tracker = tracker;
        this.banners = banners;
        this.worldLabels = worldLabels;
    }

    static QuestHudSwitches of(boolean hud, boolean tracker, boolean banners,
                               boolean worldLabels) {
        return new QuestHudSwitches(hud && tracker, hud && banners,
                hud && worldLabels);
    }

    public static QuestHudSwitches current() {
        return of(LostTalesConfig.showLostTalesHud,
                LostTalesConfig.showQuestTracker,
                LostTalesConfig.showQuestBanners,
                LostTalesConfig.showWorldLabels);
    }
}
