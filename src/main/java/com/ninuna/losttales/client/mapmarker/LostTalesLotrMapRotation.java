package com.ninuna.losttales.client.mapmarker;

import com.ninuna.losttales.core.LostTalesClassTransformer;
import java.lang.reflect.Field;
import java.nio.FloatBuffer;
import lotr.client.gui.LOTRGuiMap;
import lotr.common.world.genlayer.LOTRGenLayerWorld;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

// The only place rotation is applied. It turns the answer of LOTR's one coordinate method, so
// everything lands on the turned map while sprites stay upright. Clicks use the inverse of the same
// angle.
public final class LostTalesLotrMapRotation {
    public static final float MAX_ORIENTATION_DEGREES = 33.75F;
    public static final float MAX_DEGREES = MAX_ORIENTATION_DEGREES;
    static final float NORMAL_INPUT_LIMIT = 1.0F;
    static final float MAX_INPUT = 1.36F;
    static final float RESISTANCE_RATE = 5.0F;
    static final float RESISTANCE_GRADIENT_FLOOR = 0.08F;
    private static final float RESISTANCE_NORMALIZER =
            (1.0F - (float)Math.exp(-RESISTANCE_RATE))
                    / RESISTANCE_RATE + RESISTANCE_GRADIENT_FLOOR;
    static final float MAX_VISUAL_LEAN = resistanceShare(MAX_INPUT);
    static final float OVERSHOOT_RETURN_SECONDS = 0.12F;
    private static final float OVERSHOOT_RETURN_EPSILON = 0.0005F;
    static final float FULL_TURN_DRAG_PIXELS = 520.0F;
    static final float MAGNET_DEGREES = 2.0F;
    static final float SETTLE_DEGREES = 0.35F;
    static final float DRAG_THRESHOLD_PIXELS = 3.0F;
    // Mouse moves come in steps. Following them exactly would make the map shiver.
    static final float SMOOTHING_SECONDS = 0.045F;
    static final float SMOOTHING_EPSILON = 0.01F;
    static final float MAX_PITCH_DEGREES = MAX_ORIENTATION_DEGREES;
    private static final float MIN_ORTHOGRAPHIC_SCALE = 0.05F;
    static final float FULL_LEAN_DRAG_PIXELS = FULL_TURN_DRAG_PIXELS;
    private static Field mapXMinField;
    private static Field mapYMinField;
    private static Field mapWidthField;
    private static Field mapHeightField;
    private static Field posXField;
    private static Field posYField;
    private static Field zoomScaleField;
    private static boolean reflectionReady;
    private static boolean reflectionFailed;
    private static int unrotatedDepth;
    private static int pushedMatrices;
    private static int pushedAttributes;
    private static final FloatBuffer leanMatrix =
            BufferUtils.createFloatBuffer(16);

    private LostTalesLotrMapRotation() {}

    public static boolean isSupported() {
        return Boolean.getBoolean(LostTalesClassTransformer
                .LOTR_MAP_ROTATION_ACTIVE_PROPERTY);
    }

    static float leanForInput(float input) {
        float clamped = Math.max(0.0F, Math.min(MAX_INPUT, input));
        return resist(clamped);
    }

    static float resist(float advanced) {
        float clamped = Math.max(0.0F, Math.min(MAX_INPUT, advanced));
        return resistanceShare(clamped);
    }

    private static float resistanceShare(float input) {
        return ((1.0F - (float)Math.exp(-RESISTANCE_RATE * input))
                        / RESISTANCE_RATE
                + RESISTANCE_GRADIENT_FLOOR * input)
                / RESISTANCE_NORMALIZER;
    }

    static float advanceInput(float current, float delta) {
        float clamped = clampInput(current);
        if (delta == 0.0F || Float.isNaN(delta)) {
            return clamped;
        }
        boolean outward = clamped == 0.0F
                || (delta > 0.0F) == (clamped > 0.0F);
        if (outward) {
            return clampInput(clamped + delta);
        }
        float magnitude = Math.abs(clamped);
        if (magnitude > NORMAL_INPUT_LIMIT) {
            float distanceToLimit = magnitude - NORMAL_INPUT_LIMIT;
            float inward = Math.abs(delta);
            if (inward <= distanceToLimit) {
                return clampInput(clamped + delta);
            }
            float direction = clamped < 0.0F ? -1.0F : 1.0F;
            float remainder = inward - distanceToLimit;
            return advanceInput(direction * NORMAL_INPUT_LIMIT,
                    -direction * remainder);
        }
        float released = delta / releaseSteepness(Math.abs(clamped));
        float advanced = clamped + released;
        if ((clamped > 0.0F) != (advanced > 0.0F) && advanced != 0.0F) {
            float toSquare = -clamped;
            float spent = toSquare * releaseSteepness(Math.abs(clamped));
            return clampInput(delta - spent);
        }
        return clampInput(advanced);
    }

