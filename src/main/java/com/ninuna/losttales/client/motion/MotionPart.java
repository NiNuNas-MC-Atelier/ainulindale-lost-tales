package com.ninuna.losttales.client.motion;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class MotionPart {
    public static final String REST = "rest";
    private static final float AT_POSE = 0.01F;

    private final String name;
    private final Map<String, float[]> poses;
    private final Map<String, MotionBeat> beats;

    MotionPart(String name, Map<String, float[]> poses,
               Map<String, MotionBeat> beats) {
        this.name = name;
        Map<String, float[]> keptPoses = new LinkedHashMap<String, float[]>();
        if (poses != null) {
            for (Map.Entry<String, float[]> pose : poses.entrySet()) {
                keptPoses.put(pose.getKey(), Arrays.copyOf(pose.getValue(),
                        MotionTrack.values().length));
            }
        }
        this.poses = Collections.unmodifiableMap(keptPoses);
        this.beats = beats == null ? Collections.<String, MotionBeat>emptyMap()
                : Collections.unmodifiableMap(
                        new LinkedHashMap<String, MotionBeat>(beats));
    }

    static float[] pose(Map<MotionTrack, Float> values) {
        float[] pose = new float[MotionTrack.values().length];
        Arrays.fill(pose, Float.NaN);
        if (values != null) {
            for (Map.Entry<MotionTrack, Float> value : values.entrySet()) {
                pose[value.getKey().ordinal()] = value.getKey()
                        .bounded(value.getValue().floatValue());
            }
        }
        return pose;
    }

    public String name() {
        return this.name;
    }

    public Map<String, float[]> poses() {
        return this.poses;
    }

    public Map<String, MotionBeat> beats() {
        return this.beats;
    }

    public MotionBeat beat(String beat) {
        return this.beats.get(beat);
    }

    public float poseValue(String pose, MotionTrack track) {
        float[] values = this.poses.get(pose);
        return values == null ? Float.NaN : values[track.ordinal()];
    }

    float restValue(MotionTrack track) {
        float value = poseValue(REST, track);
        return Float.isNaN(value) ? track.neutral() : value;
    }

    String poseAt(float[] values) {
        for (Map.Entry<String, float[]> pose : this.poses.entrySet()) {
            float[] wanted = pose.getValue();
            boolean named = false;
            boolean matches = true;
            for (int track = 0; track < wanted.length && matches; track++) {
                if (!Float.isNaN(wanted[track])) {
                    named = true;
                    matches = Math.abs(values[track] - wanted[track]) < AT_POSE;
                }
            }
            if (named && matches) {
                return pose.getKey();
            }
        }
        return null;
    }
}
