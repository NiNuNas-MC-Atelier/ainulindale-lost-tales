package com.ninuna.losttales.gui.screen.character.creator;

import com.ninuna.losttales.character.validation.CharacterValidator;

public final class AgeSliderScale {

    public static final int MIN = CharacterValidator.MIN_AGE;
    public static final int KNEE = 999;
    public static final int MAX = 10000;
    public static final float KNEE_POSITION = 0.8F;

    private AgeSliderScale() {}

    public static float positionOf(int age) {
        int clamped = clamp(age);
        if (clamped <= KNEE) {
            return (clamped - MIN) / (float)(KNEE - MIN) * KNEE_POSITION;
        }
        double span = Math.log((double)MAX / KNEE);
        double along = Math.log((double)clamped / KNEE) / span;
        return (float)(KNEE_POSITION + along * (1.0F - KNEE_POSITION));
    }

    public static int ageAt(float position) {
        float along = position < 0.0F ? 0.0F : position > 1.0F ? 1.0F : position;
        if (along <= KNEE_POSITION) {
            return MIN + Math.round(along / KNEE_POSITION * (KNEE - MIN));
        }
        double fraction = (along - KNEE_POSITION) / (1.0F - KNEE_POSITION);
        double age = KNEE * Math.pow((double)MAX / KNEE, fraction);
        return clamp((int)Math.round(age));
    }

    public static int nudge(int age, int direction, boolean coarse) {
        int current = clamp(age);
        int step = (current > KNEE || (direction > 0 && current == KNEE))
                ? 10 : 1;
        if (coarse) {
            step *= 10;
        }
        if (age > MAX) {
            return direction < 0 ? Math.max(MAX, age - step) : age;
        }
        if (direction > 0 && current < KNEE && current + step > KNEE) {
            return KNEE;
        }
        return clamp(current + Integer.signum(direction) * step);
    }

    public static int clamp(int age) {
        return age < MIN ? MIN : age > MAX ? MAX : age;
    }
}
