package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.motion.Motions;

final class ChatTypingDots {
    static final int COUNT = 3;
    static final int DOT_SIZE = 2;
    static final int GAP = 2;
    static final int WIDTH = COUNT * DOT_SIZE + (COUNT - 1) * GAP;
    static final long PERIOD_NANOS = 1200L * 1000000L;
    static final long STAGGER_NANOS = 200L * 1000000L;
    static final float FLOOR = 0.35F;

    private ChatTypingDots() {}

    static float opacity(int index, long nowNanos) {
        if (!Motions.flourishes()) {
            return 1.0F;
        }
        long phase = Math.floorMod(Motions.paced(nowNanos) - index * STAGGER_NANOS,
                PERIOD_NANOS);
        float share = phase / (float) PERIOD_NANOS;
        float lift = share < 0.5F ? share * 2.0F : (1.0F - share) * 2.0F;
        return FLOOR + (1.0F - FLOOR) * lift;
    }
}
