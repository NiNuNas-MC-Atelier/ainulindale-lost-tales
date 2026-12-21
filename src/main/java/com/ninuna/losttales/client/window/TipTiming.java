package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.MotionTransition;
import com.ninuna.losttales.client.motion.Motions;

final class TipTiming {
    private String key = "";
    private long lastShownNanos = Long.MIN_VALUE / 2;
    private boolean pressed;
    private final MotionTransition fade =
            new MotionTransition(MotionIds.UI_TIP_SHOW);

    float share(String key, long nowNanos) {
        String next = key == null ? "" : key;
        if (!next.equals(this.key)) {
            boolean warm = nowNanos - this.lastShownNanos <= warmNanos();
            this.key = next;
            this.pressed = false;
            this.fade.settle(warm && next.length() > 0);
        }
        if (this.key.length() == 0 || this.pressed) {
            return 0.0F;
        }
        this.lastShownNanos = nowNanos;
        this.fade.advance(nowNanos, true);
        return this.fade.clamped();
    }

    void pressed() {
        this.pressed = true;
    }

    private static long warmNanos() {
        return (long)(Motions.param(MotionIds.UI_TIP_SHOW, "warm", 800.0F)
                * 1000000.0F);
    }
}
