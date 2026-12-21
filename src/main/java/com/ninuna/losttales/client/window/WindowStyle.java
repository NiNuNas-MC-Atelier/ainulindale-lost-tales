package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiRules;
import com.ninuna.losttales.gui.style.LostTalesUiTheme;
import com.ninuna.losttales.gui.style.LostTalesUiWindowFrame;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GLContext;

public final class WindowStyle {
    private WindowStyle() {}

    public static final int LINE_HEIGHT = 12;
    // Seven rows can't be centred in twelve, so the capitals sit half a pixel above the middle.
    public static final int ROW_TEXT_TOP = (LINE_HEIGHT - LostTalesUiInk.CAP_HEIGHT) / 2;

    public static int centredBoxTop(int height) {
        int top = Math.floorDiv(LostTalesUiInk.CAP_HEIGHT - height, 2);
        return Math.max(-ROW_TEXT_TOP,
                Math.min(LINE_HEIGHT - ROW_TEXT_TOP - height, top));
    }

    public interface Tone {
        int rgb();
    }

    private static volatile Tone asideTone = new Tone() {
        @Override
        public int rgb() {
            return LostTalesColors.rgb(LostTalesColors.ROSE_GRAY);
        }
    };

    public static int asideRgb() {
        return asideTone.rgb();
    }

    public static void setAsideTone(Tone tone) {
        if (tone != null) {
            asideTone = tone;
        }
    }

    public static final float TOP_EDGE_FADE_HEIGHT = LINE_HEIGHT;
    public static final float BOTTOM_EDGE_FADE_HEIGHT = LINE_HEIGHT * 2.0F;

    public static final int SURFACE_ALPHA = 0x80;

    public static final int POPUP_FRAME = LostTalesUiWindowFrame.WIDTH;

    public static final int POPUP_INSET = POPUP_FRAME + 2;

    public static final int POPUP_LINE_HEIGHT = POPUP_INSET * 2
            + LostTalesUiInk.CAP_HEIGHT
            + LostTalesUiInk.SHADOW_OFFSET;

    public static final int INSET_ALPHA = Math.round(255.0F * 2.0F / 3.0F);

    public static float opacity(Minecraft minecraft) {
        return minecraft.gameSettings.chatOpacity * 0.9F + 0.1F;
    }

    public static int surfaceArgb(float share) {
        return LostTalesUiInk.argb(LostTalesUiTheme.primaryRgb(),
                Math.round(SURFACE_ALPHA * share));
    }

    public static void fillProfiled(float left, float top, float right,
                                    float bottom, int argb, float curveLeft,
                                    float curveRight, float[] weights) {
        if (weights == null || weights.length < 2
                || !(curveRight > curveLeft)) {
            LostTalesUiInk.fillRect(left, top, right, bottom, argb);
            return;
        }
        int alpha = argb >>> 24;
        int rgb = argb & 0xFFFFFF;
        if (alpha == 0 || right <= left || bottom <= top) {
            return;
        }
        int steps = weights.length - 1;
        float span = curveRight - curveLeft;
        Tessellator tessellator = LostTalesUiInk.beginQuads(true);
        if (left < curveLeft) {
            profiledQuad(tessellator, left, Math.min(right, curveLeft), top,
                    bottom, rgb, alpha * weights[0], alpha * weights[0]);
        }
        for (int step = 0; step < steps; step++) {
            float x0 = curveLeft + span * step / steps;
            float x1 = curveLeft + span * (step + 1) / steps;
            float from = Math.max(left, x0);
            float to = Math.min(right, x1);
            if (to <= from) {
                continue;
            }
            float w0 = weights[step];
            float w1 = weights[step + 1];
            float atFrom = w0 + (w1 - w0) * (from - x0) / (x1 - x0);
            float atTo = w0 + (w1 - w0) * (to - x0) / (x1 - x0);
            profiledQuad(tessellator, from, to, top, bottom, rgb,
                    alpha * atFrom, alpha * atTo);
        }
        if (right > curveRight) {
            profiledQuad(tessellator, Math.max(left, curveRight), right, top,
                    bottom, rgb, alpha * weights[steps],
                    alpha * weights[steps]);
        }
        LostTalesUiInk.endQuads(tessellator, true);
    }

