package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesUiButton;
import com.ninuna.losttales.gui.style.LostTalesUiButtonMotion;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiFramedButton;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;

public final class BarLead {
    public static final int BUTTON_GAP = WindowStyle.BUTTON_GAP;
    public static final int IDENTITY_SIZE = LostTalesUiFramedButton.HEIGHT;

    public interface Face {
        int width();

        int height();

        void draw(float x, float y, int alpha);
    }

    public interface Voice {
        Face faceFor(WindowPage tab);

        boolean menuOutFor(WindowPage tab);
    }

    public static final class Fit {
        public final WindowPage tab;
        public final String label;
        public final int iconLeft;
        public final int labelLeft;
        public final int labelWidth;
        public final int labelRoom;
        public final int frameLeft;
        public final int frameRight;
        public final int identityLeft;
        public final int right;

        Fit(WindowPage tab, String label, int iconLeft, int labelLeft,
            int labelWidth, int labelRoom, int frameLeft, int frameRight) {
            this.tab = tab;
            this.label = label;
            this.iconLeft = iconLeft;
            this.labelLeft = labelLeft;
            this.labelWidth = labelWidth;
            this.labelRoom = labelRoom;
            this.frameLeft = frameLeft;
            this.frameRight = frameRight;
            this.identityLeft = frameRight + BUTTON_GAP;
            this.right = this.identityLeft + IDENTITY_SIZE;
        }

        public boolean onTab(double x, double y, int top) {
            return LostTalesUiHitBox.contains(x, y, this.frameLeft, top,
                    this.frameRight - this.frameLeft,
                    LostTalesUiFramedButton.HEIGHT);
        }

        public boolean onIdentity(double x, double y, int top) {
            return LostTalesUiHitBox.contains(x, y, this.identityLeft, top,
                    IDENTITY_SIZE, IDENTITY_SIZE);
        }
    }

    // The face never tilts, since a tilted face looks like a mistake.
    private final LostTalesUiButtonMotion identityMotion =
            new LostTalesUiButtonMotion(LostTalesUiButtonMotion.Character.LIFT);
    private static final LostTalesUiButtonMotion RESTING =
            new LostTalesUiButtonMotion(LostTalesUiButtonMotion.Character.LIFT);
    private float tabLit;
    private final LostTalesUiCutName.Slide nameSlide =
            new LostTalesUiCutName.Slide();
    private long nanos;

    public static int wholeWidth(WindowPage tab, WindowBar.Measure measure) {
        return tabFrameWidth(tab, measure, Integer.MAX_VALUE) + BUTTON_GAP
                + IDENTITY_SIZE;
    }

    public static int leastWidth(WindowPage tab, WindowBar.Measure measure) {
        return tabFrameWidth(tab, measure, 0) + BUTTON_GAP + IDENTITY_SIZE;
    }

    public static Fit fit(WindowPage tab, int left, int width,
                          WindowBar.Measure measure) {
        String label = tab == null ? "" : tab.title();
        boolean icon = tab != null && tab.hasIcon();
        int labelWidth = measure.width(label);
        int iconLeft = left + LostTalesUiFramedButton.WIDE_INSET;
        int iconRight = icon ? iconLeft + TabIcons.SIZE : iconLeft;
        int gap = icon ? TabIcons.GAP : 0;
        int frameWidth = tabFrameWidth(tab, measure,
                width - BUTTON_GAP - IDENTITY_SIZE);
        int whole = tabFrameWidth(tab, measure, Integer.MAX_VALUE);
        int labelRoom = frameWidth >= whole ? labelWidth
                : Math.max(0, frameWidth - 2 * LostTalesUiFramedButton.WIDE_INSET
                        - TabIcons.SIZE - gap);
        return new Fit(tab, label, icon ? iconLeft : -1, iconRight + gap,
                labelWidth, labelRoom, left, left + frameWidth);
    }

    private static int tabFrameWidth(WindowPage tab, WindowBar.Measure measure,
                                     int room) {
        boolean icon = tab != null && tab.hasIcon();
        int labelWidth = tab == null ? 0 : measure.width(tab.title());
        int inset = 2 * LostTalesUiFramedButton.WIDE_INSET;
        int whole = inset + (icon ? TabIcons.SIZE + TabIcons.GAP : 0)
                + Math.max(0, labelWidth - 1);
        if (!icon) {
            return whole;
        }
        return Math.max(inset + TabIcons.SIZE, Math.min(whole, room));
    }

