package com.ninuna.losttales.client.camera;

public enum StageShot {

    FULL_FRONT(0.0F, 1.0F, 0.5F),
    UPPER_FRONT(0.0F, 2.1F, 0.74F),
    FULL_BACK(180.0F, 1.0F, 0.5F);

    private final float yaw;
    private final float zoom;
    private final float focus;

    StageShot(float yaw, float zoom, float focus) {
        this.yaw = yaw;
        this.zoom = zoom;
        this.focus = focus;
    }

    public float getYaw() {
        return this.yaw;
    }

    public float getZoom() {
        return this.zoom;
    }

    public float getFocus() {
        return this.focus;
    }
}
