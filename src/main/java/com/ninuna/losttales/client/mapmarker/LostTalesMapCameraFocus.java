package com.ninuna.losttales.client.mapmarker;

import com.ninuna.losttales.client.motion.Motions;
import java.lang.reflect.Field;
import lotr.client.gui.LOTRGuiMap;

// A second focus starts from what the camera is framing now, so repeated clicks retarget one
// movement.
final class LostTalesMapCameraFocus {
    static final long MIN_DURATION_NANOS = 320000000L;
    static final long MAX_DURATION_NANOS = 900000000L;
    static final float NANOS_PER_MAP_PIXEL = 9000000.0F;
    static final float MAX_CURVATURE = 0.34F;
    static final float CURVATURE_MIN_DISTANCE = 12.0F;
    static final float CURVATURE_FULL_DISTANCE = 140.0F;
    static final float CENTRED_CURVATURE_SHARE = 0.55F;
    static final int CAMERA_STATE_SIZE = 6;

    private static Field posXField;
    private static Field posYField;
    private static Field prevPosXField;
    private static Field prevPosYField;
    private static Field posXMoveField;
    private static Field posYMoveField;
    private static Field prevMouseXField;
    private static Field prevMouseYField;
    private static Field mapXMinField;
    private static Field mapYMinField;
    private static Field mapWidthField;
    private static Field mapHeightField;
    private static boolean reflectionReady;
    private static boolean reflectionFailed;

    private boolean active;
    private float startFocusX;
    private float startFocusY;
    private float targetFocusX;
    private float targetFocusY;
    private float startZoomExp;
    private float targetZoomExp;
    private float currentZoomExp;
    private float anchorX;
    private float anchorY;
    private float curvature;
    private long startNanos;
    private long durationNanos;

    static float ease(float linear) {
        float progress = clamp01(linear);
        return progress * progress * (3.0F - 2.0F * progress);
    }

    static long glideNanos(float distance) {
        if (!Motions.enabled() || Motions.reduced()) {
            return 0L;
        }
        return Math.round(durationFor(distance) / Motions.speed());
    }

    static long durationFor(float distance) {
        long scaled = MIN_DURATION_NANOS
                + (long)(Math.max(0.0F, distance) * NANOS_PER_MAP_PIXEL);
        return Math.max(MIN_DURATION_NANOS,
                Math.min(MAX_DURATION_NANOS, scaled));
    }

    static float curvature(float distance, float screenOffsetRatio) {
        if (!(distance > CURVATURE_MIN_DISTANCE)) {
            return 0.0F;
        }
        float travelled = clamp01(
                (distance - CURVATURE_MIN_DISTANCE)
                        / (CURVATURE_FULL_DISTANCE - CURVATURE_MIN_DISTANCE));
        float offset = CENTRED_CURVATURE_SHARE
                + (1.0F - CENTRED_CURVATURE_SHARE)
                        * clamp01(screenOffsetRatio);
        return MAX_CURVATURE * travelled * offset;
    }

    static void pathPoint(
            float startX, float startY, float endX, float endY,
            float curvature, float eased, float[] result) {
        float deltaX = endX - startX;
        float deltaY = endY - startY;
        float midX = startX + deltaX * 0.5F;
        float midY = startY + deltaY * 0.5F;
        boolean verticalLead = Math.abs(deltaY) > Math.abs(deltaX);
        float leadX = verticalLead ? startX : endX;
        float leadY = verticalLead ? endY : startY;
        float bow = Math.max(0.0F, Math.min(1.0F, curvature));
        float controlX = midX + (leadX - midX) * bow;
        float controlY = midY + (leadY - midY) * bow;
        float progress = clamp01(eased);
        float remaining = 1.0F - progress;
        result[0] = remaining * remaining * startX
                + 2.0F * remaining * progress * controlX
                + progress * progress * endX;
        result[1] = remaining * remaining * startY
                + 2.0F * remaining * progress * controlY
                + progress * progress * endY;
    }

    static float cameraPositionFor(
            float focusPosition, float anchor, float viewportCentre,
            float zoomScale) {
        return zoomScale <= 0.0F ? focusPosition
                : focusPosition - (anchor - viewportCentre) / zoomScale;
    }

    static float framedPositionAt(
            float cameraPosition, float anchor, float viewportCentre,
            float zoomScale) {
        return zoomScale <= 0.0F ? cameraPosition
                : cameraPosition + (anchor - viewportCentre) / zoomScale;
    }

