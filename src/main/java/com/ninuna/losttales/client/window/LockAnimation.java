package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesUiFlatLayers;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.client.gui.animation.LostTalesGuiEasing;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.client.render.LostTalesSilhouetteRenderState;
import org.lwjgl.opengl.GL11;

final class LockAnimation {
    private static final int[][] FRAMES = {
            {0, 59, 9, 7}, {0, 67, 9, 6}, {0, 74, 8, 7}, {0, 82, 7, 8},
            {0, 91, 6, 8}, {0, 100, 5, 8}, {10, 100, 5, 8}, {10, 91, 5, 8},
            {10, 82, 5, 8}, {10, 74, 5, 7}, {10, 67, 5, 6}, {10, 59, 5, 7}};

    private float hoverFade;
    private long hoverFadeNanos;

    private static final int RESTING_U = 61;
    private static final int OPEN_HOVER_U = 77;
    private static final int SHUT_HOVER_U = 93;

    private static final int POSE_ROOM = 3;

    static final int WIDTH = 9;
    static final int HEIGHT = 8;
    static final int SHUT_WIDTH = FRAMES[FRAMES.length - 1][2];
    static final int SHUT_HEIGHT = FRAMES[FRAMES.length - 1][3];

    private static final long TURN_ANTICIPATE_NANOS = 55000000L;
    private static final long TURN_ACTION_NANOS = 130000000L;
    private static final long TURN_SETTLE_NANOS = 230000000L;
    private static final long STALE_AFTER_NANOS = 400000000L;
    private static final float SHADOW_LAG = 0.55F;
    private static final float SHADOW_ROTATION_SHARE = 0.6F;

    private float swing;
    private float turnFrom;
    private float turnTo;
    private float direction;
    private long turnStartedNanos;
    private boolean previouslyLocked;
    private boolean seen;
    private long lastSeenNanos;

    void draw(final int x, final int top, boolean locked, boolean hovered,
              final int alpha) {
        final Pose pose = advance(locked, hovered, System.nanoTime());
        final int frame = Math.round((FRAMES.length - 1) * this.swing);
        final int lit = Math.round(alpha * this.hoverFade);
        final int shut = Math.round(lit * this.swing);
        LostTalesUiFlatLayers.drawFlat(x - POSE_ROOM, top - POSE_ROOM,
                x + WIDTH + POSE_ROOM, top + HEIGHT + POSE_ROOM,
                new LostTalesUiFlatLayers.Layers() {
                    @Override
                    public void draw() {
                        drawLockShadow(pose, frame, x, top, alpha);
                        LostTalesUiFlatLayers.nextLayer();
                        drawLock(pose, frame, x, top, alpha, lit, shut);
                    }
                });
    }

    private static void drawLockShadow(Pose pose, int frame, int x, int top,
                                       int alpha) {
        int shadowAlpha = LostTalesUiInk.shadowAlpha(alpha);
        if (shadowAlpha <= 0) {
            return;
        }
        LostTalesSilhouetteRenderState.begin(LostTalesUiInk.SHADOW);
        try {
            begin(pose, x, top, true);
            try {
                drawFrame(frame, RESTING_U, x, top, shadowAlpha);
            } finally {
                end();
            }
        } finally {
            LostTalesSilhouetteRenderState.end();
        }
    }

    private static void drawLock(Pose pose, int frame, int x, int top,
                                 int alpha, int lit, int shut) {
        begin(pose, x, top, false);
        try {
            if (lit < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
                drawFrame(frame, RESTING_U, x, top, alpha);
                return;
            }
            drawFrameSplit(frame, RESTING_U, x, top, alpha, alpha - lit);
            drawFrameSplit(frame, OPEN_HOVER_U, x, top, lit, lit - shut);
            drawFrame(frame, SHUT_HOVER_U, x, top, shut);
        } finally {
            end();
        }
    }

    private static void begin(Pose pose, int x, int top, boolean shadow) {
        float pivotX = x + SHUT_WIDTH / 2.0F;
        float pivotY = top + HEIGHT;
        GL11.glPushMatrix();
        GL11.glTranslatef(
                pose.offsetX + (shadow ? pose.shadowOffsetX : 0.0F),
                pose.offsetY + (shadow ? pose.shadowOffsetY : 0.0F), 0.0F);
        GL11.glTranslatef(pivotX, pivotY, 0.0F);
        GL11.glRotatef(pose.rotationDegrees
                * (shadow ? SHADOW_ROTATION_SHARE : 1.0F), 0.0F, 0.0F, 1.0F);
        GL11.glScalef(pose.scaleX, pose.scaleY, 1.0F);
        GL11.glTranslatef(-pivotX, -pivotY, 0.0F);
    }

    private static void end() {
        GL11.glPopMatrix();
    }

    private static void drawFrame(int frame, int block, float x, float top,
                                  int alpha) {
        int[] cell = FRAMES[Math.max(0, Math.min(FRAMES.length - 1, frame))];
        LostTalesUiSheet.draw(block + cell[0], cell[1], cell[2], cell[3], x,
                top + HEIGHT - cell[3], alpha);
    }