    private static float releaseSteepness(float advanced) {
        float clamped = Math.max(0.0F,
                Math.min(NORMAL_INPUT_LIMIT, advanced));
        return ((float)Math.exp(-RESISTANCE_RATE * clamped)
                + RESISTANCE_GRADIENT_FLOOR)
                / (1.0F + RESISTANCE_GRADIENT_FLOOR);
    }

    static float magnetiseDegrees(float degrees) {
        float magnitude = Math.abs(degrees);
        if (magnitude <= SETTLE_DEGREES) {
            return 0.0F;
        }
        if (magnitude >= MAGNET_DEGREES) {
            return degrees;
        }
        float advanced = (magnitude - SETTLE_DEGREES)
                / (MAGNET_DEGREES - SETTLE_DEGREES);
        return (degrees < 0.0F ? -1.0F : 1.0F)
                * MAGNET_DEGREES * advanced * advanced;
    }

    static float leanInputPerPixel() {
        return 1.0F / FULL_LEAN_DRAG_PIXELS;
    }

    static float clampInput(float input) {
        if (Float.isNaN(input)) {
            return 0.0F;
        }
        return Math.max(-MAX_INPUT, Math.min(MAX_INPUT, input));
    }

    static float releasedInput(float input) {
        float clamped = clampInput(input);
        if (Math.abs(clamped) <= NORMAL_INPUT_LIMIT) {
            return clamped;
        }
        return clamped < 0.0F
                ? -NORMAL_INPUT_LIMIT : NORMAL_INPUT_LIMIT;
    }

    static float releaseOvershootInput(float input, float elapsedSeconds) {
        float clamped = clampInput(input);
        float limit = releasedInput(clamped);
        if (clamped == limit || !(elapsedSeconds > 0.0F)) {
            return clamped;
        }
        float factor = 1.0F - (float)Math.exp(
                -elapsedSeconds / OVERSHOOT_RETURN_SECONDS);
        float released = clamped + (limit - clamped)
                * Math.max(0.0F, Math.min(1.0F, factor));
        return Math.abs(released - limit) <= OVERSHOOT_RETURN_EPSILON
                ? limit : released;
    }

    static float inputPerPixel() {
        return 1.0F / FULL_TURN_DRAG_PIXELS;
    }

    static float degreesForInput(float input) {
        float clamped = clampInput(input);
        float direction = clamped < 0.0F ? -1.0F : 1.0F;
        float magnitude = Math.abs(clamped);
        return magnetiseDegrees(
                direction * MAX_DEGREES * resist(magnitude));
    }

    static float approachDegrees(
            float current, float target, float elapsedSeconds) {
        if (Math.abs(target - current) <= SMOOTHING_EPSILON
                || !(elapsedSeconds > 0.0F)) {
            return Math.abs(target - current) <= SMOOTHING_EPSILON
                    ? target : current;
        }
        float factor = 1.0F - (float)Math.exp(
                -elapsedSeconds / SMOOTHING_SECONDS);
        return current + (target - current)
                * Math.max(0.0F, Math.min(1.0F, factor));
    }

    static float degreesOf(LOTRGuiMap gui) {
        if (LostTalesMapScene.isBackground(gui)) {
            return LostTalesMapScene.backgroundDegrees(gui);
        }
        return gui instanceof LostTalesLotrMapGui
                ? ((LostTalesLotrMapGui)gui).getMapRotationDegrees()
                : 0.0F;
    }

    // Region names are printed on the paper, so they're drawn under the map matrix while the
    // coordinate transform is paused. It's a counter, not a flag, so nested passes can't end it
    // early.
    public static void beginSheetPass(LOTRGuiMap gui) {
        unrotatedDepth++;
        if (pushDepthNeutral()) {
            pushedAttributes++;
        }
        if (pushSheetTransform(gui)) {
            pushedMatrices++;
        }
    }

    public static void endSheetPass() {
        if (unrotatedDepth <= 0) {
            return;
        }
        unrotatedDepth--;
        popSheetMatrix();
        popSheetAttributes();
    }

