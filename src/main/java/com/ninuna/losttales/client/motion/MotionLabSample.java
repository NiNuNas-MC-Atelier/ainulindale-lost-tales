package com.ninuna.losttales.client.motion;

import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiRules;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.opengl.GL11;

final class MotionLabSample {
    private static final float ZOOM = 3.0F;
    private static final long HOLD_NANOS = 600L * 1000000L;
    private static final long FOLLOW_FLIP_NANOS = 700L * 1000000L;
    private static final int SAMPLE_WORDS = 5;
    private static final float SPAN = 30.0F;
    private static final int[] COLOURS = {LostTalesColors.IVORY,
            LostTalesColors.HONEY, LostTalesColors.SEAFOAM,
            LostTalesColors.ORCHID};

    private String id;
    private MotionPlayer player;
    private MotionTransition transition;
    private List<String> beats = new ArrayList<String>();
    private int beat;
    private long restUntil;
    private boolean on;
    private double followValue;
    private double followTarget = 1.0D;
    private long followFlipNanos;
    private long lastFrameNanos;

    void restart(Motion motion, long now) {
        this.id = motion.id();
        this.player = null;
        this.transition = null;
        this.beats = new ArrayList<String>();
        this.beat = 0;
        this.restUntil = 0L;
        this.followValue = 0.0D;
        this.followTarget = 1.0D;
        this.followFlipNanos = now;
        if (motion.isFollower()) {
            return;
        }
        if (MotionCodec.isTransition(motion)) {
            this.transition = new MotionTransition(motion.id());
            this.transition.settle(false);
            this.on = true;
            return;
        }
        for (MotionPart part : motion.parts().values()) {
            for (String name : part.beats().keySet()) {
                if (!this.beats.contains(name)) {
                    this.beats.add(name);
                }
            }
        }
        this.player = new MotionPlayer(motion.id());
        this.player.settle(Motion.REST);
        playBeat(motion, now);
    }

    private void playBeat(Motion motion, long now) {
        if (this.beats.isEmpty()) {
            return;
        }
        String name = this.beats.get(this.beat % this.beats.size());
        MotionBeat found = motion.beat(name);
        boolean named = found != null && found.to().length() > 0;
        this.player.play(name, named ? null : Motion.REST, now);
    }

    void draw(Motion motion, float left, float top, float width,
              float height, int alpha, long now) {
        double elapsed = this.lastFrameNanos == 0L ? 0.0D
                : Math.max(0.0D, (now - this.lastFrameNanos) / 1.0E9D);
        this.lastFrameNanos = now;
        if (this.id == null || !this.id.equals(motion.id())) {
            restart(motion, now);
        }
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(left + width / 2.0F, top + height / 2.0F, 0.0F);
            GL11.glScalef(ZOOM, ZOOM, 1.0F);
            float reach = Math.max(8.0F, (width / 2.0F - 8.0F) / ZOOM);
            float span = Math.min(reach, SPAN);
            if (motion.isFollower()) {
                if (now - this.followFlipNanos >= FOLLOW_FLIP_NANOS) {
                    this.followTarget = 1.0D - this.followTarget;
                    this.followFlipNanos = now;
                }
                this.followValue = Motions.follow(motion.id(),
                        this.followValue, this.followTarget, elapsed);
                drawBlock(-span + 2.0F * span * (float)this.followTarget, 0.0F,
                        LostTalesColors.PLUM_GRAY, 1.0F, 0.0F, 0.0F, 1.0F,
                        1.0F, alpha);
                drawBlock(-span + 2.0F * span * (float)this.followValue, 0.0F,
                        LostTalesColors.IVORY, 1.0F, 0.0F, 0.0F, 1.0F, 1.0F,
                        alpha);
            } else if (this.transition != null) {
                float value = this.transition.advance(now, this.on);
                if (this.transition.isSettled()) {
                    if (this.restUntil == 0L) {
                        this.restUntil = now + HOLD_NANOS;
                    } else if (now >= this.restUntil) {
                        this.on = !this.on;
                        this.restUntil = 0L;
                    }
                }
                LostTalesUiRules.drawRule(-span, span, 0.0F, 1.0F,
                        Math.round(WindowStyle.DIVIDER_ALPHA * alpha / 255.0F));
                drawBlock(-span + 2.0F * span * value, -2.0F,
                        LostTalesColors.IVORY, 1.0F, 0.0F, 0.0F, 1.0F, 1.0F,
                        alpha);
            } else if (this.player != null) {
                step(motion, now);
                drawParts(motion, now, reach, alpha);
            }
        } finally {
            GL11.glPopMatrix();
        }
    }

    private void step(Motion motion, long now) {
        if (!this.player.isSettled(now, SAMPLE_WORDS - 1)) {
            return;
        }
        if (this.restUntil == 0L) {
            this.restUntil = now + HOLD_NANOS;
        } else if (now >= this.restUntil) {
            this.restUntil = 0L;
            this.beat++;
            playBeat(motion, now);
        }
    }

    private void drawParts(Motion motion, long now, float reach, int alpha) {
        int count = motion.parts().size();
        int index = 0;
        for (MotionPart part : motion.parts().values()) {
            float rowY = (index - (count - 1) / 2.0F) * 10.0F;
            int colour = COLOURS[index % COLOURS.length];
            boolean words = movesWords(part);
            int items = words ? SAMPLE_WORDS : 1;
            float startX = words ? -reach / 2.0F : 0.0F;
            String name = part.name();
            for (int item = 0; item < items; item++) {
                float place = item;
                float x = this.player.value(name, MotionTrack.X, place, now);
                if (words && items > 1) {
                    x += Math.round(this.player.value(name, MotionTrack.GAP,
                            place, now) * item / (float)(items - 1));
                }
                drawBlock(startX + item * 8.0F + x, rowY
                                + this.player.value(name, MotionTrack.Y, place,
                                        now),
                        colour,
                        this.player.value(name, MotionTrack.FADE, place, now),
                        this.player.value(name, MotionTrack.BRIGHTEN, place,
                                now),
                        this.player.value(name, MotionTrack.TURN, place, now),
                        this.player.value(name, MotionTrack.STRETCH_X, place,
                                now),
                        this.player.value(name, MotionTrack.STRETCH_Y, place,
                                now), alpha);
            }
            index++;
        }
    }

    private static boolean movesWords(MotionPart part) {
        for (MotionBeat beat : part.beats().values()) {
            if (beat.staggerMillis() > 0
                    || beat.tracks().containsKey(MotionTrack.GAP)) {
                return true;
            }
        }
        return false;
    }

    private static void drawBlock(float x, float y, int colour, float fade,
                                  float brighten, float turn, float stretchX,
                                  float stretchY, int alpha) {
        int shown = Math.round(255.0F * Math.max(0.0F, Math.min(1.0F, fade))
                * Math.max(0, Math.min(255, alpha)) / 255.0F);
        if (shown < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        int rgb = LostTalesUiInk.blend(LostTalesColors.rgb(colour),
                LostTalesColors.rgb(LostTalesColors.IVORY),
                Math.max(0.0F, Math.min(1.0F, brighten)));
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(x, y, 0.0F);
            GL11.glRotatef(turn, 0.0F, 0.0F, 1.0F);
            GL11.glScalef(stretchX, stretchY, 1.0F);
            LostTalesUiInk.fillRect(-3.0F, -3.0F, 3.0F, 3.0F,
                    LostTalesUiInk.argb(rgb, shown));
        } finally {
            GL11.glPopMatrix();
        }
    }
}
