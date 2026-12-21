package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.gui.animation.LostTalesGuiAnimationSample;
import com.ninuna.losttales.client.gui.animation.LostTalesGuiAnimationState;
import com.ninuna.losttales.client.gui.animation.LostTalesGuiEasing;
import com.ninuna.losttales.client.motion.Motion;
import com.ninuna.losttales.client.motion.MotionBeat;
import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.Motions;

public final class WindowOpening {
    private static long openedNanos;
    private static final LostTalesGuiAnimationState STATE =
            new LostTalesGuiAnimationState();

    private WindowOpening() {}

    public static synchronized void start() {
        openedNanos = System.nanoTime();
        STATE.restart();
    }

    public static synchronized LostTalesGuiAnimationSample sample() {
        if (!Motions.enabled() || openedNanos <= 0L) {
            return LostTalesGuiAnimationSample.SETTLED;
        }
        return STATE.sample(System.nanoTime());
    }

    public static boolean barsEnterOnTheirOwn() {
        MotionBeat beat = Motions.get(MotionIds.WINDOW_BAR_APPEAR)
                .beat(Motion.ON);
        return beat != null && beat.durationMillis() > 0;
    }

    public static synchronized float barOffset() {
        long duration = Motions.travelNanos(MotionIds.WINDOW_BAR_APPEAR);
        if (duration <= 0L || openedNanos <= 0L) {
            return 0.0F;
        }
        return barOffsetAt((System.nanoTime() - openedNanos)
                / (float)duration);
    }

    static float barOffsetAt(float progress) {
        String id = MotionIds.WINDOW_BAR_APPEAR;
        float distance = Motions.param(id, "distance", 13.0F);
        float swing = Motions.param(id, "swing", 1.25F);
        float swings = Motions.param(id, "swings", 2.5F);
        float p = LostTalesGuiEasing.clamp(progress);
        float settled = LostTalesGuiEasing.smoothStep(p);
        float followThrough = (float)Math.sin(p * Math.PI * swings)
                * (1.0F - p) * (1.0F - p);
        return distance * (1.0F - settled) + swing * followThrough;
    }

    public static synchronized void clear() {
        openedNanos = 0L;
    }
}
