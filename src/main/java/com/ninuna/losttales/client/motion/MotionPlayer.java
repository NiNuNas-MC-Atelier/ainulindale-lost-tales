package com.ninuna.losttales.client.motion;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

// Read from the time since the beat began, so it looks the same at any frame rate.
public final class MotionPlayer {
    private static final int TRACKS = MotionTrack.values().length;

    private final String motionId;
    private final Map<String, PartState> parts = new HashMap<String, PartState>();

    private static final class PartState {
        final float[] from = new float[TRACKS];
        final float[] to = new float[TRACKS];
        final float[] factor = new float[TRACKS];
        final MotionLayer[][] layers = new MotionLayer[TRACKS][];
        final boolean[] jump = new boolean[TRACKS];
        String beat;
        String pose;
        MotionCurve curve = MotionCurve.EASE_OUT;
        long startNanos;
        long delayNanos;
        long durationNanos;
        long staggerNanos;

        PartState() {
            for (MotionTrack track : MotionTrack.values()) {
                this.from[track.ordinal()] = track.neutral();
                this.to[track.ordinal()] = track.neutral();
            }
        }
    }

    public MotionPlayer(String motionId) {
        this.motionId = motionId;
    }

    public void settle(String pose) {
        Motion motion = Motions.get(this.motionId);
        for (MotionPart part : motion.parts().values()) {
            PartState state = state(part.name());
            float[] values = part.poses().get(pose);
            for (int track = 0; track < TRACKS; track++) {
                float value = values == null ? Float.NaN : values[track];
                if (!Float.isNaN(value)) {
                    state.to[track] = value;
                }
                state.from[track] = state.to[track];
            }
            state.beat = null;
            state.pose = values == null ? state.pose : pose;
        }
    }

    public void play(String beat, long nowNanos) {
        play(beat, null, nowNanos);
    }

    public void play(String beat, String pose, long nowNanos) {
        Motion motion = Motions.get(this.motionId);
        boolean enabled = Motions.enabled();
        boolean reduced = Motions.reduced();
        for (MotionPart part : motion.parts().values()) {
            MotionBeat found = part.beat(beat);
            if (found == null) {
                continue;
            }
            PartState state = state(part.name());
            float[] standing = new float[TRACKS];
            for (int track = 0; track < TRACKS; track++) {
                standing[track] = sample(state, track, 0, nowNanos);
            }
            String target = pose != null ? pose : found.to();
            float[] values = part.poses().get(target);
            String fromPose = part.poseAt(standing);
            state.beat = beat;
            state.pose = values == null ? state.pose : target;
            state.startNanos = nowNanos;
            state.delayNanos = reduced ? 0L
                    : Motions.scaledNanos(found.delayMillis());
            state.durationNanos = Motions.beatNanos(found.durationMillis());
            state.staggerNanos = reduced ? 0L
                    : Motions.scaledNanos(found.staggerMillis());
            state.curve = reduced ? found.curve().reduced() : found.curve();
            for (MotionTrack track : MotionTrack.values()) {
                int index = track.ordinal();
                float from = standing[index];
                float to = values == null || Float.isNaN(values[index])
                        ? from : values[index];
                state.from[index] = from;
                state.to[index] = to;
                MotionLayer[] layers = found.layers(track, fromPose);
                state.layers[index] = reduced ? reducedLayers(layers) : layers;
                state.jump[index] = !enabled
                        || reduced && track.isTravel();
                float span = Math.abs(to - part.restValue(track));
                state.factor[index] = span <= 0.0F ? 1.0F
                        : Math.min(1.0F, Math.abs(to - from) / span);
            }
        }
    }

    public float value(String part, MotionTrack track, long nowNanos) {
        return value(part, track, 0, nowNanos);
    }

    public float value(String part, MotionTrack track, float index,
                       long nowNanos) {
        PartState state = this.parts.get(part);
        if (state == null) {
            return track.neutral();
        }
        return sample(state, track.ordinal(), Math.max(0.0F, index),
                nowNanos);
    }

    public float target(String part, MotionTrack track) {
        PartState state = this.parts.get(part);
        return state == null ? track.neutral() : state.to[track.ordinal()];
    }

    public String pose(String part) {
        PartState state = this.parts.get(part);
        return state == null ? null : state.pose;
    }

    public boolean isSettled(long nowNanos) {
        return isSettled(nowNanos, 0);
    }

    public boolean isSettled(long nowNanos, float lastIndex) {
        for (PartState state : this.parts.values()) {
            if (state.beat == null) {
                continue;
            }
            long elapsed = nowNanos - state.startNanos - state.delayNanos
                    - (long)(Math.max(0.0F, lastIndex) * state.staggerNanos);
            if (elapsed < state.durationNanos) {
                return false;
            }
        }
        return true;
    }

    private PartState state(String part) {
        PartState state = this.parts.get(part);
        if (state == null) {
            state = new PartState();
            this.parts.put(part, state);
        }
        return state;
    }

    private static float sample(PartState state, int track, float index,
                                long nowNanos) {
        if (state.beat == null) {
            return state.to[track];
        }
        float from = state.from[track];
        float to = state.to[track];
        long elapsed = nowNanos - state.startNanos - state.delayNanos
                - (long)(index * state.staggerNanos);
        if (state.jump[track] || state.durationNanos <= 0L
                || elapsed >= state.durationNanos) {
            return elapsed < 0L && !state.jump[track] ? from : to;
        }
        if (elapsed <= 0L) {
            return from;
        }
        float progress = elapsed / (float)state.durationNanos;
        MotionLayer[] layers = state.layers[track];
        float travel = Float.NaN;
        float offsets = 0.0F;
        if (layers != null) {
            for (MotionLayer layer : layers) {
                if (layer.kind() == MotionLayer.Kind.TRAVEL) {
                    travel = from + (to - from) * layer.travelShare(progress);
                } else {
                    offsets += layer.offset(progress);
                }
            }
        }
        if (Float.isNaN(travel)) {
            travel = from + (to - from) * state.curve.apply(progress);
        }
        return travel + offsets * state.factor[track];
    }

    private static MotionLayer[] reducedLayers(MotionLayer[] layers) {
        if (layers == null) {
            return null;
        }
        MotionLayer[] kept = new MotionLayer[layers.length];
        int count = 0;
        for (MotionLayer layer : layers) {
            if (layer.kind() == MotionLayer.Kind.TRAVEL) {
                kept[count++] = layer.withCurve(layer.curve().reduced());
            }
        }
        return Arrays.copyOf(kept, count);
    }
}
