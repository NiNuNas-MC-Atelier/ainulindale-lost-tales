package com.ninuna.losttales.client.mapmarker;

import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.client.window.OptionGlyph;
import com.ninuna.losttales.client.window.TabRow;
import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.client.window.WordButton;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiButton;
import com.ninuna.losttales.gui.style.LostTalesUiButtonMotion;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiFramedButton;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;

@SideOnly(Side.CLIENT)
final class LostTalesMapChoicePrompt {
    private static final int SCREEN_SHADE =
            LostTalesColors.withAlpha(LostTalesColors.PLUM_BLACK, 0x66);
    private static final int MAX_WIDTH = 240;
    private static final int SCREEN_MARGIN = 8;
    private static final int FRAME = WindowStyle.POPUP_FRAME;
    private static final int PADDING_X = MenuWindow.PADDING_X;
    private static final int PADDING_Y = MenuWindow.PADDING_Y;
    private static final int NOTE_LINE = MenuWindow.NOTE_LINE;
    private static final int NOTE_PADDING = MenuWindow.NOTE_PADDING;
    private static final int NOTE_HEIGHT = NOTE_PADDING * 2 + NOTE_LINE * 2;
    private static final int POPUP_HEIGHT = FRAME * 2 + PADDING_Y * 2
            + NOTE_HEIGHT + LostTalesUiFramedButton.HEIGHT;
    private static final int ANCHOR_CLEARANCE = 26;
    private static final int ANCHOR_SCREEN_MARGIN = 14;
    // The step arrows sit outside the popup, so a player never reaches for one and hits Yes.
    private static final int STEP_ARROW_SIZE = TabRow.END_CONTROL_SIZE;
    private static final int STEP_ARROW_GAP = WindowStyle.EDGE_GAP;
    private static final OptionGlyph PREVIOUS_GLYPH = OptionGlyph.pattern(
            "..#", ".##", "###", ".##", "..#");
    private static final OptionGlyph NEXT_GLYPH = OptionGlyph.pattern(
            "#..", "##.", "###", "##.", "#..");

    private LostTalesMapChoicePrompt() {}

    static float focusAnchorY(int screenWidth, int screenHeight) {
        Layout layout = calculateLayout(screenWidth, screenHeight);
        float above = layout.y - ANCHOR_CLEARANCE;
        if (above >= ANCHOR_SCREEN_MARGIN) {
            return above;
        }
        float below = layout.y + layout.height + ANCHOR_CLEARANCE;
        float floor = Math.max(0, screenHeight - ANCHOR_SCREEN_MARGIN);
        return below <= floor ? below
                : Math.max(0.0F, Math.min(floor, above));
    }

    static void renderShadeFixed(
            int screenWidth, int screenHeight, int[] litArea) {
        LostTalesMapPopupAnimation.pushFixed();
        try {
            drawShade(screenWidth, screenHeight, litArea);
        } finally {
            LostTalesMapPopupAnimation.pop();
        }
    }

    static void renderPanelContents(
            FontRenderer font, Layout layout,
            String title, String subtitle) {
        WindowStyle.drawPopup(layout.x, layout.y, layout.x + layout.width,
                layout.y + layout.height, 1.0F);
        int left = layout.x + FRAME + PADDING_X;
        int room = Math.max(0, layout.width - (FRAME + PADDING_X) * 2);
        int lineTop = layout.y + FRAME + PADDING_Y + NOTE_PADDING
                + LostTalesUiInk.centredStart(NOTE_LINE,
                        LostTalesUiInk.CAP_HEIGHT);
        LostTalesUiCutName.drawText(font, title == null ? "" : title, left,
                lineTop, room, LostTalesUiInk.IVORY, 255);
        if (subtitle != null && subtitle.length() > 0) {
            LostTalesUiCutName.drawText(font, subtitle, left,
                    lineTop + NOTE_LINE, room, WindowStyle.asideRgb(), 255);
        }
    }

    private static void drawShade(
            int screenWidth, int screenHeight, int[] litArea) {
        if (litArea == null || litArea.length < 4
                || litArea[2] <= 0 || litArea[3] <= 0) {
            Gui.drawRect(0, 0, screenWidth, screenHeight, SCREEN_SHADE);
            return;
        }
        int left = Math.max(0, Math.min(screenWidth, litArea[0]));
        int top = Math.max(0, Math.min(screenHeight, litArea[1]));
        int right = Math.max(left,
                Math.min(screenWidth, litArea[0] + litArea[2]));
        int bottom = Math.max(top,
                Math.min(screenHeight, litArea[1] + litArea[3]));
        Gui.drawRect(0, 0, screenWidth, top, SCREEN_SHADE);
        Gui.drawRect(0, bottom, screenWidth, screenHeight, SCREEN_SHADE);
        Gui.drawRect(0, top, left, bottom, SCREEN_SHADE);
        Gui.drawRect(right, top, screenWidth, bottom, SCREEN_SHADE);
    }

