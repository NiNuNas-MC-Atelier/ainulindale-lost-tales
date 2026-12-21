package com.ninuna.losttales.client.camera;

public final class CameraPerspective {
    private CameraPerspective() {}

    public static int normalizeVanillaValue(
            int value, boolean overhaulEnabled) {
        return overhaulEnabled && value > 1 ? 0 : value;
    }
}