    public void advanceTab(Fit fit, boolean pointed) {
        long now = System.nanoTime();
        double elapsed = this.nanos == 0L ? 0.0D : (now - this.nanos) / 1.0E9D;
        this.nanos = now;
        this.tabLit = WindowStyle.hoverFade(this.tabLit, pointed, elapsed);
        this.nameSlide.step(pointed && fit.labelRoom > 0,
                LostTalesUiCutName.overflow(fit.labelWidth, fit.labelRoom),
                elapsed);
    }

    public void drawTab(Minecraft minecraft, FontRenderer font, Fit fit,
                        int frameTop, int textTop, int surfaceAlpha,
                        int alpha) {
        drawTab(minecraft, font, fit, frameTop, textTop, this.tabLit,
                this.nameSlide.offset(), surfaceAlpha, alpha);
    }

    public static void drawTabAtRest(Minecraft minecraft, FontRenderer font,
                                     Fit fit, int frameTop, int textTop,
                                     int surfaceAlpha, int alpha) {
        drawTab(minecraft, font, fit, frameTop, textTop, 0.0F, 0.0F,
                surfaceAlpha, alpha);
    }

    private static void drawTab(Minecraft minecraft, FontRenderer font, Fit fit,
                                int frameTop, int textTop, float lit,
                                float slide, int surfaceAlpha, int alpha) {
        int frameWidth = fit.frameRight - fit.frameLeft;
        LostTalesUiFramedButton.drawSurface(fit.frameLeft, frameTop, frameWidth,
                LostTalesUiFramedButton.HEIGHT, lit, surfaceAlpha);
        if (fit.iconLeft >= 0 && fit.tab != null) {
            LostTalesUiInk.beginContent();
            fit.tab.drawIcon(minecraft, fit.iconLeft,
                    frameTop + LostTalesUiFramedButton.INSET, alpha,
                    TabMark.NONE);
        }
        if (fit.labelRoom > 0 && fit.tab != null) {
            drawLabel(font, fit, textTop, lit, slide, alpha);
        }
        LostTalesUiFramedButton.drawInk(fit.frameLeft, frameTop, frameWidth,
                LostTalesUiFramedButton.HEIGHT, lit, alpha);
    }

    private static void drawLabel(FontRenderer font, Fit fit, int textTop,
                                  float lit, float slide, int alpha) {
        String text = fit.tab.isReadOnly() ? "§o" + fit.label : fit.label;
        int color = LostTalesUiInk.blend(fit.tab.tone(), LostTalesUiInk.IVORY,
                lit);
        LostTalesUiCutName.drawTextSlid(font, text, fit.labelLeft, textTop,
                fit.labelRoom, color, alpha, slide);
    }

    public void advanceIdentity(boolean pointed, boolean menuOut,
                                boolean pressed) {
        this.identityMotion.advance(System.nanoTime(), pointed || menuOut,
                pointed, pressed);
    }

    public void drawIdentity(Fit fit, int top, Face face, int surfaceAlpha,
                             int alpha) {
        drawIdentity(fit, top, face, face == null ? RESTING
                : this.identityMotion, surfaceAlpha, alpha);
    }

    public static void drawIdentityAtRest(Fit fit, int top, Face face,
                                          int surfaceAlpha, int alpha) {
        drawIdentity(fit, top, face, RESTING, surfaceAlpha, alpha);
    }

    private static void drawIdentity(Fit fit, int top, Face face,
                                     LostTalesUiButtonMotion motion,
                                     int surfaceAlpha, int alpha) {
        float lit = motion.lit();
        int left = fit.identityLeft;
        LostTalesUiFramedButton.drawSurface(left, top, IDENTITY_SIZE,
                IDENTITY_SIZE, lit, surfaceAlpha);
        if (face != null) {
            float x = left + (IDENTITY_SIZE - face.width()) / 2;
            float y = top + (IDENTITY_SIZE - face.height()) / 2;
            LostTalesUiInk.beginContent();
            LostTalesUiButton.beginPose(motion, x, y, face.width(),
                    face.height());
            try {
                face.draw(x, y, alpha);
            } finally {
                LostTalesUiButton.endPose();
            }
        }
        LostTalesUiFramedButton.drawInk(left, top, IDENTITY_SIZE,
                IDENTITY_SIZE, lit, alpha);
    }
}
