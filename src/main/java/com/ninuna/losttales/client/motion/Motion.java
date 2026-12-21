package com.ninuna.losttales.client.motion;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class Motion {
    public static final String MAIN = "main";
    public static final String ON = "on";
    public static final String OFF = "off";
    public static final String REST = MotionPart.REST;

    private final String id;
    private final String about;
    private final Map<String, MotionPart> parts;
    private final Map<String, Float> params;
    private final float followSeconds;

    Motion(String id, String about, Map<String, MotionPart> parts,
           Map<String, Float> params, float followSeconds) {
        this.id = id;
        this.about = about == null ? "" : about;
        this.parts = parts == null ? Collections.<String, MotionPart>emptyMap()
                : Collections.unmodifiableMap(
                        new LinkedHashMap<String, MotionPart>(parts));
        this.params = params == null ? Collections.<String, Float>emptyMap()
                : Collections.unmodifiableMap(
                        new LinkedHashMap<String, Float>(params));
        this.followSeconds = followSeconds;
    }

    static Motion instant(String id) {
        return new Motion(id, "", null, null, 0.0F);
    }

    public String id() {
        return this.id;
    }

    public String about() {
        return this.about;
    }

    public Map<String, MotionPart> parts() {
        return this.parts;
    }

    public MotionPart part(String name) {
        return this.parts.get(name);
    }

    public Map<String, Float> params() {
        return this.params;
    }

    public float param(String name) {
        Float value = this.params.get(name);
        return value == null ? Float.NaN : value.floatValue();
    }

    public boolean isFollower() {
        return !Float.isNaN(this.followSeconds);
    }

    public float followSeconds() {
        return Float.isNaN(this.followSeconds) ? 0.0F : this.followSeconds;
    }

    public MotionBeat beat(String name) {
        MotionPart part = this.parts.get(MAIN);
        if (part == null && !this.parts.isEmpty()) {
            part = this.parts.values().iterator().next();
        }
        return part == null ? null : part.beat(name);
    }
}
