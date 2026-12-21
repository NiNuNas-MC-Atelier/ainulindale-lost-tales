package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesUiFramedButton;
import com.ninuna.losttales.gui.style.LostTalesUiWindowFrame;
import com.ninuna.losttales.gui.hud.HudPlacementLayout;
import net.minecraft.util.MathHelper;
import com.ninuna.losttales.client.gui.LostTalesGuiPointer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiNewChat;

public final class WindowPlacement {
    // The strips don't follow the vanilla chat scale, like vanilla's own input line. That's on
    // purpose.
    public static final int BAR_STRIP_HEIGHT = 1 + 2
            + LostTalesUiFramedButton.HEIGHT + 2;
    public static final int FRAME_WIDTH = LostTalesUiWindowFrame.WIDTH;
    public static final int EDGE_MARGIN = HudPlacementLayout.SCREEN_MARGIN
            + FRAME_WIDTH;
    public static final int WINDOW_GAP = HudPlacementLayout.SCREEN_MARGIN
            + 2 * FRAME_WIDTH;
    public static final double HOLD_SHARE = 0.05D;
    public static final int MIN_HOLD = 8;
    public static final int TOOL_STRIP_HEIGHT = 17;
    public static final int HISTORY_TOP_MARGIN = 2;
    public static final double TEXT_WIDTH_SHARE = 0.95D;
    public static final double DEFAULT_SHARE = 2.0D / 3.0D;

    private WindowPlacement() {}

    public static final class Box {
        public final double x;
        public final double y;
        public final int width;
        public final double height;
        public final int barHeight;
        public final double room;

        Box(double x, double y, int width, double height, int barHeight) {
            this(x, y, width, height, barHeight, 0.0D);
        }

        public Box(double x, double y, int width, double height, int barHeight,
            double room) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.barHeight = barHeight;
            this.room = room;
        }

        public double baseline() {
            return this.y + this.height - this.barHeight;
        }

        public double right() {
            return this.x + this.width;
        }

        public double bottom() {
            return this.y + this.height;
        }