    void focus(LOTRGuiMap gui, float mapImageX, float mapImageY,
               float currentZoomExp, float targetZoomExp,
               float anchorX, float anchorY, long nowNanos) {
        float[] viewport = new float[4];
        float[] camera = new float[CAMERA_STATE_SIZE];
        if (gui == null || !readViewport(viewport)
                || !captureCamera(gui, camera)) {
            this.active = false;
            return;
        }
        float centreX = viewportCentreX(viewport);
        float centreY = viewportCentreY(viewport);
        this.anchorX = Float.isNaN(anchorX) ? centreX : anchorX;
        this.anchorY = Float.isNaN(anchorY) ? centreY : anchorY;
        float[] anchor = mapAlignedAnchor(gui, viewport);
        float startScale = (float)Math.pow(2.0D, currentZoomExp);
        this.startFocusX = framedPositionAt(
                camera[0], anchor[0], centreX, startScale);
        this.startFocusY = framedPositionAt(
                camera[1], anchor[1], centreY, startScale);
        this.targetFocusX = mapImageX;
        this.targetFocusY = mapImageY;
        this.startZoomExp = currentZoomExp;
        this.targetZoomExp = targetZoomExp;
        this.currentZoomExp = currentZoomExp;
        this.startNanos = nowNanos;
        float deltaX = mapImageX - this.startFocusX;
        float deltaY = mapImageY - this.startFocusY;
        float distance = (float)Math.sqrt(
                deltaX * deltaX + deltaY * deltaY);
        this.durationNanos = glideNanos(distance);
        this.curvature = curvature(distance, screenOffsetRatio(
                deltaX * startScale, deltaY * startScale, viewport));
        this.active = true;
    }

    private float[] mapAlignedAnchor(LOTRGuiMap gui, float[] viewport) {
        float[] anchor = new float[] { this.anchorX, this.anchorY };
        LostTalesLotrMapRotation.rotateAbout(anchor,
                viewportCentreX(viewport), viewportCentreY(viewport),
                -LostTalesLotrMapRotation.degreesOf(gui));
        return anchor;
    }

    private static float screenOffsetRatio(
            float screenDeltaX, float screenDeltaY, float[] viewport) {
        float halfWidth = viewport[2] * 0.5F;
        float halfHeight = viewport[3] * 0.5F;
        float horizontal = halfWidth <= 0.0F
                ? 0.0F : Math.abs(screenDeltaX) / halfWidth;
        float vertical = halfHeight <= 0.0F
                ? 0.0F : Math.abs(screenDeltaY) / halfHeight;
        return Math.min(1.0F, Math.max(horizontal, vertical));
    }

    float getCurrentZoomExp() {
        return this.currentZoomExp;
    }

    void cancel() {
        this.active = false;
    }

    boolean advance(LOTRGuiMap gui, long nowNanos) {
        float[] viewport = new float[4];
        if (!this.active || gui == null || !readViewport(viewport)) {
            this.active = false;
            return false;
        }
        long elapsed = Math.max(0L, nowNanos - this.startNanos);
        float linear = this.durationNanos <= 0L ? 1.0F
                : Math.min(1.0F,
                        (float)elapsed / (float)this.durationNanos);
        float eased = ease(linear);
        float[] point = new float[2];
        pathPoint(this.startFocusX, this.startFocusY,
                this.targetFocusX, this.targetFocusY,
                this.curvature, eased, point);
        this.currentZoomExp = this.startZoomExp
                + (this.targetZoomExp - this.startZoomExp) * eased;
        if (linear >= 1.0F) {
            point[0] = this.targetFocusX;
            point[1] = this.targetFocusY;
            this.currentZoomExp = this.targetZoomExp;
            this.active = false;
        }
        float scale = (float)Math.pow(2.0D, this.currentZoomExp);
        float[] anchor = mapAlignedAnchor(gui, viewport);
        float posX = LostTalesLotrMapRotation.clampToMapImage(
                cameraPositionFor(point[0], anchor[0],
                        viewportCentreX(viewport), scale),
                LostTalesLotrMapRotation.mapImageWidth());
        float posY = LostTalesLotrMapRotation.clampToMapImage(
                cameraPositionFor(point[1], anchor[1],
                        viewportCentreY(viewport), scale),
                LostTalesLotrMapRotation.mapImageHeight());
        try {
            // prevPosX/prevPosY are the real camera. LOTR copies them over posX/posY at the start
            // of its draw.
            prevPosXField.setFloat(gui, posX);
            prevPosYField.setFloat(gui, posY);
            posXField.setFloat(gui, posX);
            posYField.setFloat(gui, posY);
            // LOTR's keyboard momentum would keep pushing the map while the focus pulls it.
            posXMoveField.setFloat(gui, 0.0F);
            posYMoveField.setFloat(gui, 0.0F);
            return true;
        } catch (IllegalAccessException exception) {
            markUnavailable();
            this.active = false;
            return false;
        }
    }

