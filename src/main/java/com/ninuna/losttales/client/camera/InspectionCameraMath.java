package com.ninuna.losttales.client.camera;

public final class InspectionCameraMath {

    public static final double MIN_DISTANCE = 0.6D;
    public static final double MAX_DISTANCE = 16.0D;

    private InspectionCameraMath() {}

    public static double distanceFor(double subjectHeight,
                                     double heightFraction,
                                     double verticalFovDegrees, double zoom) {
        double halfTangent = halfTangent(verticalFovDegrees);
        double fraction = heightFraction <= 0.0D ? 0.5D : heightFraction;
        double height = subjectHeight <= 0.0D ? 1.8D : subjectHeight;
        double magnification = zoom <= 0.0D ? 1.0D : zoom;
        double distance = height / (fraction * 2.0D * halfTangent) / magnification;
        return clamp(distance, MIN_DISTANCE, MAX_DISTANCE);
    }

    public static double sideOffsetFor(double distance,
                                       double verticalFovDegrees,
                                       double aspectRatio,
                                       double screenX) {
        double aspect = aspectRatio <= 0.0D ? 16.0D / 9.0D : aspectRatio;
        return -clampUnit(screenX) * distance
                * halfTangent(verticalFovDegrees) * aspect;
    }

    public static double verticalOffsetFor(double distance,
                                           double verticalFovDegrees,
                                           double screenY) {
        return -clampUnit(screenY) * distance * halfTangent(verticalFovDegrees);
    }

    public static double pivotDropBelowEye(double subjectHeight,
                                           double eyeHeightAboveFeet,
                                           double focus) {
        double height = subjectHeight <= 0.0D ? 1.8D : subjectHeight;
        double share = clamp(focus, 0.0D, 1.0D);
        return eyeHeightAboveFeet - height * share;
    }

    public static double screenX(double pixelX, double screenWidth) {
        return screenWidth <= 0.0D ? 0.0D : clampUnit(pixelX / screenWidth * 2.0D - 1.0D);
    }

    public static double screenY(double pixelY, double screenHeight) {
        return screenHeight <= 0.0D ? 0.0D : clampUnit(1.0D - pixelY / screenHeight * 2.0D);
    }

    private static double halfTangent(double verticalFovDegrees) {
        double fov = verticalFovDegrees;
        if (Double.isNaN(fov) || fov < 1.0D || fov > 179.0D) {
            fov = 70.0D;
        }
        return Math.tan(Math.toRadians(fov / 2.0D));
    }

    private static double clampUnit(double value) {
        return clamp(value, -1.0D, 1.0D);
    }

    private static double clamp(double value, double min, double max) {
        if (Double.isNaN(value)) {
            return min;
        }
        return value < min ? min : value > max ? max : value;
    }
}
