package com.ninuna.losttales.client.motion;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

public final class MotionBeat {
    public static final int MAX_MILLIS = 5000;
    public static final int MAX_LAYERS = 8;

    private final String name;
    private final String to;
    private final int durationMillis;
    private final int delayMillis;
    private final int staggerMillis;
    private final MotionCurve curve;
    private final Map<MotionTrack, MotionLayer[]> tracks;
    private final Map<String, Map<MotionTrack, MotionLayer[]>> variants;

    MotionBeat(String name, String to, int durationMillis, int delayMillis,
               int staggerMillis, MotionCurve curve,
               Map<MotionTrack, MotionLayer[]> tracks,
               Map<String, Map<MotionTrack, MotionLayer[]>> variants) {
        this.name = name;
        this.to = to == null ? "" : to;
        this.durationMillis = bounded(durationMillis);
        this.delayMillis = bounded(delayMillis);
        this.staggerMillis = bounded(staggerMillis);
        this.curve = curve == null ? MotionCurve.EASE_OUT : curve;
        this.tracks = tracks == null
                ? Collections.<MotionTrack, MotionLayer[]>emptyMap()
                : Collections.unmodifiableMap(
                        new EnumMap<MotionTrack, MotionLayer[]>(tracks));
        Map<String, Map<MotionTrack, MotionLayer[]>> kept =
                new LinkedHashMap<String, Map<MotionTrack, MotionLayer[]>>();
        if (variants != null) {
            for (Map.Entry<String, Map<MotionTrack, MotionLayer[]>> variant
                    : variants.entrySet()) {
                kept.put(variant.getKey(), Collections.unmodifiableMap(
                        new EnumMap<MotionTrack, MotionLayer[]>(
                                variant.getValue())));
            }
        }
        this.variants = Collections.unmodifiableMap(kept);
    }

    static MotionBeat plain(String name, String to, int durationMillis,
                            MotionCurve curve) {
        return new MotionBeat(name, to, durationMillis, 0, 0, curve, null,
                null);
    }

    public String name() {
        return this.name;
    }

    public String to() {
        return this.to;
    }

    public int durationMillis() {
        return this.durationMillis;
    }

    public int delayMillis() {
        return this.delayMillis;
    }

    public int staggerMillis() {
        return this.staggerMillis;
    }

    public MotionCurve curve() {
        return this.curve;
    }

    public Map<MotionTrack, MotionLayer[]> tracks() {
        return this.tracks;
    }

    public Map<String, Map<MotionTrack, MotionLayer[]>> variants() {
        return this.variants;
    }

    MotionLayer[] layers(MotionTrack track, String fromPose) {
        if (fromPose != null) {
            Map<MotionTrack, MotionLayer[]> variant = this.variants.get(fromPose);
            if (variant != null && variant.containsKey(track)) {
                return variant.get(track);
            }
        }
        return this.tracks.get(track);
    }

    private static int bounded(int millis) {
        return Math.max(0, Math.min(MAX_MILLIS, millis));
    }
}
