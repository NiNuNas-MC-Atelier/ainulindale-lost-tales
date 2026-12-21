package com.ninuna.losttales.client.window;

public final class WorldPageReach {
    public enum Leave {
        OTHER_WORLD("world"),
        TOO_FAR("far"),
        GONE("gone");

        public final String id;

        Leave(String id) {
            this.id = id;
        }

        public String messageKey(String family) {
            return "gui.losttales." + family + ".left." + this.id;
        }
    }

    private WorldPageReach() {}

    public static Leave check(int playerDimension, double feetX,
                              double feetY, double feetZ, int dimension,
                              int x, int y, int z, boolean standing,
                              double reachSq) {
        if (playerDimension != dimension) {
            return Leave.OTHER_WORLD;
        }
        double dx = feetX - (x + 0.5D);
        double dy = feetY - (y + 0.5D);
        double dz = feetZ - (z + 0.5D);
        if (dx * dx + dy * dy + dz * dz > reachSq) {
            return Leave.TOO_FAR;
        }
        return standing ? null : Leave.GONE;
    }
}
