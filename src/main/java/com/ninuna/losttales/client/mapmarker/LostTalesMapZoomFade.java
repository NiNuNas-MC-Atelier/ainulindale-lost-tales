package com.ninuna.losttales.client.mapmarker;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
final class LostTalesMapZoomFade {
    static final float SOLID_OUTWARD_FRACTION = 0.75F;
    static final float CLEAR_OUTWARD_FRACTION = 0.99F;
    private static final float FADE_BIAS = 0.3F;
    static final float INTERACTIVE_ALPHA = 0.06F;

    private LostTalesMapZoomFade() {}

    static boolean isInteractive(float alpha) {
        return alpha >= INTERACTIVE_ALPHA;
    }

    static boolean isDrawable(float alpha) {
        return alpha > 0.0F;
    }

    static float progress(float zoomExp) {
        float solid = solidZoomExp();
        float clear = clearZoomExp();
        float span = solid - clear;
        if (!(span > 0.0F) || Float.isNaN(zoomExp)) {
            return 1.0F;
        }
        return clamp((zoomExp - clear) / span);
    }

    static float solidZoomExp() {
        return zoomExpAtOutwardFraction(SOLID_OUTWARD_FRACTION);
    }

    static float clearZoomExp() {
        return zoomExpAtOutwardFraction(CLEAR_OUTWARD_FRACTION);
    }

    private static float zoomExpAtOutwardFraction(float fraction) {
        float close = LostTalesLotrMapGui.SMOOTH_ZOOM_MAX;
        float wide = LostTalesLotrMapGui.SMOOTH_ZOOM_MIN;
        return close - (close - wide) * clamp(fraction);
    }

    static float alphaForProgress(float progress) {
        float eased = smoothstep(progress);
        float inverse = 1.0F - eased;
        float denominator = eased + FADE_BIAS * inverse;
        return denominator <= 0.0F
                ? 0.0F : eased / denominator;
    }

    static float alpha(float zoomExp) {
        return alphaForProgress(progress(zoomExp));
    }

    // LOTR's road pass works the alpha out from zoomExp inside one big method, so it's handed the
    // exponent that gives the alpha we want.
    static float nativeZoomExpForAlpha(float alpha) {
        return clamp(alpha) * NATIVE_FADE_SPAN + NATIVE_FADE_CLEAR_EXP;
    }

    // LOTR v36.15's own fade, alpha = (zoomExp + 3.3) / 2.2, read off its bytecode.
    // LostTalesClassTransformerTest covers it.
    private static final float NATIVE_FADE_CLEAR_EXP = -3.3F;
    private static final float NATIVE_FADE_SPAN = 2.2F;

    private static float smoothstep(float value) {
        float clamped = clamp(value);
        return clamped * clamped * (3.0F - 2.0F * clamped);
    }

    private static float clamp(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }
}
