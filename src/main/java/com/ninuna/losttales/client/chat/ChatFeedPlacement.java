package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.gui.LostTalesHudFade;
import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.client.window.WindowPlacement;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.gui.hud.HudPlacementLayout;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.GuiIngameForge;

public final class ChatFeedPlacement {
    private static final double HEIGHT_SHARE = 1.0D / 2.0D;
    static final int HUD_GAP = 3;
    // Matches Forge's HUD row offsets.
    private static final int FIRST_ROW_RISE = 39;
    private static final int ROW_STEP = 10;
    private static final int EXPERIENCE_RISE = 29;
    private static final int HOTBAR_RISE = 22;
    private static int hudRise = FIRST_ROW_RISE;
    private static double shownRise = Double.NaN;
    private static long riseNanos;

    private ChatFeedPlacement() {}

    // Read from Forge's HUD heights, which other mods add to as well.
    public static void noteHud(Minecraft minecraft) {
        if (minecraft == null || minecraft.playerController == null
                || !LostTalesHudFade.isWhole()) {
            return;
        }
        hudRise = hudRise(Math.max(GuiIngameForge.left_height,
                GuiIngameForge.right_height),
                minecraft.playerController.shouldDrawHUD(),
                minecraft.playerController.gameIsSurvivalOrAdventure());
    }

    static int hudRise(int stacked, boolean statusRows, boolean experience) {
        if (statusRows && stacked > FIRST_ROW_RISE) {
            return stacked - ROW_STEP;
        }
        return experience ? EXPERIENCE_RISE : HOTBAR_RISE;
    }

    public static void reset() {
        hudRise = FIRST_ROW_RISE;
        shownRise = Double.NaN;
    }

    static double defaultBaseline(int screenHeight) {
        long now = System.nanoTime();
        if (Double.isNaN(shownRise)) {
            shownRise = hudRise;
        } else {
            double elapsed = Math.min(0.25D,
                    Math.max(0.0D, (now - riseNanos) / 1.0E9D));
            shownRise = Motions.followTravel(MotionIds.HUD_FEED_RISE,
                    shownRise, hudRise, elapsed);
            if (Math.abs(shownRise - hudRise) < 0.01D) {
                shownRise = hudRise;
            }
        }
        riseNanos = now;
        return screenHeight - shownRise - HUD_GAP;
    }

    public static int lineCapacity(Minecraft minecraft) {
        int wanted = Math.max(1, LostTalesConfig.chatFeedLines);
        int screenHeight = WindowPlacement.scaledScreenHeight(minecraft);
        if (screenHeight <= 0) {
            return wanted;
        }
        return Math.max(1, Math.min(wanted, (int)(screenHeight * HEIGHT_SHARE
                / WindowPlacement.lineStride(minecraft))));
    }

    public static double height(Minecraft minecraft) {
        ChatFrame frame = ChatFrame.feed();
        double lines = 1.0D;
        if (frame.lines != null) {
            lines = Math.max(1.0D, Math.min(lineCapacity(minecraft),
                    frame.contentLines()));
        }
        return WindowPlacement.roomForLines(lines, minecraft);
    }

    public static int width(Minecraft minecraft, int screenWidth) {
        int margin = HudPlacementLayout.SCREEN_MARGIN;
        return Math.max(1, Math.min(LostTalesConfig.chatFeedWidth,
                screenWidth - 2 * margin));
    }

    public static int chatWidth(Minecraft minecraft) {
        return Math.max(1, WindowPlacement.chatWidthForBox(
                width(minecraft, WindowPlacement.scaledScreenWidth(minecraft)),
                minecraft));
    }

    public static WindowPlacement.Box bounds(Minecraft minecraft,
                                             int screenWidth,
                                             int screenHeight) {
        int width = width(minecraft, screenWidth);
        double height = height(minecraft);
        double baseline = ChatLayout.isFeedPlaced()
                ? baselineFor(ChatLayout.feedOffsetY(), minecraft, screenHeight)
                : defaultBaseline(screenHeight);
        double left = ChatLayout.isFeedPlaced()
                ? WindowPlacement.position(ChatLayout.feedOffsetX(),
                        screenWidth, width)
                : Math.floor((screenWidth - width) / 2.0D);
        return new WindowPlacement.Box(left,
                keepOnScreen(baseline, height, screenHeight) - height,
                width, height, 0, height);
    }

    public static double baselineFor(double percent, Minecraft minecraft,
                                     int screenHeight) {
        int minHeight = WindowPlacement.lineHeight(minecraft);
        return WindowPlacement.position(percent, screenHeight, minHeight)
                + minHeight;
    }

    public static double percentX(double x, Minecraft minecraft,
                                  int screenWidth) {
        return WindowPlacement.percent(x, screenWidth,
                width(minecraft, screenWidth));
    }

    public static double percentY(double baseline, Minecraft minecraft,
                                  int screenHeight) {
        int minHeight = WindowPlacement.lineHeight(minecraft);
        return WindowPlacement.percent(baseline - minHeight, screenHeight,
                minHeight);
    }

    static double keepOnScreen(double baseline, double height,
                               int screenHeight) {
        int margin = HudPlacementLayout.SCREEN_MARGIN;
        double minBaseline = margin + height;
        double maxBaseline = Math.max(minBaseline, screenHeight - margin);
        return Math.max(minBaseline, Math.min(maxBaseline, baseline));
    }

    public static int fadeTicks() {
        return Math.max(2, LostTalesConfig.chatFeedSeconds) * 20;
    }

    public static final int MOST_TICKS = 60 * 20;
}