    private static void profiledQuad(Tessellator tessellator, float left,
                                     float right, float top, float bottom,
                                     int rgb, float leftAlpha,
                                     float rightAlpha) {
        int a0 = Math.max(0, Math.min(255, Math.round(leftAlpha)));
        int a1 = Math.max(0, Math.min(255, Math.round(rightAlpha)));
        tessellator.setColorRGBA_I(rgb, a1);
        tessellator.addVertex(right, bottom, 0.0D);
        tessellator.addVertex(right, top, 0.0D);
        tessellator.setColorRGBA_I(rgb, a0);
        tessellator.addVertex(left, top, 0.0D);
        tessellator.addVertex(left, bottom, 0.0D);
    }

    public static int insetArgb(float share) {
        return LostTalesUiInk.argb(LostTalesUiTheme.primaryRgb(), Math.round(INSET_ALPHA * share));
    }

    public static int stripArgb(float share) {
        return LostTalesUiInk.argb(LostTalesUiTheme.secondaryRgb(),
                Math.round(INSET_ALPHA * share));
    }

    public static final float UNAVAILABLE_OPACITY = 0.5F;

    public static final int DIVIDER_WIDTH = 1;

    public static final int BUTTON_GAP = 5;

    public static final int EDGE_GAP = 7;

    public static final int DIVIDER_ALPHA = 0x66;

    public static void drawDivider(int x, int top, int height, int alpha) {
        LostTalesUiRules.drawVerticalRule(x, x + DIVIDER_WIDTH,
                top, top + height, alpha);
    }

    public static void drawPopup(float left, float top, float right, float bottom,
                          float opacity, float rowLeft, float rowTop,
                          float rowRight, float rowBottom) {
        float share = Math.max(0.0F, Math.min(1.0F, opacity));
        float boxLeft = left + POPUP_FRAME;
        float boxTop = top + POPUP_FRAME;
        float boxRight = right - POPUP_FRAME;
        float boxBottom = bottom - POPUP_FRAME;
        int surfaceAlpha = Math.round(INSET_ALPHA * share
                * opacity(Minecraft.getMinecraft()));
        if (surfaceAlpha < LostTalesUiInk.MIN_VISIBLE_ALPHA || boxRight <= boxLeft
                || boxBottom <= boxTop) {
            return;
        }
        LostTalesUiHitBox stands = new LostTalesUiHitBox(boxLeft, boxTop,
                boxRight - boxLeft, boxBottom - boxTop);
        WindowDrawing.cutBehind(stands, share);
        WindowDrawing.softenBehind(stands, share);
        int surface = LostTalesUiInk.argb(LostTalesUiTheme.primaryRgb(), surfaceAlpha);
        float litLeft = Math.max(boxLeft, rowLeft);
        float litTop = Math.max(boxTop, rowTop);
        float litRight = Math.min(boxRight, rowRight);
        float litBottom = Math.min(boxBottom, rowBottom);
        fillAround(boxLeft, boxTop, boxRight, boxBottom, litLeft, litTop,
                litRight, litBottom, surface);
        int lit = LostTalesUiInk.argb(LostTalesUiTheme.secondaryRgb(),
                surfaceAlpha);
        boolean rowLit = litRight > litLeft && litBottom > litTop;
        if (rowLit) {
            LostTalesUiInk.fillRect(litLeft, litTop, litRight, litBottom, lit);
        }
        LostTalesUiWindowFrame.drawSurface(boxLeft, boxTop, boxRight,
                boxBottom, surface);
        if (rowLit) {
            recolourRingBeside(boxLeft, boxRight, litLeft, litTop, litRight,
                    litBottom, surfaceAlpha, LostTalesUiTheme.primaryRgb(),
                    LostTalesUiTheme.secondaryRgb());
        }
        LostTalesUiWindowFrame.drawEdges(boxLeft, boxTop, boxRight,
                boxBottom, Math.round(255.0F * share));
    }

