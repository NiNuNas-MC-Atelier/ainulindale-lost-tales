package com.ninuna.losttales.gui.style;

import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.Motions;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

public final class LostTalesUiCutName {
    static final int MOST_FOLLOWED = 16;
    static final long FORGET_NANOS = 250000000L;
    static final long HOLD_NANOS = 50000000L;
    private static final float FIT_EPSILON = 1.0E-3F;

    private static final List<Followed> FOLLOWED =
            new ArrayList<Followed>(MOST_FOLLOWED);
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);

    private LostTalesUiCutName() {}

    public static boolean isCut(float width, float room) {
        return width > room + FIT_EPSILON;
    }

    public static int overflow(float width, float room) {
        return isCut(width, room)
                ? (int)Math.ceil(width - Math.max(0.0F, room) - FIT_EPSILON) : 0;
    }

    public static float shownWidth(float width, float room) {
        return Math.max(0.0F, Math.min(width, room));
    }

    public static float fadeDepth(float room) {
        return LostTalesUiFading.sideFadeDepth(room);
    }

    public static float startFade(float slid, float depth) {
        return LostTalesUiFading.sideFadeStrength(slid, depth);
    }

    public static float endFade(float width, float room, float slid,
                                float depth) {
        return LostTalesUiFading.sideFadeStrength(width - slid - room, depth);
    }

    public static double slideOffset(double restedSeconds, int overflowPx) {
        double speed = Motions.speed();
        double pxPerSecond = Motions.reduced() ? Double.POSITIVE_INFINITY
                : Motions.param(MotionIds.WINDOW_TAB_MARQUEE, "speed", 20.0F)
                        * speed;
        return slideOffset(restedSeconds, overflowPx,
                Motions.nanos(MotionIds.WINDOW_TAB_MARQUEE) / 1.0E9D,
                pxPerSecond, Motions.param(MotionIds.WINDOW_TAB_MARQUEE,
                        "pause", 800.0F) / 1000.0D / speed);
    }

    static double slideOffset(double restedSeconds, int overflowPx,
                              double delaySeconds, double pxPerSecond,
                              double pauseSeconds) {
        if (overflowPx <= 0) {
            return 0.0D;
        }
        double time = restedSeconds - delaySeconds;
        if (time <= 0.0D) {
            return 0.0D;
        }
        double slide = pxPerSecond > 0.0D ? overflowPx / pxPerSecond : 0.0D;
        double cycle = 2.0D * (slide + pauseSeconds);
        if (cycle <= 0.0D) {
            return 0.0D;
        }
        double phase = time % cycle;
        if (phase < slide) {
            return phase * pxPerSecond;
        }
        if (phase < slide + pauseSeconds) {
            return overflowPx;
        }
        if (phase < 2.0D * slide + pauseSeconds) {
            return overflowPx - (phase - slide - pauseSeconds) * pxPerSecond;
        }
        return 0.0D;
    }

    // The last display pixel is snapped to, since an exponential tail looks like stepping.
    public static float glideHome(float current, double elapsedSeconds) {
        float value = (float)Motions.followTravel(
                MotionIds.WINDOW_MARQUEE_RETURN, current, 0.0D,
                elapsedSeconds);
        return Math.abs(value) < displayStep() ? 0.0F : value;
    }

    private static double displayStep() {
        return 1.0D / LostTalesDisplayPixels.scaleFactor();
    }

    public static final class Slide {
        private double restedSeconds;
        private float offset;
        private long nanos;

        public float advance(boolean rested, int overflowPx, long now) {
            double elapsed = this.nanos == 0L ? 0.0D
                    : Math.max(0.0D, (now - this.nanos) / 1.0E9D);
            this.nanos = now;
            return step(rested, overflowPx, elapsed);
        }

        public float step(boolean rested, int overflowPx,
                          double elapsedSeconds) {
            if (rested && overflowPx > 0 && Motions.enabled()) {
                this.restedSeconds += elapsedSeconds;
                this.offset = (float)Math.min(overflowPx,
                        slideOffset(this.restedSeconds, overflowPx));
            } else {
                this.restedSeconds = 0.0D;
                this.offset = glideHome(this.offset, elapsedSeconds);
            }
            return this.offset;
        }

        public float offset() {
            return this.offset;
        }

        public void reset() {
            this.restedSeconds = 0.0D;
            this.offset = 0.0F;
        }

        long lastNanos() {
            return this.nanos;
        }
    }

    public static float slideOf(Object owner, Object key, boolean rested,
                                int overflowPx) {
        return slideOf(owner, key, rested, overflowPx, System.nanoTime());
    }

    static float slideOf(Object owner, Object key, boolean rested,
                         int overflowPx, long now) {
        forgetStale(now);
        Followed followed = find(owner, key);
        if (followed == null) {
            if (!rested || overflowPx <= 0 || owner == null
                    || !Motions.enabled()) {
                return 0.0F;
            }
            if (FOLLOWED.size() >= MOST_FOLLOWED) {
                FOLLOWED.remove(0);
            }
            followed = new Followed(owner, key);
            FOLLOWED.add(followed);
        }
        if (rested) {
            followed.restedNanos = now;
        } else if (now - followed.restedNanos < HOLD_NANOS) {
            return followed.slide.offset();
        }
        float offset = followed.slide.advance(rested, overflowPx, now);
        if (!rested && offset <= 0.0F) {
            FOLLOWED.remove(followed);
        }
        return offset;
    }

    public static void forgetAll() {
        FOLLOWED.clear();
    }

    static int followedCount() {
        return FOLLOWED.size();
    }

    private static Followed find(Object owner, Object key) {
        if (owner == null) {
            return null;
        }
        for (int index = 0; index < FOLLOWED.size(); index++) {
            Followed followed = FOLLOWED.get(index);
            if (followed.owner == owner && (followed.key == null ? key == null
                    : followed.key.equals(key))) {
                return followed;
            }
        }
        return null;
    }

    private static void forgetStale(long now) {
        for (int index = FOLLOWED.size() - 1; index >= 0; index--) {
            if (now - FOLLOWED.get(index).slide.lastNanos() > FORGET_NANOS) {
                FOLLOWED.remove(index);
            }
        }
    }

    private static final class Followed {
        final Object owner;
        final Object key;
        final Slide slide = new Slide();
        long restedNanos;

        Followed(Object owner, Object key) {
            this.owner = owner;
            this.key = key;
        }
    }

    public static void drawText(FontRenderer font, String text, float x,
                                int y, float room, int rgb, int alpha) {
        drawTextSlid(font, text, x, y, room, rgb, alpha, 0.0F);
    }

    public static void drawText(FontRenderer font, String text, float x,
                                int y, float room, int rgb, int alpha,
                                Object owner, Object key, boolean rested) {
        if (font == null || text == null) {
            return;
        }
        int width = font.getStringWidth(text);
        float slide = isCut(width, room)
                ? slideOf(owner, key, rested, overflow(width, room)) : 0.0F;
        drawTextSlid(font, text, x, y, room, rgb, alpha, slide);
    }

    public static void drawTextSlid(final FontRenderer font, final String text,
                                    final float x, final int y, float room,
                                    final int rgb, final int alpha,
                                    float slide) {
        if (font == null || text == null
                || alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        draw(x, font.getStringWidth(text), room, slide,
                new LostTalesUiFading.FadingPainter() {
                    @Override
                    public void paint(float share) {
                        drawInkText(font, text, x, y, rgb,
                                Math.round(alpha * share));
                    }
                });
    }

    public static void drawShadowed(FontRenderer font, String text, float x,
                                    int y, float room, int argb) {
        drawShadowedSlid(font, text, x, y, room, argb, 0.0F);
    }

    public static void drawShadowed(FontRenderer font, String text, float x,
                                    int y, float room, int argb, Object owner,
                                    Object key, boolean rested) {
        if (font == null || text == null) {
            return;
        }
        int width = font.getStringWidth(text);
        float slide = isCut(width, room)
                ? slideOf(owner, key, rested, overflow(width, room)) : 0.0F;
        drawShadowedSlid(font, text, x, y, room, argb, slide);
    }

    private static void drawShadowedSlid(final FontRenderer font,
                                         final String text, final float x,
                                         final int y, float room,
                                         final int argb, float slide) {
        if (font == null || text == null) {
            return;
        }
        final int alpha = (argb >>> 24) == 0 ? 255 : argb >>> 24;
        draw(x, font.getStringWidth(text), room, slide,
                new LostTalesUiFading.FadingPainter() {
                    @Override
                    public void paint(float share) {
                        drawShadowedText(font, text, x, y, argb,
                                Math.round(alpha * share));
                    }
                });
    }

    public static void draw(float x, float width, float room, float slide,
                            final LostTalesUiFading.FadingPainter painter) {
        if (painter == null || !(room > 0.0F)) {
            return;
        }
        if (!isCut(width, room)) {
            painter.paint(1.0F);
            return;
        }
        final float slid = snappedSlide(slide, overflow(width, room));
        float depth = fadeDepth(room);
        LostTalesUiFading.drawFadingLocal(Minecraft.getMinecraft(), x,
                x + room, depth, startFade(slid, depth),
                endFade(width, room, slid, depth),
                slid == 0.0F ? painter : new LostTalesUiFading.FadingPainter() {
                    @Override
                    public void paint(float share) {
                        GL11.glPushMatrix();
                        try {
                            GL11.glTranslatef(-slid, 0.0F, 0.0F);
                            painter.paint(share);
                        } finally {
                            GL11.glPopMatrix();
                        }
                    }
                });
    }

    private static float snappedSlide(float slide, int overflowPx) {
        if (!(slide > 0.0F)) {
            return 0.0F;
        }
        float held = Math.min(slide, overflowPx);
        MATRIX.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
        double perUnit = MATRIX.get(0) * (double)LostTalesDisplayPixels.scaleFactor();
        return perUnit > 0.0D ? (float)(Math.round(held * perUnit) / perUnit)
                : held;
    }

    private static void drawInkText(FontRenderer font, String text, float x,
                                    int y, int rgb, int alpha) {
        if (alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        int whole = (int)Math.floor(x);
        float fraction = x - whole;
        if (fraction == 0.0F) {
            LostTalesUiInk.drawText(font, text, whole, y, rgb, alpha);
            return;
        }
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(fraction, 0.0F, 0.0F);
            LostTalesUiInk.drawText(font, text, whole, y, rgb, alpha);
        } finally {
            GL11.glPopMatrix();
        }
    }

    // Fading text is drawn as one picture with its shadow, so the shadow doesn't show through the
    // strokes.
    private static void drawShadowedText(final FontRenderer font,
                                         final String text, float x,
                                         final int y, int argb, int alpha) {
        if (alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        final int color = alpha << 24 | argb & 0xFFFFFF;
        final int whole = (int)Math.floor(x);
        float fraction = x - whole;
        LostTalesUiInk.beginContent();
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(fraction, 0.0F, 0.0F);
            if (alpha >= 255) {
                font.drawStringWithShadow(text, whole, y, color);
                return;
            }
            // Vanilla's shadow: the colour at a quarter.
            final int shadow = (color & 0xFCFCFC) >> 2 | color & 0xFF000000;
            LostTalesUiFlatLayers.draw(alpha, whole, y,
                    whole + font.getStringWidth(text) + 1,
                    y + font.FONT_HEIGHT + 1,
                    new LostTalesUiFlatLayers.Layers() {
                        @Override
                        public void draw() {
                            font.drawString(text, whole + 1, y + 1, shadow);
                            LostTalesUiFlatLayers.nextLayer();
                            font.drawString(text, whole, y, color);
                        }
                    });
        } finally {
            GL11.glPopMatrix();
        }
    }
}
