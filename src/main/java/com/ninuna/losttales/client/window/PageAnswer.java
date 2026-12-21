package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.MotionTransition;
import com.ninuna.losttales.client.motion.Motions;

public final class PageAnswer {
    public enum Kind {
        DONE,
        REFUSED,
        WORKING,
        FAULT
    }

    private String words = "";
    private Kind kind = Kind.DONE;
    private long saidNanos;
    private boolean standing;
    private final MotionTransition fade =
            new MotionTransition(MotionIds.WINDOW_ANSWER);

    void say(String words, Kind kind, long nowNanos) {
        this.words = words == null ? "" : words;
        this.kind = kind == null ? Kind.DONE : kind;
        this.saidNanos = nowNanos;
        this.fade.settle(false);
    }

    void clear() {
        this.words = "";
        this.fade.settle(false);
    }

    public String words() {
        return this.words;
    }

    public Kind kind() {
        return this.kind;
    }

    boolean stands(long nowNanos, long holdNanos) {
        if (this.words.length() == 0) {
            return false;
        }
        return this.kind == Kind.WORKING || this.kind == Kind.FAULT
                || nowNanos - this.saidNanos < holdNanos;
    }

    float shown(long nowNanos) {
        long hold = (long)(Motions.param(MotionIds.WINDOW_ANSWER, "hold",
                3000.0F) * 1000000L);
        this.standing = stands(nowNanos, hold);
        this.fade.advance(nowNanos, this.standing);
        if (!this.standing && this.fade.isSettled()
                && this.fade.clamped() <= 0.0F) {
            this.words = "";
        }
        return this.words.length() == 0 ? 0.0F : this.fade.clamped();
    }

    boolean isStanding() {
        return this.standing;
    }
}
