package com.ninuna.losttales.gui.hud.placement;

import com.ninuna.losttales.client.chat.ChatFeedPlacement;
import com.ninuna.losttales.client.chat.ChatLayout;
import com.ninuna.losttales.client.window.WindowPlacement;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.gui.hud.HudPlacementLayout;
import com.ninuna.losttales.gui.hud.LostTalesNotificationHud;
import com.ninuna.losttales.gui.hud.compass.LostTalesCompassHudRenderer;
import com.ninuna.losttales.gui.hud.fellowship.FellowshipHudLayout;
import com.ninuna.losttales.gui.hud.fellowship.LostTalesFellowshipHudRenderer;
import com.ninuna.losttales.gui.hud.loot.LostTalesQuickLootHudRenderer;
import com.ninuna.losttales.gui.hud.quest.LostTalesQuestTrackerRenderer;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.util.StatCollector;

public enum HudPanel {
    COMPASS("compass"),
    FELLOWSHIP("fellowship"),
    QUICK_LOOT("quick_loot"),
    QUEST_TRACKER("quest"),
    NOTIFICATIONS("notifications"),
    CHAT_FEED("");

    private final String element;

    HudPanel(String element) {
        this.element = element;
    }

    public String title() {
        return StatCollector.translateToLocal("gui.losttales.hud.panel."
                + name().toLowerCase(Locale.ROOT));
    }

    public double[] box(Minecraft minecraft, int screenWidth, int screenHeight) {
        if (this == CHAT_FEED) {
            WindowPlacement.Box box = ChatFeedPlacement.bounds(minecraft,
                    screenWidth, screenHeight);
            return new double[] {box.x, box.y, box.width, box.height};
        }
        HudPlacementLayout.Bounds bounds = HudPlacementLayout.calculate(
                screenWidth, screenHeight, width(), height(), offsetX(),
                offsetY());
        return new double[] {bounds.x, bounds.y, bounds.width, bounds.height};
    }

    public void moveTo(Minecraft minecraft, double x, double y,
                       int screenWidth, int screenHeight) {
        double[] box = box(minecraft, screenWidth, screenHeight);
        if (this == CHAT_FEED) {
            ChatLayout.setFeedPosition(
                    ChatFeedPlacement.percentX(x, minecraft, screenWidth),
                    ChatFeedPlacement.percentY(y + box[3], minecraft,
                            screenHeight), false);
            return;
        }
        LostTalesConfig.updateHudOffset(this.element,
                HudPlacementLayout.share(Math.round(x), screenWidth,
                        (int)Math.round(box[2])),
                HudPlacementLayout.share(Math.round(y), screenHeight,
                        (int)Math.round(box[3])));
    }

    public void persist() {
        if (this == CHAT_FEED) {
            ChatLayout.saveFeedPosition();
        } else {
            LostTalesConfig.save();
        }
    }

    public boolean hasDefaultPlace() {
        return this == CHAT_FEED
                || LostTalesConfig.defaultHudOffset(this.element) != null;
    }

    public boolean atDefaultPlace() {
        if (this == CHAT_FEED) {
            return !ChatLayout.isFeedPlaced();
        }
        double[] place = LostTalesConfig.defaultHudOffset(this.element);
        return place != null && offsetX() == place[0] && offsetY() == place[1];
    }

    public void putBack() {
        if (this == CHAT_FEED) {
            ChatLayout.resetFeedPlace();
            return;
        }
        double[] place = LostTalesConfig.defaultHudOffset(this.element);
        if (place != null) {
            LostTalesConfig.setHudOffset(this.element, place[0], place[1]);
        }
    }

    public double[] offsets() {
        if (this == CHAT_FEED) {
            return ChatLayout.isFeedPlaced() ? new double[] {
                    ChatLayout.feedOffsetX(), ChatLayout.feedOffsetY()} : null;
        }
        return new double[] {offsetX(), offsetY()};
    }

    private int width() {
        switch (this) {
            case COMPASS:
                return LostTalesCompassHudRenderer.getPlacementWidth();
            case FELLOWSHIP:
                return FellowshipHudLayout.PANEL_WIDTH;
            case QUICK_LOOT:
                return LostTalesQuickLootHudRenderer.getPlacementWidth();
            case QUEST_TRACKER:
                return LostTalesQuestTrackerRenderer.getTrackerPlacementWidth();
            default:
                return LostTalesNotificationHud.getPlacementWidth();
        }
    }

    private int height() {
        switch (this) {
            case COMPASS:
                return LostTalesCompassHudRenderer.getPlacementHeight();
            case FELLOWSHIP:
                return FellowshipHudLayout.height(
                        LostTalesFellowshipHudRenderer.boxRows());
            case QUICK_LOOT:
                return LostTalesQuickLootHudRenderer.getPlacementHeight();
            case QUEST_TRACKER:
                return LostTalesQuestTrackerRenderer.getTrackerPlacementHeight();
            default:
                return LostTalesNotificationHud.getPlacementHeight();
        }
    }

    private double offsetX() {
        switch (this) {
            case COMPASS:
                return LostTalesConfig.compassHudOffsetX;
            case FELLOWSHIP:
                return LostTalesConfig.fellowshipHudOffsetX;
            case QUICK_LOOT:
                return LostTalesConfig.quickLootHudOffsetX;
            case QUEST_TRACKER:
                return LostTalesConfig.questTrackerHudOffsetX;
            default:
                return LostTalesConfig.notificationHudOffsetX;
        }
    }

    private double offsetY() {
        switch (this) {
            case COMPASS:
                return LostTalesConfig.compassHudOffsetY;
            case FELLOWSHIP:
                return LostTalesConfig.fellowshipHudOffsetY;
            case QUICK_LOOT:
                return LostTalesConfig.quickLootHudOffsetY;
            case QUEST_TRACKER:
                return LostTalesConfig.questTrackerHudOffsetY;
            default:
                return LostTalesConfig.notificationHudOffsetY;
        }
    }

}