    public static void recolourRingBeside(float boxLeft, float boxRight,
                                          float left, float top,
                                          float right, float bottom,
                                          int alpha, int fromRgb,
                                          int toRgb) {
        int ring = LostTalesUiWindowFrame.WIDTH;
        if (left <= boxLeft) {
            recolourFlat(boxLeft - ring, top, boxLeft, bottom, alpha,
                    fromRgb, toRgb);
        }
        if (right >= boxRight) {
            recolourFlat(boxRight, top, boxRight + ring, bottom, alpha,
                    fromRgb, toRgb);
        }
    }

    private static Boolean recolourSupported;

    public static boolean canRecolour() {
        if (recolourSupported == null) {
            boolean supported;
            try {
                supported = GLContext.getCapabilities().OpenGL14;
            } catch (RuntimeException unavailable) {
                supported = false;
            }
            recolourSupported = Boolean.valueOf(supported);
        }
        return recolourSupported.booleanValue();
    }

    public static void recolourFlat(float left, float top, float right,
                                    float bottom, int alpha, int fromRgb,
                                    int toRgb) {
        int safeAlpha = Math.max(0, Math.min(255, alpha));
        if (right <= left || bottom <= top || safeAlpha <= 0) {
            return;
        }
        if (!canRecolour()) {
            LostTalesUiInk.fillRect(left, top, right, bottom,
                    LostTalesUiInk.argb(toRgb, safeAlpha));
            return;
        }
        try {
            GL14.glBlendEquation(GL14.GL_FUNC_REVERSE_SUBTRACT);
            flatQuad(left, top, right, bottom, safeAlpha, fromRgb);
            GL14.glBlendEquation(GL14.GL_FUNC_ADD);
            flatQuad(left, top, right, bottom, safeAlpha, toRgb);
        } finally {
            GL14.glBlendEquation(GL14.GL_FUNC_ADD);
        }
    }

