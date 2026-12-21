package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.motion.MotionPlayer;
import com.ninuna.losttales.client.motion.MotionTrack;

final class ChatRowMotion {
    private final MotionPlayer player;
    private final long nowNanos;
    private final int staggerMillis;
    private final float staggerSpanMillis;

    ChatRowMotion(MotionPlayer player, long nowNanos, int staggerMillis,
                  float staggerSpanMillis) {
        this.player = player;
        this.nowNanos = nowNanos;
        this.staggerMillis = staggerMillis;
        this.staggerSpanMillis = staggerSpanMillis;
    }

    float chevronX() {
        return this.player.value(ChatLineHover.CHEVRON, MotionTrack.X,
                this.nowNanos);
    }

    float brighten() {
        return Math.max(0.0F, Math.min(1.0F, this.player.value(
                ChatLineHover.CHEVRON, MotionTrack.BRIGHTEN, this.nowNanos)));
    }

    float wordX(int index, int count) {
        float place = staggerIndex(index, count);
        float x = this.player.value(ChatLineHover.WORDS, MotionTrack.X, place,
                this.nowNanos);
        if (count <= 1) {
            return x;
        }
        float stretch = this.player.value(ChatLineHover.WORDS, MotionTrack.GAP,
                place, this.nowNanos);
        return x + Math.round(stretch * index / (float)(count - 1));
    }

    float endX() {
        float last = this.staggerMillis <= 0 ? 0.0F
                : this.staggerSpanMillis / this.staggerMillis;
        return this.player.value(ChatLineHover.WORDS, MotionTrack.X, last,
                this.nowNanos) + Math.round(this.player.value(
                        ChatLineHover.WORDS, MotionTrack.GAP, last,
                        this.nowNanos));
    }

    private float staggerIndex(int index, int count) {
        if (count <= 1 || this.staggerMillis <= 0) {
            return index;
        }
        float spread = this.staggerMillis * (count - 1.0F);
        return index * Math.min(1.0F, this.staggerSpanMillis / spread);
    }
}