    // No depth test. The map is drawn back to front, and a test could only drop layers, which made
    // region names flicker.
    private static boolean pushDepthNeutral() {
        try {
            GL11.glPushAttrib(
                    GL11.GL_ENABLE_BIT | GL11.GL_DEPTH_BUFFER_BIT);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    static void clearSheetPasses() {
        unrotatedDepth = 0;
        while (pushedMatrices > 0) {
            popSheetMatrix();
        }
        while (pushedAttributes > 0) {
            popSheetAttributes();
        }
    }

    private static void popSheetMatrix() {
        if (pushedMatrices <= 0) {
            return;
        }
        pushedMatrices--;
        try {
            GL11.glPopMatrix();
        } catch (Throwable ignored) {
            // Nothing useful left to do with a matrix stack this broken.
        }
    }

    private static void popSheetAttributes() {
        if (pushedAttributes <= 0) {
            return;
        }
        pushedAttributes--;
        try {
            GL11.glPopAttrib();
        } catch (Throwable ignored) {
            // Leaving it counted would make one failure permanent.
        }
    }

    public static boolean pushSheetTransform(LOTRGuiMap gui) {
        float degrees = degreesOf(gui);
        float lean = leanOf(gui);
        if ((degrees == 0.0F && lean <= 0.0F) || !ensureReflection()) {
            return false;
        }
        boolean pushed = false;
        try {
            float centerX = centerX();
            float centerY = centerY();
            GL11.glPushMatrix();
            pushed = true;
            GL11.glTranslatef(centerX, centerY, 0.0F);
            multiplyLean(lean);
            GL11.glRotatef(degrees, 0.0F, 0.0F, 1.0F);
            GL11.glTranslatef(-centerX, -centerY, 0.0F);
            return true;
        } catch (Throwable ignored) {
            if (pushed) {
                GL11.glPopMatrix();
            }
            return false;
        }
    }

    private static void multiplyLean(float lean) {
        if (!(lean > 0.0F)) {
            return;
        }
        float radians = (float)Math.toRadians(pitchDegrees(lean));
        float cosine = (float)Math.cos(radians);
        float sine = (float)Math.sin(radians);
        FloatBuffer matrix = leanMatrix;
        matrix.clear();
        for (int index = 0; index < 16; index++) {
            matrix.put(index % 5 == 0 ? 1.0F : 0.0F);
        }
        matrix.put(5, cosine);
        matrix.put(6, sine);
        matrix.put(9, -sine);
        matrix.put(10, cosine);
        matrix.flip();
        GL11.glMultMatrix(matrix);
    }

    // Called from the tail of LOTRGuiMap.transformMapCoords. Must survive anything, so a bad point
    // is returned unchanged.
    public static float[] rotate(float[] point, LOTRGuiMap gui) {
        if (point == null || point.length < 2 || unrotatedDepth > 0) {
            return point;
        }
        try {
            float degrees = degreesOf(gui);
            float lean = leanOf(gui);
            if ((degrees == 0.0F && lean <= 0.0F) || !ensureReflection()) {
                return point;
            }
            float centerX = centerX();
            float centerY = centerY();
            rotateAbout(point, centerX, centerY, degrees);
            applyLean(point, centerX, centerY, leanScaleY(lean));
            return point;
        } catch (Throwable ignored) {
            return point;
        }
    }

    static float rotateAndProject(float[] point, LOTRGuiMap gui) {
        if (point == null || point.length < 2 || unrotatedDepth > 0) {
            return 1.0F;
        }
        try {
            float degrees = degreesOf(gui);
            float lean = leanOf(gui);
            if ((degrees == 0.0F && lean <= 0.0F) || !ensureReflection()) {
                return 1.0F;
            }
            float centerX = centerX();
            float centerY = centerY();
            rotateAbout(point, centerX, centerY, degrees);
            applyLean(point, centerX, centerY, leanScaleY(lean));
            return 1.0F;
        } catch (Throwable ignored) {
            return 1.0F;
        }
    }

    // LOTR adds mapXMin + mapWidth / 2 in integer maths, so this must too. Half a pixel off makes
    // the markers shiver while turning.
    private static float centerX() throws IllegalAccessException {
        return mapXMinField.getInt(null) + mapWidthField.getInt(null) / 2;
    }

    private static float centerY() throws IllegalAccessException {
        return mapYMinField.getInt(null) + mapHeightField.getInt(null) / 2;
    }

    static float leanOf(LOTRGuiMap gui) {
        if (LostTalesMapScene.isBackground(gui)) {
            return LostTalesMapScene.backgroundLean(gui);
        }
        return gui instanceof LostTalesLotrMapGui
                ? ((LostTalesLotrMapGui)gui).getMapLean() : 0.0F;
    }

    static float leanSine(LOTRGuiMap gui) {
        return (float)Math.sin(Math.toRadians(pitchDegrees(leanOf(gui))));
    }

    static float pitchDegrees(float lean) {
        return MAX_PITCH_DEGREES
                * Math.max(0.0F, Math.min(MAX_VISUAL_LEAN, lean));
    }

    static float leanScaleY(float lean) {
        float clamped = Math.max(0.0F,
                Math.min(MAX_VISUAL_LEAN, lean));
        if (clamped <= 0.0F) {
            return 1.0F;
        }
        return (float)Math.cos(Math.toRadians(pitchDegrees(clamped)));
    }

    static float maxCoverage(float width, float height) {
        return (float)Math.sqrt(width * width + height * height)
                * leanCoverage(MAX_VISUAL_LEAN);
    }

    static float leanCoverage(float lean) {
        float clamped = Math.max(0.0F,
                Math.min(MAX_VISUAL_LEAN, lean));
        if (clamped <= 0.0F) {
            return 1.0F;
        }
        return 1.0F / Math.max(MIN_ORTHOGRAPHIC_SCALE,
                leanScaleY(clamped));
    }

    static void applyLean(float[] point, float centerX, float centerY,
                          float scaleY) {
        float deltaY = point[1] - centerY;
        point[1] = centerY + deltaY * scaleY;
    }

    static void removeLean(float[] point, float centerX, float centerY,
                           float scaleY) {
        float projectedY = point[1] - centerY;
        point[1] = centerY + projectedY
                / Math.max(MIN_ORTHOGRAPHIC_SCALE, scaleY);
    }

    static void rotateAbout(
            float[] point, float centerX, float centerY, float degrees) {
        double radians = Math.toRadians(degrees);
        float cos = (float)Math.cos(radians);
        float sin = (float)Math.sin(radians);
        float deltaX = point[0] - centerX;
        float deltaY = point[1] - centerY;
        point[0] = centerX + deltaX * cos - deltaY * sin;
        point[1] = centerY + deltaX * sin + deltaY * cos;
    }

    // The exact inverse of the forward path, so placement, hit tests and drawing agree.
    static boolean screenToMapImage(
            LOTRGuiMap gui, float screenX, float screenY, float[] result) {
        if (gui == null || result == null || result.length < 2
                || !ensureReflection()) {
            return false;
        }
        try {
            float centerX = centerX();
            float centerY = centerY();
            result[0] = screenX;
            result[1] = screenY;
            float lean = leanOf(gui);
            removeLean(result, centerX, centerY, leanScaleY(lean));
            rotateAbout(result, centerX, centerY, -degreesOf(gui));
            float zoomScale = zoomScaleField.getFloat(gui);
            if (!(zoomScale > 0.0F)) {
                return false;
            }
            result[0] = posXField.getFloat(gui)
                    + (result[0] - centerX) / zoomScale;
            result[1] = posYField.getFloat(gui)
                    + (result[1] - centerY) / zoomScale;
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    static void rotateCameraDelta(float[] delta, float degrees) {
        if (delta == null || delta.length < 2 || degrees == 0.0F) {
            return;
        }
        float[] point = new float[] { delta[0], delta[1] };
        rotateAbout(point, 0.0F, 0.0F, -degrees);
        delta[0] = point[0];
        delta[1] = point[1];
    }

    static float clampToMapImage(float position, int imageSize) {
        if (imageSize <= 0) {
            // Not measured yet. Clamping to zero would pin the camera to the corner.
            return position;
        }
        return Math.max(0.0F, Math.min((float)imageSize, position));
    }

    static int mapImageWidth() {
        return LOTRGenLayerWorld.imageWidth;
    }

    static int mapImageHeight() {
        return LOTRGenLayerWorld.imageHeight;
    }

    static void rotatedCoverage(
            float width, float height, float degrees, float lean,
            float[] result) {
        if (degrees == 0.0F && lean <= 0.0F) {
            result[0] = width;
            result[1] = height;
            return;
        }
        float diagonal = (float)Math.sqrt(
                width * width + height * height) * leanCoverage(lean);
        result[0] = diagonal;
        result[1] = diagonal;
    }

    static void visibleCoverage(
            float width, float height, float degrees, float lean,
            float[] result) {
        if (result == null || result.length < 2) {
            return;
        }
        double radians = Math.toRadians(degrees);
        float cosine = Math.abs((float)Math.cos(radians));
        float sine = Math.abs((float)Math.sin(radians));
        float expansion = leanCoverage(lean);
        result[0] = (cosine * width + sine * height) * expansion;
        result[1] = (sine * width + cosine * height) * expansion;
    }

    private static synchronized boolean ensureReflection() {
        if (reflectionReady) {
            return true;
        }
        if (reflectionFailed) {
            return false;
        }
        try {
            mapXMinField = field("mapXMin");
            mapYMinField = field("mapYMin");
            mapWidthField = field("mapWidth");
            mapHeightField = field("mapHeight");
            posXField = field("posX");
            posYField = field("posY");
            zoomScaleField = field("zoomScale");
            reflectionReady = true;
            return true;
        } catch (Throwable ignored) {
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
