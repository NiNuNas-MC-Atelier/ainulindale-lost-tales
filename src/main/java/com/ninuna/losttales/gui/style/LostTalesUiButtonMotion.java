package com.ninuna.losttales.gui.style;

import com.ninuna.losttales.client.motion.Motion;
import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.MotionPlayer;
import com.ninuna.losttales.client.motion.MotionTrack;
import com.ninuna.losttales.client.motion.Motions;
import org.lwjgl.input.Mouse;

// Four beats, set in the motion files. Hovering dips, rises and settles. A press drops at once and
// stays down long enough to see. Letting go springs back, and leaving returns faster. The pointer
// never cuts a press or spring short. This is only presentation, since a button reacts on the box
// it was laid out in.
public final class LostTalesUiButtonMotion {
    static final String GLYPH = "glyph";
    static final String PRESSED = "pressed";
    private static final String PRESS_BEAT = "press";
    private static final String RELEASE_BEAT = "release";
    private static final String TURN_PARAM = "turn";
    private static final String MIN_PRESS_PARAM = "min_press";

    public enum Character {
        // No turn, for a glyph with a face, letter or picture, since a tilted face looks like a
        // mistake.
        LIFT(MotionIds.UI_BUTTON_LIFT),
        // With a turn, for a big lopsided glyph like the magnifier. Small or symmetric glyphs like
        // the cog, + and cross don't turn.
        TURN(MotionIds.UI_BUTTON_TURN),
        SNAP(MotionIds.UI_BUTTON_SNAP);

        private final String motionId;

        Character(String motionId) {
            this.motionId = motionId;
        }

        public String motionId() {
            return this.motionId;
        }

        public float getTurnDegrees() {
            return Motions.param(this.motionId, TURN_PARAM, 0.0F);
        }
    }

    private enum Beat { REST, ARRIVING, HELD, RINGING }

    private final Character character;
    private final MotionPlayer player;

    private Beat beat = Beat.REST;
    private long beatNanos;
    private float lit;
    private boolean hovered;
    private boolean held;
    private boolean started;
    private boolean releaseWaiting;
    private long lastNanos;
    private long drawNanos;

    public LostTalesUiButtonMotion(Character character) {
        this.character = character == null ? Character.LIFT : character;
        this.player = new MotionPlayer(this.character.motionId());
    }

    // The time since the last step comes from nowNanos, so a caller keeps no clock.
    public void advance(long nowNanos, boolean lit, boolean hovered,
                        boolean held) {
        double elapsedSeconds = this.lastNanos == 0L ? 0.0D
                : Math.max(0.0D, (nowNanos - this.lastNanos) / 1.0E9D);
        this.lastNanos = nowNanos;
        this.drawNanos = nowNanos;
        this.lit = (float)Motions.follow(MotionIds.UI_BUTTON_LIT, this.lit,
                lit ? 1.0D : 0.0D, elapsedSeconds);
        if (Math.abs((lit ? 1.0F : 0.0F) - this.lit) < 0.02F) {
            this.lit = lit ? 1.0F : 0.0F;
        }
        if (!this.started) {
            this.started = true;
            this.hovered = hovered;
            this.held = held;
            this.player.settle(held ? PRESSED : Motion.REST);
            this.beat = held ? Beat.HELD : Beat.REST;
            this.beatNanos = nowNanos;
            if (hovered && !held) {
                begin(Beat.ARRIVING, nowNanos);
            }
        } else if (held != this.held) {
            if (held) {
                this.releaseWaiting = false;
                begin(Beat.HELD, nowNanos);
            } else {
                this.releaseWaiting = true;
            }
            this.held = held;
        } else if (hovered != this.hovered) {
            if (this.beat != Beat.HELD && this.beat != Beat.RINGING) {
                begin(hovered ? Beat.ARRIVING : Beat.REST, nowNanos);
            }
            this.hovered = hovered;
        }
        long minPress = Motions.scaledNanos(Math.round(Motions.param(
                this.character.motionId(), MIN_PRESS_PARAM, 0.0F)));
        if (this.releaseWaiting && this.beat == Beat.HELD
                && nowNanos - this.beatNanos >= minPress) {
            this.releaseWaiting = false;
            begin(Beat.RINGING, this.beatNanos + minPress);
        }
        if (this.beat == Beat.RINGING && this.player.isSettled(nowNanos)) {
            long ended = this.beatNanos + Motions.nanos(
                    this.character.motionId(), RELEASE_BEAT);
            this.beat = this.hovered ? Beat.ARRIVING : Beat.REST;
            String wanted = this.hovered ? Motion.ON : Motion.REST;
            if (!wanted.equals(this.player.pose(GLYPH))) {
                begin(this.beat, ended);
            }
        }
    }

    // Reads the mouse button directly, since a missed press only costs a flourish.
    public void advance(long nowNanos, boolean hovered) {
        advance(nowNanos, hovered, hovered, hovered && Mouse.isButtonDown(0));
    }

    private void begin(Beat next, long nowNanos) {
        this.beat = next;
        this.beatNanos = nowNanos;
        switch (next) {
            case HELD:
                this.player.play(PRESS_BEAT, nowNanos);
                break;
            case RINGING:
                this.player.play(RELEASE_BEAT,
                        this.hovered ? Motion.ON : Motion.REST, nowNanos);
                break;
            case ARRIVING:
                this.player.play(Motion.ON, nowNanos);
                break;
            default:
                this.player.play(Motion.OFF, nowNanos);
                break;
        }
    }

    public float lit() {
        return this.lit;
    }

    public double offsetY() {
        return Motions.enabled()
                ? this.player.value(GLYPH, MotionTrack.Y, this.drawNanos)
                : 0.0D;
    }

    public float turnDegrees() {
        float turn = this.character.getTurnDegrees();
        if (!Motions.enabled() || turn == 0.0F) {
            return 0.0F;
        }
        double travelling = this.player.target(GLYPH, MotionTrack.Y)
                - offsetY();
        return (float)(turn * Math.max(-1.5D, Math.min(1.5D, travelling)));
    }
}
