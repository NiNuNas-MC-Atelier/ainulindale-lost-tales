package com.ninuna.losttales.client.gui.animation;

import com.ninuna.losttales.client.motion.Motion;
import com.ninuna.losttales.client.motion.MotionBeat;
import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.Motions;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.opengl.GL11;

public final class LostTalesControlBarAnimation {
    private static Object currentScreen;
    private static long startedNanos;

    private LostTalesControlBarAnimation() {}

    public static void onScreenOpened(Object screen) {
        currentScreen = screen;
        startedNanos = System.nanoTime();
    }

    public static void pop() {
        GL11.glPopMatrix();
    }

    public static boolean entersOnItsOwn() {
        MotionBeat beat = Motions.get(MotionIds.SCREEN_CONTROL_BAR)
                .beat(Motion.ON);
        return beat != null && beat.durationMillis() > 0;
    }

    public static void pushFixed(Object screen) {
        GL11.glPushMatrix();
        LostTalesGuiOrigin.load();
        place(screen);
    }

    public static void place(Object screen) {
        if (ridesContent(screen)) {
            GuiScreen gui = (GuiScreen)screen;
            LostTalesGuiAnimations.applyContentTransform(gui, gui.width,
                    gui.height);
            return;
        }
        GL11.glTranslatef(0.0F, offsetY(screen), 0.0F);
    }

    public static float shiftY(Object screen) {
        if (ridesContent(screen)) {
            return LostTalesGuiAnimations.sample((GuiScreen)screen)
                    .getTranslationY();
        }
        return offsetY(screen);
    }

    private static boolean ridesContent(Object screen) {
        return !entersOnItsOwn() && screen instanceof GuiScreen
                && LostTalesGuiAnimations.isContentTransformActive(
                        (GuiScreen)screen);
    }

    public static float offsetY(Object screen) {
        if (screen != null && screen != currentScreen) {
            onScreenOpened(screen);
        }
        long duration = Motions.travelNanos(MotionIds.SCREEN_CONTROL_BAR);
        if (duration <= 0L || screen == null || screen != currentScreen) {
            return 0.0F;
        }
        long delay = Motions.scaledNanos(Math.round(Motions.param(
                MotionIds.SCREEN_CONTROL_BAR, "delay", 0.0F)));
        float progress = LostTalesGuiEasing.clamp(
                (System.nanoTime() - startedNanos - delay) / (float)duration);
        return offsetForProgress(progress);
    }

    static float offsetForProgress(float progress) {
        return Motions.param(MotionIds.SCREEN_CONTROL_BAR, "travel", 24.0F)
                * (1.0F - Motions.curve(MotionIds.SCREEN_CONTROL_BAR)
                        .apply(progress));
    }
}
