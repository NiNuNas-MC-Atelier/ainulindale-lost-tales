package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesDisplayPixels;
import com.ninuna.losttales.gui.style.LostTalesUiWindowFrame;
import com.ninuna.losttales.gui.style.LostTalesUiFramedButton;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.MotionTransition;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;

public final class SnapPreview {
    static final float GLASS_SHARE = 0.5F;

    private String windowId;
    private final Track own = new Track();

    SnapPreview() {
        reset();
    }

    public static final class Pane {
        final double left;
        final double top;
        final double right;
        final double bottom;

        Pane(double left, double top, double right, double bottom) {
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }

        Pane toward(Pane to, double share) {
            return new Pane(this.left + (to.left - this.left) * share,
                    this.top + (to.top - this.top) * share,
                    this.right + (to.right - this.right) * share,
                    this.bottom + (to.bottom - this.bottom) * share);
        }

        Pane snapped() {
            return new Pane(LostTalesDisplayPixels.snap(this.left),
                    LostTalesDisplayPixels.snap(this.top),
                    LostTalesDisplayPixels.snap(this.right),
                    LostTalesDisplayPixels.snap(this.bottom));
        }
    }

    void aim(String windowId, Window.ScreenFill fill) {
        if (windowId == null) {
            reset();
            return;
        }
        if (!windowId.equals(this.windowId)) {
            reset();
            this.windowId = windowId;
        }
        this.own.aim(fill);
    }

    void release(boolean filled) {
        if (filled && this.own.isBound()) {
            this.own.land();
            return;
        }
        aim(this.windowId, Window.ScreenFill.NONE);
    }

    void reset() {
        this.windowId = null;
        this.own.reset();
    }

    public String windowId() {
        return this.windowId;
    }

    public Pane advance(Minecraft minecraft, WindowPlacement.Box window,
                 int screenWidth, int screenHeight) {
        if (this.windowId == null || window == null) {
            return null;
        }
        Pane pane = this.own.advance(minecraft, window, screenWidth,
                screenHeight, System.nanoTime());
        if (pane == null) {
            reset();
        }
        return pane;
    }

    public float opacity() {
        return this.own.opacity();
    }

    private static final class Track {
        private final MotionTransition shown =
                new MotionTransition(MotionIds.WINDOW_SNAP_PREVIEW);
        private final MotionTransition glide =
                new MotionTransition(MotionIds.WINDOW_SNAP_PREVIEW, true);
        private Window.ScreenFill legTo = Window.ScreenFill.NONE;
        private Pane legFrom;
        private Pane placed;
        private boolean landing;

        Track() {
            reset();
        }

        void aim(Window.ScreenFill fill) {
            Window.ScreenFill wanted = fill == null
                    ? Window.ScreenFill.NONE : fill;
            this.landing = false;
            if (!wanted.equals(this.legTo)) {
                this.legFrom = this.placed;
                this.legTo = wanted;
                this.glide.settle(false);
            }
        }

        boolean isBound() {
            return this.legTo != Window.ScreenFill.NONE;
        }

        void land() {
            this.landing = true;
        }

        void reset() {
            this.legTo = Window.ScreenFill.NONE;
            this.legFrom = null;
            this.placed = null;
            this.landing = false;
            this.shown.settle(false);
            this.glide.settle(true);
        }

        Pane advance(Minecraft minecraft, WindowPlacement.Box window,
                     int screenWidth, int screenHeight, long now) {
            boolean on = isBound() && !this.landing;
            float opacity = this.shown.advance(now, on);
            float share = this.glide.advance(now, true);
            if (!on && this.shown.isSettled() && opacity <= 0.0F) {
                reset();
                return null;
            }
            Pane own = new Pane(window.x, window.y, window.right(),
                    window.bottom());
            Pane from = this.legFrom == null ? own : this.legFrom;
            Pane to = own;
            if (isBound()) {
                WindowPlacement.Box fill = WindowPlacement.fillBounds(
                        this.legTo, minecraft, screenWidth, screenHeight);
                to = new Pane(fill.x, fill.y, fill.right(), fill.bottom());
            }
            this.placed = from.toward(to, share);
            return this.placed.snapped();
        }

        float opacity() {
            return this.shown.clamped();
        }
    }

    private static void fillGlass(float left, float top, float right,
                                  float bottom, List<LostTalesUiHitBox> holes,
                                  int argb) {
        float cursor = top;
        for (LostTalesUiHitBox hole : holes) {
            float holeLeft = (float)hole.left;
            float holeTop = (float)hole.top;
            float holeRight = (float)hole.right();
            float holeBottom = (float)hole.bottom();
            LostTalesUiInk.fillRect(left, cursor, right, holeTop,
                    argb);
            LostTalesUiInk.fillRect(left, holeTop, holeLeft,
                    holeBottom, argb);
            LostTalesUiInk.fillRect(holeRight, holeTop, right,
                    holeBottom, argb);
            LostTalesUiFramedButton.fillCorners(holeLeft, holeTop,
                    holeRight - holeLeft, holeBottom - holeTop, argb);
            cursor = holeBottom;
        }
        LostTalesUiInk.fillRect(left, cursor, right, bottom,
                argb);
    }

    public static void draw(Minecraft minecraft, Pane pane, float opacity) {
        draw(minecraft, pane, opacity,
                Collections.<LostTalesUiHitBox>emptyList());
    }

    public static void draw(Minecraft minecraft, Pane pane, float opacity,
                     List<LostTalesUiHitBox> holes) {
        if (minecraft == null || pane == null || opacity <= 0.0F) {
            return;
        }
        float left = (float)pane.left;
        float top = (float)pane.top;
        float right = (float)pane.right;
        float bottom = (float)pane.bottom;
        if (right - left < 2.0F || bottom - top < 2.0F) {
            return;
        }
        LostTalesUiHitBox standsIn = new LostTalesUiHitBox(left, top,
                right - left, bottom - top);
        WindowDrawing.cutBehind(standsIn, opacity);
        WindowDrawing.softenBehind(standsIn, opacity);
        float surfaceShare = opacity
                * WindowStyle.opacity(minecraft);
        fillGlass(left, top, right, bottom, holes,
                WindowStyle.surfaceArgb(GLASS_SHARE
                        * surfaceShare));
        LostTalesUiWindowFrame.drawSurface(left, top, right,
                bottom, WindowStyle.surfaceArgb(surfaceShare));
        LostTalesUiWindowFrame.drawEdges(left, top, right, bottom,
                Math.round(255.0F * Math.min(1.0F, opacity)));
    }
}