    private static void flatQuad(float left, float top, float right,
                                 float bottom, int alpha, int rgb) {
        Tessellator tessellator = LostTalesUiInk.beginQuads(true);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE,
                GL11.GL_ZERO, GL11.GL_ONE);
        tessellator.setColorRGBA_I(rgb, alpha);
        tessellator.addVertex(right, bottom, 0.0D);
        tessellator.addVertex(right, top, 0.0D);
        tessellator.addVertex(left, top, 0.0D);
        tessellator.addVertex(left, bottom, 0.0D);
        LostTalesUiInk.endQuads(tessellator, true);
    }

    public static void drawPopup(float left, float top, float right, float bottom,
                          float opacity) {
        drawPopup(left, top, right, bottom, opacity, 0.0F, 0.0F, 0.0F, 0.0F);
    }

    public static int drawPopupSurface(float left, float top, float right,
                                       float bottom, float opacity) {
        float share = Math.max(0.0F, Math.min(1.0F, opacity));
        float boxLeft = left + POPUP_FRAME;
        float boxTop = top + POPUP_FRAME;
        float boxRight = right - POPUP_FRAME;
        float boxBottom = bottom - POPUP_FRAME;
        int surfaceAlpha = Math.round(INSET_ALPHA * share
                * opacity(Minecraft.getMinecraft()));
        if (surfaceAlpha < LostTalesUiInk.MIN_VISIBLE_ALPHA || boxRight <= boxLeft
                || boxBottom <= boxTop) {
            return 0;
        }
        LostTalesUiHitBox stands = new LostTalesUiHitBox(boxLeft, boxTop,
                boxRight - boxLeft, boxBottom - boxTop);
        WindowDrawing.cutBehind(stands, share);
        WindowDrawing.softenBehind(stands, share);
        int surface = LostTalesUiInk.argb(LostTalesUiTheme.primaryRgb(), surfaceAlpha);
        LostTalesUiInk.fillRect(boxLeft, boxTop, boxRight, boxBottom, surface);
        LostTalesUiWindowFrame.drawSurface(boxLeft, boxTop, boxRight,
                boxBottom, surface);
        return surfaceAlpha;
    }

    public static void drawPopupEdges(float left, float top, float right,
                                      float bottom, float opacity) {
        LostTalesUiWindowFrame.drawEdges(left + POPUP_FRAME, top + POPUP_FRAME,
                right - POPUP_FRAME, bottom - POPUP_FRAME,
                Math.round(255.0F * Math.max(0.0F, Math.min(1.0F, opacity))));
    }

    public static final int TIP_MAX_WIDTH = 220;

    public static List<String> tipLines(FontRenderer font, String text) {
        if (popupLineWidth(font, text) <= TIP_MAX_WIDTH) {
            return Collections.singletonList(text);
        }
        @SuppressWarnings("unchecked")
        List<String> lines = font.listFormattedStringToWidth(text,
                TIP_MAX_WIDTH - POPUP_INSET * 2);
        return lines;
    }

    public static int popupLinesHeight(int lines) {
        return POPUP_LINE_HEIGHT + Math.max(0, lines - 1) * LINE_HEIGHT;
    }

    public static int popupLineWidth(FontRenderer font, String text) {
        return font.getStringWidth(text) + POPUP_INSET * 2;
    }

    public static void drawPopupLine(FontRenderer font, String text, int x, int y,
                              float opacity) {
        drawPopupLine(font, text, LostTalesUiInk.IVORY, x, y, opacity);
    }

    public static void drawPopupLine(FontRenderer font, String text, int rgb,
                                     int x, int y, float opacity) {
        drawPopup(x, y, x + popupLineWidth(font, text), y + POPUP_LINE_HEIGHT,
                opacity);
        LostTalesUiInk.drawText(font, text, x + POPUP_INSET, y + POPUP_INSET, rgb,
                Math.round(255.0F * Math.max(0.0F, Math.min(1.0F, opacity))));
    }

    public static void drawPopupList(int left, int top, int right, int bottom,
                              int rowsTop, int rowHeight, int litRow) {
        int rowTop = rowsTop + litRow * rowHeight;
        drawPopup(left, top, right, bottom, 1.0F, left, rowTop, right,
                litRow < 0 ? rowTop : rowTop + rowHeight);
    }

    public static void fillAround(float left, float top, float right, float bottom,
                           float holeLeft, float holeTop, float holeRight,
                           float holeBottom, int argb) {
        float cutLeft = Math.max(left, holeLeft);
        float cutRight = Math.min(right, holeRight);
        float cutTop = Math.max(top, holeTop);
        float cutBottom = Math.min(bottom, holeBottom);
        if (cutRight <= cutLeft || cutBottom <= cutTop) {
            LostTalesUiInk.fillRect(left, top, right, bottom,
                    argb);
            return;
        }
        LostTalesUiInk.fillRect(left, top, cutLeft, bottom,
                argb);
        LostTalesUiInk.fillRect(cutRight, top, right, bottom,
                argb);
        LostTalesUiInk.fillRect(cutLeft, top, cutRight, cutTop,
                argb);
        LostTalesUiInk.fillRect(cutLeft, cutBottom, cutRight,
                bottom, argb);
    }

    public static float hoverFade(float progress, boolean hovered,
                           double elapsed) {
        float target = hovered ? 1.0F : 0.0F;
        float value = (float)Motions.follow(MotionIds.WINDOW_HOVER_FADE,
                progress, target, elapsed);
        return Math.abs(target - value) < 0.02F ? target : value;
    }
}