    static void drawButton(
            FontRenderer font, Bounds bounds, String label,
            boolean hovered, boolean enabled, boolean ending,
            LostTalesUiButtonMotion motion) {
        if (bounds.width <= 0 || bounds.height <= 0) {
            return;
        }
        WordButton.draw(font, new LostTalesUiHitBox(bounds.x, bounds.y,
                        bounds.width, bounds.height), label == null ? "" : label,
                ending, enabled, hovered, motion, 255, popupSurfaceAlpha());
    }

    static int popupSurfaceAlpha() {
        return WindowStyle.insetArgb(
                WindowStyle.opacity(Minecraft.getMinecraft())) >>> 24;
    }

    static Layout calculateLayout(int screenWidth, int screenHeight) {
        int width = Math.min(MAX_WIDTH,
                Math.max(0, screenWidth - SCREEN_MARGIN * 2));
        int height = Math.min(POPUP_HEIGHT,
                Math.max(0, screenHeight - SCREEN_MARGIN * 2));
        int x = Math.max(0, LostTalesUiInk.centredStart(screenWidth, width));
        int y = Math.max(0, LostTalesUiInk.centredStart(screenHeight,
                height));
        int contentLeft = x + FRAME + PADDING_X;
        int contentWidth = Math.max(0, width - (FRAME + PADDING_X) * 2);
        int buttonY = Math.max(y, y + height - FRAME - PADDING_Y
                - LostTalesUiFramedButton.HEIGHT);
        int buttonHeight = Math.max(0, Math.min(
                LostTalesUiFramedButton.HEIGHT, y + height - buttonY));
        int gap = WindowStyle.BUTTON_GAP;
        int slot = Math.max(0, (contentWidth - gap * 2) / 3);
        Bounds first = new Bounds(contentLeft, buttonY, slot, buttonHeight);
        Bounds second = new Bounds(first.x + slot + gap, buttonY, slot,
                buttonHeight);
        int thirdX = second.x + slot + gap;
        Bounds third = new Bounds(thirdX, buttonY,
                Math.max(0, contentLeft + contentWidth - thirdX),
                buttonHeight);
        int arrowY = y + LostTalesUiInk.centredStart(height, STEP_ARROW_SIZE);
        int previousX = x - STEP_ARROW_GAP - STEP_ARROW_SIZE;
        int nextX = x + width + STEP_ARROW_GAP;
        Bounds previous = previousX >= 0
                ? new Bounds(previousX, arrowY,
                        STEP_ARROW_SIZE, STEP_ARROW_SIZE)
                : Bounds.none();
        Bounds next = nextX + STEP_ARROW_SIZE <= screenWidth
                ? new Bounds(nextX, arrowY, STEP_ARROW_SIZE, STEP_ARROW_SIZE)
                : Bounds.none();
        return new Layout(x, y, width, height,
                first, second, third, previous, next);
    }

    static void drawStepArrow(
            Bounds bounds, boolean pointLeft, boolean hovered,
            LostTalesUiButtonMotion motion) {
        if (bounds.width <= 0 || bounds.height <= 0) {
            return;
        }
        motion.advance(System.nanoTime(), hovered);
        OptionGlyph glyph = pointLeft ? PREVIOUS_GLYPH : NEXT_GLYPH;
        int left = bounds.x + LostTalesUiInk.centredStart(bounds.width,
                glyph.width());
        int top = bounds.y + LostTalesUiInk.centredStart(bounds.height,
                glyph.height());
        LostTalesUiButton.beginPose(motion, left, top, glyph.width(),
                glyph.height());
        try {
            glyph.draw(left, top, motion.lit(), 255);
        } finally {
            LostTalesUiButton.endPose();
            LostTalesUiInk.beginContent();
        }
    }

    static final class Layout {
        final int x;
        final int y;
        final int width;
        final int height;
        final Bounds first;
        final Bounds second;
        final Bounds third;
        final Bounds previous;
        final Bounds next;

        private Layout(int x, int y, int width, int height,
                       Bounds first, Bounds second, Bounds third,
                       Bounds previous, Bounds next) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.first = first;
            this.second = second;
            this.third = third;
            this.previous = previous;
            this.next = next;
        }
    }

    static final class Bounds {
        final int x;
        final int y;
        final int width;
        final int height;

        Bounds(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = Math.max(0, width);
            this.height = Math.max(0, height);
        }

        static Bounds none() {
            return new Bounds(0, 0, 0, 0);
        }

        boolean contains(int pointX, int pointY) {
            return this.width > 0 && this.height > 0
                    && LostTalesUiHitBox.contains(pointX, pointY, this.x,
                            this.y, this.width, this.height);
        }
    }
}
