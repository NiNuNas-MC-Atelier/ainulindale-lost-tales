package com.ninuna.losttales.client.motion;

import com.ninuna.losttales.config.LostTalesConfig;

public final class MotionTestSettings {
    private final boolean animations = LostTalesConfig.animations;
    private final double speed = LostTalesConfig.animationSpeed;
    private final boolean reduced = LostTalesConfig.reducedMotion;

    public static MotionTestSettings reset() {
        MotionTestSettings saved = new MotionTestSettings();
        LostTalesConfig.animations = true;
        LostTalesConfig.animationSpeed = 1.0D;
        LostTalesConfig.reducedMotion = false;
        Motions.clearPreviews();
        return saved;
    }

    public static void preview(String json) {
        MotionCodec.Result result = MotionCodec.read(json);
        if (!result.problems().isEmpty()) {
            throw new IllegalArgumentException(result.problems().toString());
        }
        for (Motion motion : result.motions().values()) {
            Motions.preview(motion);
        }
    }

    public void restore() {
        LostTalesConfig.animations = this.animations;
        LostTalesConfig.animationSpeed = this.speed;
        LostTalesConfig.reducedMotion = this.reduced;
        Motions.clearPreviews();
    }
}