        public double barTop() {
            return baseline() + this.barHeight - BAR_STRIP_HEIGHT;
        }
    }

    public static final class Anchor {
        public final double x;
        public final double baseline;

        Anchor(double x, double baseline) {
            this.x = x;
            this.baseline = baseline;
        }
    }

    private static volatile boolean ownLineWidths = true;

    public static void setOwnLineWidths(boolean allowed) {
        ownLineWidths = allowed;
    }

    public static int chatWidth(Minecraft minecraft) {
        GuiNewChat chat = chat(minecraft);
        return chat == null ? 220 : chat.func_146228_f();
    }

    public static int chatWidth(Window window, Minecraft minecraft) {
        if (window != null && ownLineWidths) {
            return Math.max(1, chatWidthForBox(windowWidth(window, minecraft),
                    minecraft));
        }
        return chatWidth(minecraft);
    }

    public static boolean atDefaultPlace(Window window) {
        return window != null && window.getOwnWidth() <= 0
                && !(window.getOwnHeight() > 0.0D);
    }

    static int defaultWidth(Minecraft minecraft) {
        int screenWidth = scaledScreenWidth(minecraft);
        if (screenWidth <= 0) {
            return windowWidth(minecraft);
        }
        return Math.max(1, Math.min((int)Math.round(
                screenWidth * DEFAULT_SHARE), screenWidth - 2 * EDGE_MARGIN));
    }

    static double defaultHeight(Minecraft minecraft) {
        int screenHeight = scaledScreenHeight(minecraft);
        if (screenHeight <= 0) {
            GuiNewChat chat = chat(minecraft);
            double lines = chat == null ? 20.0D : gameChatLines(chat);
            return heightForRoom(lines * WindowStyle.LINE_HEIGHT, minecraft);
        }
        return Math.max(minHeight(minecraft), Math.min(
                (double)Math.round(screenHeight * DEFAULT_SHARE),
                screenHeight - 2.0D * EDGE_MARGIN));
    }

    static void adoptOwnPlace(Window window, Minecraft minecraft,
                              int screenWidth, int screenHeight) {
        if (!atDefaultPlace(window)) {
            return;
        }
        Box box = restingBounds(window, minecraft, screenWidth, screenHeight);
        WindowLayout.setWindowWidth(window.getId(), box.width, false);
        WindowLayout.setWindowHeight(window.getId(), box.height, false);
        WindowLayout.setPosition(window.getId(),
                windowPercentX(window, box.x, minecraft, screenWidth),
                windowPercentY(window, box.baseline(), minecraft,
                        screenHeight), false);
    }

    public static int scaledScreenWidth(Minecraft minecraft) {
        try {
            return new net.minecraft.client.gui.ScaledResolution(minecraft,
                    minecraft.displayWidth, minecraft.displayHeight)
                    .getScaledWidth();
        } catch (RuntimeException unavailable) {
            return 0;
        }
    }

    public static int scaledScreenHeight(Minecraft minecraft) {
        try {
            return new net.minecraft.client.gui.ScaledResolution(minecraft,
                    minecraft.displayWidth, minecraft.displayHeight)
                    .getScaledHeight();
        } catch (RuntimeException unavailable) {
            return 0;
        }
    }

    public static int windowWidth(Minecraft minecraft) {
        GuiNewChat chat = chat(minecraft);
        return chat == null ? 160 : gameChatBoxWidth(chat);
    }

    public static int windowWidth(Window window, Minecraft minecraft) {
        int own = window == null ? 0 : window.getOwnWidth();
        if (own <= 0) {
            return defaultWidth(minecraft);
        }
        int screenWidth = scaledScreenWidth(minecraft);
        return screenWidth <= 0 ? own
                : Math.max(1, Math.min(own, screenWidth - 2 * EDGE_MARGIN));
    }

    public static int wrapWidth(int chatWidth, float chatScale) {
        float scale = chatScale <= 0.0F ? 1.0F : chatScale;
        return Math.max(1, MathHelper.floor_float(
                (float)(chatWidth * TEXT_WIDTH_SHARE) / scale));
    }

    public static double lineStride(Minecraft minecraft) {
        GuiNewChat chat = chat(minecraft);
        float scale = chat == null ? 1.0F : chat.func_146244_h();
        return Math.max(1.0D,
                WindowStyle.LINE_HEIGHT * (double)scale);
    }

    public static int lineHeight(Minecraft minecraft) {
        return Math.max(1, (int)Math.round(lineStride(minecraft)));
    }

    public static int rowHeight(Minecraft minecraft) {
        return TabRow.ROW_HEIGHT + TOOL_STRIP_HEIGHT;
    }

    public static int barHeight(Minecraft minecraft) {
        return lineHeight(minecraft) + BAR_STRIP_HEIGHT;
    }

    public static int minHeight(Minecraft minecraft) {
        return rowHeight(minecraft) + HISTORY_TOP_MARGIN
                + lineHeight(minecraft) + barHeight(minecraft);
    }

    public static double currentHeight(Window window, Minecraft minecraft) {
        double own = window == null ? 0.0D : window.getOwnHeight();
        return own > 0.0D ? Math.max(minHeight(minecraft), own)
                : defaultHeight(minecraft);
    }

    public static double roomForHeight(double height, Minecraft minecraft) {
        return Math.max(1.0D, height - rowHeight(minecraft)
                - HISTORY_TOP_MARGIN - barHeight(minecraft));
    }

    public static double roomForLines(double lines, Minecraft minecraft) {
        return Math.max(1.0D, Math.max(1.0D, lines) * lineStride(minecraft));
    }

    public static double heightForRoom(double room, Minecraft minecraft) {
        return rowHeight(minecraft) + HISTORY_TOP_MARGIN
                + Math.max(1.0D, room) + barHeight(minecraft);
    }



    public static Box windowBounds(Window window, Minecraft minecraft,
                                   int screenWidth, int screenHeight) {
        return withFill(window, restingBounds(window, minecraft,
                screenWidth, screenHeight), minecraft, screenWidth,
                screenHeight);
    }

    public static Box restingBounds(Window window, Minecraft minecraft,
                                    int screenWidth, int screenHeight) {
        int width = windowWidth(window, minecraft);
        double maxHeight = Math.max(minHeight(minecraft),
                screenHeight - 2.0D * EDGE_MARGIN);
        double height = Math.min(maxHeight, currentHeight(window, minecraft));
        double room = roomForHeight(height, minecraft);
        int barHeight = barHeight(minecraft);
        if (atDefaultPlace(window)) {
            return new Box(Math.floor((screenWidth - width) / 2.0D),
                    Math.floor((screenHeight - height) / 2.0D), width, height,
                    barHeight, room);
        }
        double baseline = holdBaseline(baselineFor(window.getOffsetY(),
                height, minecraft, screenHeight), height, barHeight,
                screenHeight);
        return new Box(holdOnScreen(position(window.getOffsetX(),
                screenWidth, width, EDGE_MARGIN), width, screenWidth),
                baseline - (height - barHeight), width, height, barHeight,
                room);
    }


    static Box withFill(Window window, Box resting, Minecraft minecraft,
                        int screenWidth, int screenHeight) {
        WindowFrame frame = WindowFrame.find(window.getId());
        if (frame == null || !frame.hasSeenFill()) {
            return boundsFor(window, Borderless.fillOf(window), resting,
                    minecraft, screenWidth, screenHeight);
        }
        WindowPlacement.Box from = frame.fillLegFrom();
        Window.ScreenFill to = frame.fillLegTo();
        double share = frame.fillShare();
        if (from == null && to == Window.ScreenFill.NONE) {
            return resting;
        }
        Box start = from == null ? resting : from;
        Box end = boundsFor(window, to, resting, minecraft, screenWidth,
                screenHeight);
        if (share >= 1.0D) {
            return end;
        }
        int width = (int)Math.round(boxWidthForChatWidth(drawnChatWidth(
                window, minecraft, screenWidth), minecraft));
        return between(start, end, width, share, minecraft);
    }

    static Box between(Box from, Box to, int width, double share,
                       Minecraft minecraft) {
        double room = from.room + (to.room - from.room) * share;
        double height = heightForRoom(room, minecraft);
        double baseline = from.baseline()
                + (to.baseline() - from.baseline()) * share;
        return new Box(from.x + (to.x - from.x) * share,
                baseline - (height - from.barHeight), width, height,
                from.barHeight, room);
    }

    public static Window.ScreenFill columnFill(double left, double right,
                                            int screenWidth) {
        if (screenWidth <= 0) {
            return Window.ScreenFill.NONE;
        }
        return Window.ScreenFill.free((left - EDGE_MARGIN) / screenWidth,
                0.0D, (right + EDGE_MARGIN) / screenWidth, 1.0D);
    }

    private static Box boundsFor(Window window, Window.ScreenFill fill,
                                 Box resting, Minecraft minecraft,
                                 int screenWidth, int screenHeight) {
        if (fill == Window.ScreenFill.NONE) {
            return resting;
        }
        return fill == Window.ScreenFill.CONTENT
                ? contentBounds(window, resting, minecraft, screenWidth,
                        screenHeight)
                : fillBounds(fill, minecraft, screenWidth, screenHeight);
    }

    static Box contentBounds(Window window, Box resting, Minecraft minecraft,
                             int screenWidth, int screenHeight) {
        Box shown = shownBox(window, resting, minecraft, screenWidth,
                screenHeight);
        double room = Math.max(1.0D, shown.height - HISTORY_TOP_MARGIN
                - lineHeight(minecraft));
        return new Box(shown.x, shown.y - rowHeight(minecraft), shown.width,
                heightForRoom(room, minecraft), barHeight(minecraft), room);
    }

    static Box shownBox(Window window, Box resting, Minecraft minecraft,
                        int screenWidth, int screenHeight) {
        return window.getFill() == Window.ScreenFill.NONE ? resting
                : fillBounds(window.getFill(), minecraft, screenWidth,
                        screenHeight);
    }

    public static Box filledBox(Window window, Minecraft minecraft,
                                int screenWidth, int screenHeight) {
        WindowFrame frame = WindowFrame.find(window.getId());
        if (frame == null || frame.contentShare() <= 0.0F) {
            return null;
        }
        return shownBox(window, restingBounds(window, minecraft,
                screenWidth, screenHeight), minecraft, screenWidth,
                screenHeight);
    }

    static Box fillBounds(Window.ScreenFill fill, Minecraft minecraft,
                          int screenWidth, int screenHeight) {
        int margin = EDGE_MARGIN;
        int barHeight = barHeight(minecraft);
        int width = (int)Math.round(boxWidthForChatWidth(
                fillChatWidth(fill, minecraft, screenWidth), minecraft));
        double room = Math.max(1.0D, fill.height(screenHeight)
                - 2.0D * margin - rowHeight(minecraft) - HISTORY_TOP_MARGIN
                - barHeight);
        return new Box(fill.left(screenWidth) + margin,
                fill.top(screenHeight) + margin, width,
                heightForRoom(room, minecraft), barHeight, room);
    }

    static int fillChatWidth(Window.ScreenFill fill, Minecraft minecraft,
                             int screenWidth) {
        return Math.max(WindowLayout.MIN_WINDOW_SIZE, chatWidthForBox(
                fill.width(screenWidth) - 2 * EDGE_MARGIN,
                minecraft));
    }

    public static int drawnChatWidth(Window window, Minecraft minecraft,
                                     int screenWidth) {
        int own = chatWidth(window, minecraft);
        WindowFrame frame = WindowFrame.find(window.getId());
        if (frame == null || !frame.hasSeenFill()) {
            return chatWidthFor(window, Borderless.fillOf(window), own,
                    minecraft, screenWidth);
        }
        WindowPlacement.Box from = frame.fillLegFrom();
        Window.ScreenFill to = frame.fillLegTo();
        int start = from == null ? own
                : chatWidthForBox(from.width, minecraft);
        int end = chatWidthFor(window, to, own, minecraft, screenWidth);
        return (int)Math.round(start + (end - start) * frame.fillShare());
    }

    private static int chatWidthFor(Window window, Window.ScreenFill fill,
                                    int own, Minecraft minecraft,
                                    int screenWidth) {
        Window.ScreenFill laid = fill == Window.ScreenFill.CONTENT
                ? window.getFill() : fill;
        return laid == Window.ScreenFill.NONE ? own
                : fillChatWidth(laid, minecraft, screenWidth);
    }

    static double holdBaseline(double baseline, double height, int barHeight,
                               int screenHeight) {
        double minBaseline = EDGE_MARGIN + height - barHeight;
        double maxBaseline = Math.max(minBaseline,
                screenHeight - hold(height) + height - barHeight);
        return Math.max(minBaseline, Math.min(maxBaseline, baseline));
    }

    static double holdOnScreen(double x, int width, int screenWidth) {
        double hold = hold(width);
        double minX = Math.min(EDGE_MARGIN, hold - width);
        double maxX = Math.max(EDGE_MARGIN, screenWidth - hold);
        return Math.max(minX, Math.min(maxX, x));
    }

    static double hold(double size) {
        return Math.min(Math.max(0.0D, size),
                Math.max(MIN_HOLD, size * HOLD_SHARE));
    }

    public static double windowPercentX(Window window, double x,
                                        Minecraft minecraft,
                                        int screenWidth) {
        return percent(x, screenWidth, windowWidth(window, minecraft),
                EDGE_MARGIN);
    }

    public static double baselineFor(double percent, double height,
                                     Minecraft minecraft, int screenHeight) {
        int minHeight = minHeight(minecraft);
        double bounded = Math.max(0.0D,
                WindowLayout.clampWindowPercent(percent));
        double above = minHeight - barHeight(minecraft);
        if (bounded > 100.0D) {
            return position(100.0D, screenHeight, minHeight, EDGE_MARGIN)
                    + above + Math.max(0.0D, height)
                    * (bounded - 100.0D) / 100.0D;
        }
        return position(bounded, screenHeight, minHeight, EDGE_MARGIN)
                + above;
    }

    public static double windowPercentY(double baseline, double height,
                                        Minecraft minecraft,
                                        int screenHeight) {
        double lowest = baselineFor(100.0D, height, minecraft, screenHeight);
        if (baseline > lowest && height > 0.0D) {
            return WindowLayout.clampWindowPercent(
                    100.0D + (baseline - lowest) * 100.0D / height);
        }
        int minHeight = minHeight(minecraft);
        return Math.max(0.0D, percent(baseline
                - (minHeight - barHeight(minecraft)), screenHeight,
                minHeight, EDGE_MARGIN));
    }

    public static double windowPercentY(Window window, double baseline,
                                        Minecraft minecraft,
                                        int screenHeight) {
        return windowPercentY(baseline, window == null
                ? minHeight(minecraft) : currentHeight(window, minecraft),
                minecraft, screenHeight);
    }

    public static double baselineForRowTop(Window window,
                                           Minecraft minecraft,
                                           double rowTop) {
        double height = window == null ? minHeight(minecraft)
                : currentHeight(window, minecraft);
        return rowTop + height - barHeight(minecraft);
    }

    public static Anchor constrainWindow(Window window,
                                         Minecraft minecraft,
                                         double x, double baseline,
                                         int screenWidth, int screenHeight) {
        int width = windowWidth(window, minecraft);
        double height = window == null ? minHeight(minecraft)
                : currentHeight(window, minecraft);
        return new Anchor(holdOnScreen(x, width, screenWidth),
                holdBaseline(baseline, height, barHeight(minecraft),
                        screenHeight));
    }

    public static int chatWidthForBox(double boxWidth, Minecraft minecraft) {
        GuiNewChat chat = chat(minecraft);
        float scale = chat == null ? 1.0F : chat.func_146244_h();
        return (int)Math.round(boxWidth - 2.0D - 4.0D * scale);
    }

    public static double boxWidthForChatWidth(int chatWidth,
                                              Minecraft minecraft) {
        GuiNewChat chat = chat(minecraft);
        float scale = chat == null ? 1.0F : chat.func_146244_h();
        return 2.0D + (Math.ceil(chatWidth / (double)scale) + 4.0D) * scale;
    }

    public static final int MIN_BOX_WIDTH = 166;

    public static double minBoxWidth(Minecraft minecraft,
                                     Window window) {
        return Math.max(MIN_BOX_WIDTH,
                TabRow.boxWidthForNarrowestRow(minecraft, window));
    }

    public static double preciseMouseX(Minecraft minecraft, int screenWidth) {
        return LostTalesGuiPointer.x(minecraft, screenWidth);
    }

    public static double preciseMouseY(Minecraft minecraft, int screenHeight) {
        return LostTalesGuiPointer.y(minecraft, screenHeight);
    }

    public static double position(double percent, int screenSize,
                                  int elementSize) {
        return position(percent, screenSize, elementSize,
                HudPlacementLayout.SCREEN_MARGIN);
    }

    static double position(double percent, int screenSize, int elementSize,
                           int margin) {
        double travel = Math.max(0, screenSize - elementSize - margin * 2);
        double bounded = WindowLayout.clampWindowPercent(percent);
        if (bounded < 0.0D) {
            return margin + elementSize * bounded / 100.0D;
        }
        if (bounded > 100.0D) {
            return margin + travel + elementSize * (bounded - 100.0D) / 100.0D;
        }
        return margin + travel * bounded / 100.0D;
    }

    public static double percent(double position, int screenSize,
                                 int elementSize) {
        return percent(position, screenSize, elementSize,
                HudPlacementLayout.SCREEN_MARGIN);
    }

    static double percent(double position, int screenSize, int elementSize,
                          int margin) {
        double travel = Math.max(0, screenSize - elementSize - margin * 2);
        double offset = position - margin;
        if (elementSize <= 0) {
            return 0.0D;
        }
        if (offset < 0.0D) {
            return WindowLayout.clampWindowPercent(
                    offset * 100.0D / elementSize);
        }
        if (offset > travel) {
            return WindowLayout.clampWindowPercent(
                    100.0D + (offset - travel) * 100.0D / elementSize);
        }
        return travel <= 0.0D ? 0.0D
                : WindowLayout.clampWindowPercent(offset * 100.0D / travel);
    }

    public static int gameChatBoxWidth(GuiNewChat chat) {
        if (chat == null) {
            return 0;
        }
        float scale = chat.func_146244_h();
        int unscaledWidth = MathHelper.ceiling_float_int(
                chat.func_146228_f() / scale);
        return Math.round(2.0F + (unscaledWidth + 4) * scale);
    }

    // Vanilla counts the chat height in its own 9px lines.
    public static int gameChatLines(GuiNewChat chat) {
        return Math.max(1, chat.func_146232_i() * 9 / WindowStyle.LINE_HEIGHT);
    }

    public static GuiNewChat chat(Minecraft minecraft) {
        return minecraft == null || minecraft.ingameGUI == null
                ? null : minecraft.ingameGUI.getChatGUI();
    }
}