    private static void drawFrameSplit(int frame, int block, float x,
                                       float top, int ink, int hollow) {
        int[] cell = FRAMES[Math.max(0, Math.min(FRAMES.length - 1, frame))];
        LostTalesUiSheet.drawSplit(block + cell[0], cell[1], cell[2], cell[3],
                x, top + HEIGHT - cell[3], ink, hollow);
    }

    private Pose advance(boolean locked, boolean hovered, long nowNanos) {
        if (this.seen && nowNanos - this.lastSeenNanos > STALE_AFTER_NANOS) {
            this.turnStartedNanos = 0L;
            this.swing = locked ? 1.0F : 0.0F;
        }
        this.lastSeenNanos = nowNanos;
        if (!this.seen) {
            this.seen = true;
            this.swing = locked ? 1.0F : 0.0F;
            this.previouslyLocked = locked;
        }
        if (locked != this.previouslyLocked) {
            this.previouslyLocked = locked;
            this.turnFrom = this.swing;
            this.turnTo = locked ? 1.0F : 0.0F;
            this.direction = locked ? 1.0F : -1.0F;
            this.turnStartedNanos = nowNanos;
        }
        double sinceDrawn = this.hoverFadeNanos == 0L ? 0.0D
                : (nowNanos - this.hoverFadeNanos) / 1.0E9D;
        this.hoverFadeNanos = nowNanos;
        this.hoverFade = WindowStyle.hoverFade(this.hoverFade,
                hovered, sinceDrawn);
        if (!Motions.flourishes()) {
            this.turnStartedNanos = 0L;
            this.swing = locked ? 1.0F : 0.0F;
            return pose(0.0F, 0.0F, 0.0F, 1.0F, 1.0F);
        }
        if (this.turnStartedNanos != 0L) {
            long elapsed = Motions.paced(nowNanos - this.turnStartedNanos);
            if (elapsed < TURN_ANTICIPATE_NANOS + TURN_ACTION_NANOS
                    + TURN_SETTLE_NANOS) {
                return turnPose(elapsed);
            }
            this.turnStartedNanos = 0L;
            this.swing = this.turnTo;
        }
        return pose(0.0F, 0.0F, 0.0F, 1.0F, 1.0F);
    }

    private Pose turnPose(long elapsedNanos) {
        float lean = this.direction;
        if (elapsedNanos < TURN_ANTICIPATE_NANOS) {
            float progress = LostTalesGuiEasing.easeOutCubic(
                    (float)elapsedNanos / (float)TURN_ANTICIPATE_NANOS);
            this.swing = this.turnFrom;
            return pose(-0.30F * lean * progress, -0.45F * progress,
                    -1.7F * lean * progress,
                    1.0F - 0.035F * progress, 1.0F + 0.055F * progress);
        }
        long afterWindUp = elapsedNanos - TURN_ANTICIPATE_NANOS;
        if (afterWindUp < TURN_ACTION_NANOS) {
            float progress = LostTalesGuiEasing.easeOutCubic(
                    (float)afterWindUp / (float)TURN_ACTION_NANOS);
            this.swing = this.turnFrom
                    + (this.turnTo - this.turnFrom) * progress;
            return pose(lerp(-0.30F * lean, 0.50F * lean, progress),
                    lerp(-0.45F, 0.40F, progress),
                    lerp(-1.7F * lean, 2.1F * lean, progress),
                    lerp(0.965F, 1.065F, progress),
                    lerp(1.055F, 0.915F, progress));
        }
        float progress = (float)(afterWindUp - TURN_ACTION_NANOS)
                / (float)TURN_SETTLE_NANOS;
        this.swing = this.turnTo;
        float decay = (float)Math.exp(-4.6F * progress);
        float ring = decay * (float)Math.cos(progress * Math.PI * 2.4D);
        return pose(0.50F * lean * ring, 0.40F * ring, 2.1F * lean * ring,
                1.0F + 0.065F * ring, 1.0F - 0.085F * ring);
    }

    private static Pose pose(float offsetX, float offsetY,
                             float rotationDegrees, float scaleX,
                             float scaleY) {
        return new Pose(offsetX, offsetY, rotationDegrees, scaleX, scaleY,
                LostTalesUiInk.SHADOW_OFFSET
                        - offsetX * SHADOW_LAG,
                LostTalesUiInk.SHADOW_OFFSET
                        - offsetY * SHADOW_LAG);
    }

    private static float lerp(float from, float to, float progress) {
        return from + (to - from) * progress;
    }

    private static final class Pose {
        private final float offsetX;
        private final float offsetY;
        private final float rotationDegrees;
        private final float scaleX;
        private final float scaleY;
        private final float shadowOffsetX;
        private final float shadowOffsetY;

        private Pose(float offsetX, float offsetY, float rotationDegrees,
                     float scaleX, float scaleY, float shadowOffsetX,
                     float shadowOffsetY) {
            this.offsetX = offsetX;
            this.offsetY = offsetY;
            this.rotationDegrees = rotationDegrees;
            this.scaleX = scaleX;
            this.scaleY = scaleY;
            this.shadowOffsetX = shadowOffsetX;
            this.shadowOffsetY = shadowOffsetY;
        }
    }
}
