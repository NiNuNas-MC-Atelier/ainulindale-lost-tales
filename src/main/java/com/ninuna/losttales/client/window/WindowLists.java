package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesDisplayPixels;
import com.ninuna.losttales.gui.style.LostTalesUiCaret;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiRules;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.gui.style.LostTalesUiTheme;
import com.ninuna.losttales.gui.style.LostTalesUiWindowFrame;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiTextField;

@SideOnly(Side.CLIENT)
public final class WindowLists {
    public static final float SCROLL_FADE_DEPTH =
            WindowStyle.TOP_EDGE_FADE_HEIGHT / 2.0F;
    public static final int SCROLLBAR_INSET = 2;
    public static final int SCROLLBAR_ROOM = SCROLLBAR_INSET + 1;
    private static final int MIN_THUMB = 4;
    private static final int HEADING_RULE_ALPHA = 0xE0;
    private static final int HEADING_TEXT_RISE = 10;
    private static boolean framedLeft = true;
    private static boolean framedRight = true;

    private WindowLists() {}

    public static int pageSurfaceAlpha(Minecraft minecraft, int alpha) {
        return WindowStyle.insetArgb(Math.max(0, Math.min(255, alpha))
                / 255.0F * WindowStyle.opacity(minecraft)) >>> 24;
    }

    public static int fieldHeight() {
        return MenuWindow.rowHeight() + 1;
    }

    public static void drawField(FontRenderer font, GuiTextField field,
                                 LostTalesUiSheet icon, String prompt,
                                 int left, int top, int right,
                                 int promptRight, int alpha) {
        int height = fieldHeight();
        int textY = top + LostTalesUiInk.centredStart(height - 1,
                LostTalesUiInk.CAP_HEIGHT);
        LostTalesUiInk.beginContent();
        icon.drawWithShadow(left, textY
                + WindowStyle.centredBoxTop(icon.getHeight()), alpha);
        int textX = left + icon.getWidth() + TabIcons.GAP;
        if (field.getText().length() == 0) {
            int promptX = textX + LostTalesUiCaret.WIDTH + 1;
            LostTalesUiCutName.drawText(font, "§o" + (prompt == null ? ""
                    : prompt), promptX, textY, promptRight - promptX,
                    WindowStyle.asideRgb(), alpha);
        }
        field.xPosition = textX;
        field.yPosition = textY;
        field.width = Math.max(1, right - textX - LostTalesUiCaret.WIDTH);
        WindowFields.draw(field, alpha);
        drawFieldRule(left, top + height - 1, right, alpha);
    }

    public static void drawFieldRule(int left, int top, int right, int alpha) {
        Gui.drawRect(left, top, right, top + 1,
                LostTalesUiInk.argb(LostTalesUiTheme.secondaryRgb(),
                        Math.min(alpha, 0xA0)));
    }

    public static void drawHeading(FontRenderer font, String text, int left,
                                   int textLeft, int right, int rowY,
                                   int rowHeight, boolean lit, int alpha) {
        drawHeading(font, text, left, textLeft, right, right, rowY, rowHeight,
                lit, alpha, null, null, false);
    }

    public static void drawHeading(FontRenderer font, String text, int left,
                                   int textLeft, int textRight, int right,
                                   int rowY, int rowHeight, boolean lit,
                                   int alpha, Object owner, Object key,
                                   boolean rested) {
        LostTalesUiCutName.drawText(font, text == null ? "" : text, textLeft,
                headingTextTop(rowY, rowHeight), textRight - textLeft,
                lit ? LostTalesUiInk.IVORY
                        : LostTalesColors.rgb(LostTalesColors.SAND), alpha,
                owner, key, rested);
        Gui.drawRect(left, rowY + rowHeight - 1, right, rowY + rowHeight,
                LostTalesUiInk.argb(LostTalesUiTheme.secondaryRgb(),
                        Math.round(HEADING_RULE_ALPHA * alpha / 255.0F)));
    }

    static void framedSides(boolean left, boolean right) {
        framedLeft = left;
        framedRight = right;
    }

    public static void drawLitRow(double boxLeft, double boxRight,
                                  double left, double top, double right,
                                  double bottom, int surfaceAlpha) {
        WindowStyle.recolourFlat((float)left, (float)top, (float)right,
                (float)bottom, surfaceAlpha, LostTalesUiTheme.primaryRgb(),
                LostTalesUiTheme.secondaryRgb());
        int ring = LostTalesUiWindowFrame.WIDTH;
        if (framedLeft && left <= boxLeft) {
            WindowStyle.recolourFlat((float)(boxLeft - ring), (float)top,
                    (float)boxLeft, (float)bottom, surfaceAlpha,
                    LostTalesUiTheme.primaryRgb(),
                    LostTalesUiTheme.secondaryRgb());
        }
        if (framedRight && right >= boxRight) {
            WindowStyle.recolourFlat((float)boxRight, (float)top,
                    (float)(boxRight + ring), (float)bottom, surfaceAlpha,
                    LostTalesUiTheme.primaryRgb(),
                    LostTalesUiTheme.secondaryRgb());
        }
    }

    public static final int SEPARATOR_HEIGHT = 5;

    public static void drawSeparator(int left, int right, int rowY, int alpha) {
        LostTalesUiRules.drawRule(left, right, rowY + 2, rowY + 3,
                Math.round(WindowStyle.DIVIDER_ALPHA * alpha / 255.0F));
    }

    public static int headingTextTop(int rowY, int rowHeight) {
        return rowY + rowHeight - HEADING_TEXT_RISE;
    }

    public static void drawScroll(double listLeft, double edgeTop,
                                  double listRight, double edgeBottom,
                                  double bandTop, double bandBottom,
                                  double scroll, double maxScroll, int alpha) {
        float left = (float)listLeft;
        float right = (float)listRight;
        float top = (float)bandTop;
        float bottom = (float)bandBottom;
        float band = bottom - top;
        if (maxScroll <= 0.5D || band <= 0.0F || right <= left) {
            return;
        }
        int fade = Math.round(LostTalesUiRules.EDGE_FADE_ALPHA * alpha
                / 255.0F);
        if (scroll > 0.5D) {
            LostTalesUiRules.drawEdgeFade(left, right, left, right,
                    (float)edgeTop, (float)edgeBottom, SCROLL_FADE_DEPTH,
                    fade, LostTalesUiTheme.accentRgb(), false);
        }
        if (scroll < maxScroll - 0.5D) {
            LostTalesUiRules.drawEdgeFade(left, right, left, right,
                    (float)edgeBottom, (float)edgeTop, SCROLL_FADE_DEPTH,
                    fade, LostTalesUiTheme.accentRgb(), false);
        }
        float thumb = Math.max(MIN_THUMB,
                (float)(band * band / (band + maxScroll)));
        double share = Math.max(0.0D, Math.min(1.0D, scroll / maxScroll));
        float thumbTop = (float)LostTalesDisplayPixels.snap(
                top + (band - thumb) * share);
        float thumbBottom = Math.min(bottom, thumbTop + thumb);
        float x = right - SCROLLBAR_INSET;
        int track = LostTalesUiInk.argb(LostTalesUiTheme.secondaryRgb(),
                Math.min(alpha, 120));
        LostTalesUiInk.fillRect(x, top, x + 1, thumbTop, track);
        LostTalesUiInk.fillRect(x, thumbBottom, x + 1, bottom, track);
        LostTalesUiInk.fillRect(x, thumbTop, x + 1, thumbBottom,
                LostTalesUiInk.argb(LostTalesUiInk.IVORY, Math.min(alpha, 200)));
    }
}
