package com.ninuna.losttales.quest;

import com.ninuna.losttales.util.LostTalesDimensionHelper;
import java.util.Map;

public final class LostTalesQuestParams {
    public static final String TAKE = "take";
    public static final String BOARD = "board";

    private LostTalesQuestParams() {}

    public static String value(Map<String, String> params, String key) {
        String value = params == null ? null : params.get(key);
        return value == null ? "" : value.trim();
    }

    public static int parseInt(String value, int fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException notANumber) {
            return fallback;
        }
    }

    public static double parseDouble(String value, double fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException notANumber) {
            return fallback;
        }
    }

    public static Double parseNumber(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Double.valueOf(value.trim());
        } catch (NumberFormatException notANumber) {
            return null;
        }
    }

    // x, y and z, in the dimension named (a number or a name like lotr:middle_earth), otherwise
    // this one. Null when a coordinate is blank or not a number.
    public static Location location(Map<String, String> params, int here) {
        Double x = parseNumber(value(params, "x"));
        Double y = parseNumber(value(params, "y"));
        Double z = parseNumber(value(params, "z"));
        if (x == null || y == null || z == null) {
            return null;
        }
        return new Location(LostTalesDimensionHelper.parseDimensionId(
                        value(params, "dimension"), here),
                x.doubleValue(), y.doubleValue(), z.doubleValue());
    }

    public static boolean namesPlace(Map<String, String> params) {
        return value(params, "marker").length() > 0 || value(params, "x").length() > 0
                || value(params, "y").length() > 0 || value(params, "z").length() > 0;
    }

    public static boolean isWithin(Location place, int dimension, double x, double y,
                                   double z, double radius) {
        if (place == null || radius <= 0.0D || dimension != place.getDimensionId()) {
            return false;
        }
        double dx = x - place.getX();
        double dy = y - place.getY();
        double dz = z - place.getZ();
        return dx * dx + dy * dy + dz * dz <= radius * radius;
    }

    public static final class Location {
        private final int dimensionId;
        private final double x;
        private final double y;
        private final double z;

        Location(int dimensionId, double x, double y, double z) {
            this.dimensionId = dimensionId;
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public int getDimensionId() {
            return this.dimensionId;
        }

        public double getX() {
            return this.x;
        }

        public double getY() {
            return this.y;
        }

        public double getZ() {
            return this.z;
        }
    }
}
