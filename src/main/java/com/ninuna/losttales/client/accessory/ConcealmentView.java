package com.ninuna.losttales.client.accessory;

public enum ConcealmentView {
    SHOWN,
    SHADE,
    HIDDEN;

    public static final float SHADE_ALPHA = 0.25F;

    public static ConcealmentView of(boolean concealed, boolean viewerIsWearer,
                                     boolean shadeDrawable) {
        if (!concealed) {
            return SHOWN;
        }
        return viewerIsWearer && shadeDrawable ? SHADE : HIDDEN;
    }
}