    private static boolean readViewport(float[] result) {
        if (result == null || result.length < 4 || !ensureReflection()) {
            return false;
        }
        try {
            result[0] = mapXMinField.getInt(null);
            result[1] = mapYMinField.getInt(null);
            result[2] = mapWidthField.getInt(null);
            result[3] = mapHeightField.getInt(null);
            return true;
        } catch (IllegalAccessException exception) {
            markUnavailable();
            return false;
        }
    }

    // LOTR adds mapXMin + mapWidth / 2 in integer maths. Half a pixel off here grows with the zoom.
    private static float viewportCentreX(float[] viewport) {
        return viewport[0] + (int)viewport[2] / 2;
    }

    private static float viewportCentreY(float[] viewport) {
        return viewport[1] + (int)viewport[3] / 2;
    }

    private static void markUnavailable() {
        reflectionFailed = true;
        reflectionReady = false;
    }

    // LOTR pans inside its own draw and tick, so the only way to freeze it is to put back what it
    // had.
    static boolean captureCamera(LOTRGuiMap gui, float[] result) {
        if (gui == null || result == null
                || result.length < CAMERA_STATE_SIZE
                || !ensureReflection()) {
            return false;
        }
        try {
            result[0] = prevPosXField.getFloat(gui);
            result[1] = prevPosYField.getFloat(gui);
            result[2] = posXField.getFloat(gui);
            result[3] = posYField.getFloat(gui);
            result[4] = posXMoveField.getFloat(gui);
            result[5] = posYMoveField.getFloat(gui);
            return true;
        } catch (IllegalAccessException exception) {
            markUnavailable();
            return false;
        }
    }

    static void restoreCamera(LOTRGuiMap gui, float[] captured) {
        if (gui == null || captured == null
                || captured.length < CAMERA_STATE_SIZE
                || !ensureReflection()) {
            return;
        }
        try {
            prevPosXField.setFloat(gui, captured[0]);
            prevPosYField.setFloat(gui, captured[1]);
            posXField.setFloat(gui, captured[2]);
            posYField.setFloat(gui, captured[3]);
            posXMoveField.setFloat(gui, captured[4]);
            posYMoveField.setFloat(gui, captured[5]);
        } catch (IllegalAccessException exception) {
            markUnavailable();
        }
    }

    // LOTR pans by subtracting the last pointer position, so a zero delta means it never moves.
    // Restoring the camera afterwards reads as a snap.
    static void holdPointer(LOTRGuiMap gui, int mouseX, int mouseY) {
        if (gui == null || !ensureReflection()) {
            return;
        }
        try {
            prevMouseXField.setInt(gui, mouseX);
            prevMouseYField.setInt(gui, mouseY);
            posXMoveField.setFloat(gui, 0.0F);
            posYMoveField.setFloat(gui, 0.0F);
        } catch (IllegalAccessException exception) {
            markUnavailable();
        }
    }

    private static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    private static synchronized boolean ensureReflection() {
        if (reflectionReady) {
            return true;
        }
        if (reflectionFailed) {
            return false;
        }
        try {
            posXField = field("posX");
            posYField = field("posY");
            prevPosXField = field("prevPosX");
            prevPosYField = field("prevPosY");
            posXMoveField = field("posXMove");
            posYMoveField = field("posYMove");
            prevMouseXField = field("prevMouseX");
            prevMouseYField = field("prevMouseY");
            mapXMinField = field("mapXMin");
            mapYMinField = field("mapYMin");
            mapWidthField = field("mapWidth");
            mapHeightField = field("mapHeight");
            reflectionReady = true;
            return true;
        } catch (NoSuchFieldException exception) {
            reflectionFailed = true;
            return false;
        } catch (RuntimeException exception) {
            reflectionFailed = true;
            return false;
        } catch (LinkageError error) {
            reflectionFailed = true;
            return false;
        }
    }

    private static Field field(String name) throws NoSuchFieldException {
        Field field = LOTRGuiMap.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
