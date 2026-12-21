package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiButton;
import com.ninuna.losttales.gui.style.LostTalesUiButtonMotion;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiFramedButton;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import net.minecraft.client.gui.FontRenderer;
import org.lwjgl.input.Mouse;

public final class WordButton {
    private WordButton() {}

    public static LostTalesUiHitBox footBox(FontRenderer font, LostTalesUiHitBox box,
                                            String lastLabel, String otherLabel,
                                            int paddingY, boolean last) {
        int lastWidth = width(font, lastLabel);
        double top = box.top + box.height - paddingY - LostTalesUiFramedButton.HEIGHT;
        double lastLeft = box.left + box.width - WindowStyle.EDGE_GAP - lastWidth;
        if (last) {
            return new LostTalesUiHitBox(lastLeft, top, lastWidth,
                    LostTalesUiFramedButton.HEIGHT);
        }
        int otherWidth = width(font, otherLabel);
        return new LostTalesUiHitBox(lastLeft - WindowBar.BUTTON_GAP - otherWidth, top,
                otherWidth, LostTalesUiFramedButton.HEIGHT);
    }

    public static int width(FontRenderer font, String label) {
        return 2 * LostTalesUiFramedButton.WIDE_INSET
                + Math.max(0, font.getStringWidth(label) - 1);
    }

    public static void draw(FontRenderer font, LostTalesUiHitBox at,
                            String label, boolean ending, boolean enabled,
                            boolean hovered, LostTalesUiButtonMotion motion,
                            int alpha, int surfaceAlpha) {
        boolean lights = enabled && hovered;
        motion.advance(System.nanoTime(), lights, lights,
                lights && Mouse.isButtonDown(0));
        float lit = motion.lit();
        LostTalesUiFramedButton.drawSurface((float)at.left, (float)at.top,
                (float)at.width, (float)at.height, lit, surfaceAlpha);
        int room = Math.max(0, (int)at.width - 2 * LostTalesUiFramedButton.WIDE_INSET);
        int width = Math.min(room, Math.max(0, font.getStringWidth(label) - 1));
        int textX = (int)at.left + LostTalesUiFramedButton.WIDE_INSET
                + LostTalesUiInk.centredStart(room, width);
        int textY = (int)at.top + (LostTalesUiFramedButton.HEIGHT
                - WindowStyle.LINE_HEIGHT) / 2 + WindowStyle.ROW_TEXT_TOP;
        int rgb = ending ? LostTalesUiInk.blend(LostTalesColors.rgb(
                        LostTalesColors.RED), LostTalesUiInk.IVORY, lit)
                : LostTalesUiInk.IVORY;
        LostTalesUiButton.beginPose(motion, textX, (float)at.top, width,
                (float)at.height);
        try {
            LostTalesUiCutName.drawText(font, label, textX, textY, room + 1, rgb,
                    enabled ? alpha
                            : Math.round(alpha * WindowStyle.UNAVAILABLE_OPACITY));
        } finally {
            LostTalesUiButton.endPose();
        }
        LostTalesUiFramedButton.drawInk((float)at.left, (float)at.top,
                (int)at.width, (int)at.height, lit, alpha);
    }
}
