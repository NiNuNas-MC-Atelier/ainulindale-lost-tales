package com.ninuna.losttales.gui.style;

import net.minecraft.client.gui.Gui;

public final class LostTalesUiCaret {
    public static final int WIDTH = 1;
    public static final int HEIGHT = 10;
    public static final long LIT_MILLIS = 530L;

    private LostTalesUiCaret() {}

    public static int topFor(int textTop) {
        return textTop - 1;
    }

    public static boolean isLit(long sinceNanos, long nowNanos) {
        long elapsed = (nowNanos - sinceNanos) / 1000000L;
        return elapsed < 0L || elapsed % (2L * LIT_MILLIS) < LIT_MILLIS;
    }

    public static void drawBar(int x, int top, int height, int alpha) {
        if (alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        Gui.drawRect(x, top, x + WIDTH, top + height,
                LostTalesUiInk.argb(LostTalesUiInk.IVORY, alpha));
        LostTalesUiInk.beginContent();
    }

    public static void drawShadow(int x, int top, int height, int alpha) {
        int shadow = LostTalesUiInk.shadowAlpha(alpha);
        if (shadow < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        int left = x + LostTalesUiInk.SHADOW_OFFSET;
        int shadowTop = top + LostTalesUiInk.SHADOW_OFFSET;
        Gui.drawRect(left, shadowTop, left + WIDTH, shadowTop + height,
                LostTalesUiInk.argb(LostTalesUiInk.SHADOW, shadow));
        LostTalesUiInk.beginContent();
    }
}
