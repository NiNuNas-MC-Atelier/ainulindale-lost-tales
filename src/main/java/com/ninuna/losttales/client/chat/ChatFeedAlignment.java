package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.config.LostTalesConfig;

enum ChatFeedAlignment {
    LEFT,
    CENTRE,
    RIGHT;

    private static final float[] FROM_RIGHT = reversed(
            LostTalesChatOverlayRenderer.BACKDROP_FADE_WEIGHTS);
    private static final float[] FROM_MIDDLE = fromMiddle(
            LostTalesChatOverlayRenderer.BACKDROP_FADE_WEIGHTS);

    static ChatFeedAlignment current() {
        return of(LostTalesConfig.chatFeedAlignment);
    }

    static ChatFeedAlignment of(String name) {
        return valueOf(LostTalesConfig.normalizeFeedAlignment(name));
    }

    float rowShift(float areaWidth, float inkLeft, float inkRight) {
        switch (this) {
            case RIGHT:
                return areaWidth - inkRight;
            case CENTRE:
                return (areaWidth - inkLeft - inkRight) / 2.0F;
            default:
                return 0.0F;
        }
    }

    float slide(float leftSlide) {
        switch (this) {
            case RIGHT:
                return -leftSlide;
            case CENTRE:
                return 0.0F;
            default:
                return leftSlide;
        }
    }

    float[] bandWeights() {
        switch (this) {
            case RIGHT:
                return FROM_RIGHT;
            case CENTRE:
                return FROM_MIDDLE;
            default:
                return LostTalesChatOverlayRenderer.BACKDROP_FADE_WEIGHTS;
        }
    }

    boolean hasMentionBar() {
        return this != CENTRE;
    }
    static float[] reversed(float[] weights) {
        float[] turned = new float[weights.length];
        for (int index = 0; index < weights.length; index++) {
            turned[index] = weights[weights.length - 1 - index];
        }
        return turned;
    }

    static float[] fromMiddle(float[] weights) {
        int half = weights.length - 1;
        float[] middle = new float[half * 2 + 1];
        for (int index = 0; index < middle.length; index++) {
            middle[index] = weights[Math.abs(index - half)];
        }
        return middle;
    }
}
