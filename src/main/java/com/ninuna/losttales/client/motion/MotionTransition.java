package com.ninuna.losttales.client.motion;

public final class MotionTransition {
    private static final float SETTLE_EPSILON = 0.001F;

    private final String motionId;
    private final boolean travel;
    private float value;
    private float legFrom;
    private float legTo;
    private long legStartedNanos;
    private long legDurationNanos;
    private MotionCurve legCurve = MotionCurve.LINEAR;
    private boolean started;

    public MotionTransition(String motionId) {
        this(motionId, false);
    }

    public MotionTransition(String motionId, boolean travel) {
        this.motionId = motionId;
        this.travel = travel;
    }

    public float advance(long nowNanos, boolean on) {
        float target = on ? 1.0F : 0.0F;
        if (!this.started) {
            settle(on);
            return this.value;
        }
        if (target != this.legTo) {
            MotionBeat beat = Motions.get(this.motionId)
                    .beat(on ? Motion.ON : Motion.OFF);
            long nanos = beat == null || this.travel && Motions.reduced()
                    ? 0L : Motions.beatNanos(beat.durationMillis());
            float distance = Math.abs(target - this.value);
            this.legFrom = this.value;
            this.legTo = target;
            this.legStartedNanos = nowNanos;
            this.legDurationNanos = (long)(nanos * Math.min(1.0F, distance));
            MotionCurve curve = beat == null ? MotionCurve.LINEAR : beat.curve();
            this.legCurve = Motions.reduced() ? curve.reduced() : curve;
            if (this.legDurationNanos <= 0L || distance <= SETTLE_EPSILON) {
                settle(on);
                return this.value;
            }
        }
        if (this.legDurationNanos <= 0L) {
            this.value = this.legTo;
            return this.value;
        }
        // Decided by the clock, since a division that ends just under one would keep it reporting
        // motion.
        long elapsed = nowNanos - this.legStartedNanos;
        if (elapsed >= this.legDurationNanos) {
            this.value = this.legTo;
            this.legDurationNanos = 0L;
            return this.value;
        }
        float progress = elapsed / (float)this.legDurationNanos;
        this.value = this.legFrom
                + (this.legTo - this.legFrom) * this.legCurve.apply(progress);
        return this.value;
    }

    public void settle(boolean on) {
        this.started = true;
        this.value = on ? 1.0F : 0.0F;
        this.legFrom = this.value;
        this.legTo = this.value;
        this.legDurationNanos = 0L;
    }

    public float clamped() {
        return Math.max(0.0F, Math.min(1.0F, this.value));
    }

    public boolean isSettled() {
        return this.legDurationNanos <= 0L
                && Math.abs(this.legTo - this.value) <= SETTLE_EPSILON;
    }
}
