package com.ninuna.losttales.client.camera;

import com.ninuna.losttales.client.motion.Motions;

public final class StagePose {

    public static final float PITCH_LIMIT = 30.0F;
    public static final float ZOOM_MIN = 0.6F;
    public static final float ZOOM_MAX = 2.4F;
    public static final float PAN_LIMIT = 220.0F;
    public static final float HEAD_FOLLOW_LIMIT = 60.0F;
    private static final float HEAD_FOLLOW_FADE_END = 120.0F;

    static final float DEGREES_PER_DRAG_PIXEL = 1.2F;
    private static final float PITCH_PER_DRAG_PIXEL = 0.45F;
    private static final float ZOOM_PER_NOTCH = 1.12F;
    private static final float HEAD_FOLLOW_REACH = 40.0F;
    private static final float HEAD_TURN_SHARE = 0.7F;
    private static final float HEAD_TILT_SHARE = 0.35F;

    private static final float HANDLING_RESPONSE = 28.0F;
    private static final float ZOOM_RESPONSE = 12.0F;
    private static final float SHOT_RESPONSE = 5.0F;
    private static final float MAX_STEP_SECONDS = 0.1F;

    private float yaw;
    private float pitch;
    private float zoom = 1.0F;
    private float panX;
    private float panY;
    private float shownYaw;
    private float shownPitch;
    private float shownZoom = 1.0F;
    private float shownPanX;
    private float shownPanY;
    private float shotYaw;
    private float shotZoom = 1.0F;
    private float shotFocus = 0.5F;
    private float shownShotYaw;
    private float shownShotZoom = 1.0F;
    private float shownShotFocus = 0.5F;
    private long lastAdvanceNanos;

    public float getShownYaw() {
        return wrap(this.shownShotYaw + this.shownYaw);
    }

    public float getShownPitch() { return this.shownPitch; }

    public float getShownZoom() {
        return this.shownShotZoom * this.shownZoom;
    }

    public float getShownFocus() { return this.shownShotFocus; }
    public float getShownPanX() { return this.shownPanX; }
    public float getShownPanY() { return this.shownPanY; }

    public void setShot(StageShot shot) {
        if (shot == null) {
            return;
        }
        this.shotYaw = shot.getYaw();
        this.shotZoom = shot.getZoom();
        this.shotFocus = shot.getFocus();
    }

    public void drag(float deltaX, float deltaY) {
        this.yaw = wrap(this.yaw + deltaX * DEGREES_PER_DRAG_PIXEL);
        this.pitch = clamp(this.pitch + deltaY * PITCH_PER_DRAG_PIXEL,
                -PITCH_LIMIT, PITCH_LIMIT);
    }

    public void pan(float deltaX, float deltaY) {
        this.panX = clamp(this.panX + deltaX, -PAN_LIMIT, PAN_LIMIT);
        this.panY = clamp(this.panY + deltaY, -PAN_LIMIT, PAN_LIMIT);
    }

    public void wheel(int notches) {
        if (notches == 0) {
            return;
        }
        float factor = (float)Math.pow(ZOOM_PER_NOTCH, notches);
        this.zoom = clamp(this.zoom * factor, ZOOM_MIN, ZOOM_MAX);
    }

    public void reset() {
        this.yaw = 0.0F;
        this.pitch = 0.0F;
        this.zoom = 1.0F;
        this.panX = 0.0F;
        this.panY = 0.0F;
        this.lastAdvanceNanos = 0L;
    }

    public void advance(long nowNanos) {
        if (this.lastAdvanceNanos == 0L || !Motions.enabled()
                || Motions.reduced()) {
            this.lastAdvanceNanos = nowNanos;
            snap();
            return;
        }
        float seconds = (nowNanos - this.lastAdvanceNanos) / 1.0e9F;
        this.lastAdvanceNanos = nowNanos;
        if (seconds <= 0.0F) {
            return;
        }
        seconds = Math.min(seconds, MAX_STEP_SECONDS) * (float)Motions.speed();
        float handling = 1.0F - (float)Math.exp(-HANDLING_RESPONSE * seconds);
        float zooming = 1.0F - (float)Math.exp(-ZOOM_RESPONSE * seconds);
        float shot = 1.0F - (float)Math.exp(-SHOT_RESPONSE * seconds);
        this.shownYaw = wrap(this.shownYaw + wrap(this.yaw - this.shownYaw) * handling);
        this.shownPitch += (this.pitch - this.shownPitch) * handling;
        this.shownPanX += (this.panX - this.shownPanX) * handling;
        this.shownPanY += (this.panY - this.shownPanY) * handling;
        this.shownZoom += (this.zoom - this.shownZoom) * zooming;
        this.shownShotYaw = wrap(this.shownShotYaw
                + wrap(this.shotYaw - this.shownShotYaw) * shot);
        this.shownShotZoom += (this.shotZoom - this.shownShotZoom) * shot;
        this.shownShotFocus += (this.shotFocus - this.shownShotFocus) * shot;
    }

    private void snap() {
        this.shownYaw = this.yaw;
        this.shownPitch = this.pitch;
        this.shownZoom = this.zoom;
        this.shownPanX = this.panX;
        this.shownPanY = this.panY;
        this.shownShotYaw = this.shotYaw;
        this.shownShotZoom = this.shotZoom;
        this.shownShotFocus = this.shotFocus;
    }

    public float headYawToward(float pointerOffsetX) {
        float toward = (float)Math.toDegrees(
                Math.atan(pointerOffsetX / HEAD_FOLLOW_REACH)) * HEAD_TURN_SHARE;
        float relative = wrap(toward - getShownYaw());
        float magnitude = Math.abs(relative);
        if (magnitude >= HEAD_FOLLOW_FADE_END) {
            return 0.0F;
        }
        float limited = clamp(relative, -HEAD_FOLLOW_LIMIT, HEAD_FOLLOW_LIMIT);
        if (magnitude <= HEAD_FOLLOW_LIMIT) {
            return limited;
        }
        float fade = (HEAD_FOLLOW_FADE_END - magnitude)
                / (HEAD_FOLLOW_FADE_END - HEAD_FOLLOW_LIMIT);
        return limited * fade;
    }

    public float headPitchToward(float pointerOffsetY) {
        if (Math.abs(getShownYaw()) >= HEAD_FOLLOW_FADE_END) {
            return 0.0F;
        }
        return (float)Math.toDegrees(
                Math.atan(pointerOffsetY / HEAD_FOLLOW_REACH)) * HEAD_TILT_SHARE;
    }

    public static float wrap(float degrees) {
        return (float)CameraMath.wrapDegrees(degrees);
    }

    private static float clamp(float value, float min, float max) {
        return value < min ? min : value > max ? max : value;
    }
}
