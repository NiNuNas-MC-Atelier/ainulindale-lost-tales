package com.ninuna.losttales.client.motion;

import java.util.Locale;

public enum MotionTrack {
    X("x", 0.0F, -256.0F, 256.0F, true),
    Y("y", 0.0F, -256.0F, 256.0F, true),
    STRETCH_X("stretch_x", 1.0F, 0.25F, 4.0F, true),
    STRETCH_Y("stretch_y", 1.0F, 0.25F, 4.0F, true),
    TURN("turn", 0.0F, -360.0F, 360.0F, true),
    GAP("gap", 0.0F, -16.0F, 16.0F, true),
    FADE("fade", 1.0F, 0.0F, 1.0F, false),
    BRIGHTEN("brighten", 0.0F, 0.0F, 1.0F, false),
    VALUE("value", 0.0F, -2.0F, 3.0F, false);

    private final String key;
    private final float neutral;
    private final float least;
    private final float most;
    private final boolean travel;

    MotionTrack(String key, float neutral, float least, float most,
                boolean travel) {
        this.key = key;
        this.neutral = neutral;
        this.least = least;
        this.most = most;
        this.travel = travel;
    }

    public String key() {
        return this.key;
    }

    public float neutral() {
        return this.neutral;
    }

    public boolean isTravel() {
        return this.travel;
    }

    public float bounded(float value) {
        if (Float.isNaN(value)) {
            return this.neutral;
        }
        return Math.max(this.least, Math.min(this.most, value));
    }

    float reach() {
        return this.most - this.least;
    }

    public static MotionTrack parse(String key) {
        if (key == null) {
            return null;
        }
        String wanted = key.trim().toLowerCase(Locale.ROOT);
        for (MotionTrack track : values()) {
            if (track.key.equals(wanted)) {
                return track;
            }
        }
        return null;
    }
}
