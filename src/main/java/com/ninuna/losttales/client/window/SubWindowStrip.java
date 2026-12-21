package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesUiButton;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiRules;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.gui.style.LostTalesUiWindowFrame;
import net.minecraft.client.gui.FontRenderer;

final class SubWindowStrip {
    static final int HEIGHT = WindowPlacement.TOOL_STRIP_HEIGHT;
    private static final int NAME_GAP = 5;
    private static final int FEW_LETTERS = 12;
    static final int TEXT_TOP = (HEIGHT - 1 - LostTalesUiInk.CAP_HEIGHT) / 2;
    private static final int EDGE_GAP = WindowStyle.EDGE_GAP;
    private static final int DIVIDER_WIDTH = WindowStyle.DIVIDER_WIDTH;
    private static final int DIVIDER_HEIGHT = TabRow.END_CONTROL_SIZE;
    private static final int CLOSE_WIDTH = LostTalesUiSheet.CLOSE.getWidth();
    private static final int CLOSE_HEIGHT = LostTalesUiSheet.CLOSE.getHeight();
    private static final int GRIP_WIDTH = LostTalesUiSheet.GRIP.getWidth();
    private static final int GRIP_HEIGHT = LostTalesUiSheet.GRIP.getHeight();
    private static final int CONTROLS_WIDTH = CLOSE_WIDTH + EDGE_GAP
            + DIVIDER_WIDTH + EDGE_GAP + GRIP_WIDTH + EDGE_GAP;

    final String label;
    final int labelRoom;
    final boolean icon;
    final int textX;
    final LostTalesUiHitBox closeBox;
    final LostTalesUiHitBox gripBox;
    private final int closeX;
    private final int closeTop;
    private final int dividerX;
    private final int dividerTop;
    private final int gripX;
    private final int gripTop;

    private SubWindowStrip(String label, int labelRoom, boolean icon,
                           int textX, int top, int right) {
        this.label = label;
        this.labelRoom = labelRoom;
        this.icon = icon;
        this.textX = textX;
        int textTop = top + TEXT_TOP;
        this.gripX = right - EDGE_GAP - GRIP_WIDTH;
        this.dividerX = this.gripX - EDGE_GAP - DIVIDER_WIDTH;
        this.closeX = this.dividerX - EDGE_GAP - CLOSE_WIDTH;
        this.gripTop = textTop + WindowStyle.centredBoxTop(GRIP_HEIGHT);
        this.closeTop = textTop + WindowStyle.centredBoxTop(CLOSE_HEIGHT);
        this.dividerTop = textTop + WindowStyle.centredBoxTop(DIVIDER_HEIGHT);
        this.closeBox = new LostTalesUiHitBox(this.closeX, this.closeTop,
                CLOSE_WIDTH, CLOSE_HEIGHT).grown(TabRow.END_CONTROL_SLACK);
        int gripLeft = this.dividerX + DIVIDER_WIDTH;
        this.gripBox = new LostTalesUiHitBox(gripLeft, top, right - gripLeft,
                HEIGHT - 1);
    }

    static SubWindowStrip layOut(int left, int right, int top, String title,
                                 boolean icon) {
        int textX = left + EDGE_GAP
                + (icon ? TabIcons.SLOT + TabIcons.GAP : 0);
        int room = Math.max(0, right - CONTROLS_WIDTH - NAME_GAP - textX);
        return new SubWindowStrip(title == null ? "" : title, room, icon,
                textX, top, right);
    }

    int nameOverflow(FontRenderer font) {
        return LostTalesUiCutName.overflow(font.getStringWidth(this.label),
                this.labelRoom);
    }

    static int widthFor(FontRenderer font, String title, boolean icon) {
        return EDGE_GAP + (icon ? TabIcons.SLOT + TabIcons.GAP : 0)
                + font.getStringWidth(title) + NAME_GAP + CONTROLS_WIDTH;
    }

    static int minWidth() {
        return EDGE_GAP + TabIcons.SLOT + TabIcons.GAP + FEW_LETTERS
                + NAME_GAP + CONTROLS_WIDTH;
    }

    static void drawSurfaces(float left, float top, float right, float bottom,
                             int stripArgb, int insetArgb, int alpha) {
        int ring = LostTalesUiWindowFrame.WIDTH;
        float stripBottom = Math.min(bottom, top + HEIGHT);
        LostTalesUiInk.fillRect(left - ring + 1, top - ring, right + ring - 1,
                top - ring + 1, stripArgb);
        LostTalesUiInk.fillRect(left - ring, top - ring + 1, right + ring, top,
                stripArgb);
        LostTalesUiInk.fillRect(left - ring, top, right + ring, stripBottom,
                stripArgb);
        LostTalesUiInk.fillRect(left, stripBottom, right, bottom, insetArgb);
        LostTalesUiInk.fillRect(left - ring, stripBottom, left, bottom,
                insetArgb);
        LostTalesUiInk.fillRect(right, stripBottom, right + ring, bottom,
                insetArgb);
        LostTalesUiInk.fillRect(left - ring, bottom, right + ring,
                bottom + ring - 1, insetArgb);
        LostTalesUiInk.fillRect(left - ring + 1, bottom + ring - 1,
                right + ring - 1, bottom + ring, insetArgb);
        if (alpha >= LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            LostTalesUiRules.drawRule(left - ring, right + ring,
                    stripBottom - 1, stripBottom, alpha);
        }
    }

    void drawContent(FontRenderer font, int left, int top,
                     LostTalesUiSheet iconGlyph, SubWindow window, int alpha) {
        if (alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        int textTop = top + TEXT_TOP;
        LostTalesUiInk.beginContent();
        if (this.icon && iconGlyph != null) {
            iconGlyph.drawWithShadow(left + EDGE_GAP
                            + LostTalesUiInk.centredStart(TabIcons.SIZE,
                                    iconGlyph.getWidth()),
                    textTop + WindowStyle.centredBoxTop(iconGlyph.getHeight()),
                    alpha);
        }
        LostTalesUiCutName.drawTextSlid(font, this.label, this.textX, textTop,
                this.labelRoom, LostTalesUiInk.IVORY, alpha,
                window.nameSlide.offset());
        LostTalesUiInk.beginContent();
        int divider = Math.round(WindowStyle.DIVIDER_ALPHA * alpha / 255.0F);
        LostTalesUiButton.drawGlyph(LostTalesUiSheet.CLOSE,
                LostTalesUiSheet.CLOSE_HOVER, window.closeMotion,
                this.closeX, this.closeTop, alpha);
        WindowStyle.drawDivider(this.dividerX, this.dividerTop,
                DIVIDER_HEIGHT, divider);
        LostTalesUiSheet.drawPairWithShadow(LostTalesUiSheet.GRIP,
                LostTalesUiSheet.GRIP_HOVER, window.gripFade, this.gripX,
                this.gripTop, alpha);
    }
}
