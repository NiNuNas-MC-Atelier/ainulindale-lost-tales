package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatSpeechRange;
import com.ninuna.losttales.client.window.BarLead;
import com.ninuna.losttales.gui.style.LostTalesUiButton;
import com.ninuna.losttales.gui.style.LostTalesUiButtonMotion;
import com.ninuna.losttales.gui.style.LostTalesUiFramedButton;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import net.minecraft.util.StatCollector;

final class ChatRangeButton {
    static final int SIZE = BarLead.IDENTITY_SIZE;
    static final int GAP = BarLead.BUTTON_GAP;
    private static final int PIP = 1;

    private final LostTalesUiButtonMotion motion =
            new LostTalesUiButtonMotion(LostTalesUiButtonMotion.Character.LIFT);
    private static final LostTalesUiButtonMotion RESTING =
            new LostTalesUiButtonMotion(LostTalesUiButtonMotion.Character.LIFT);

    static int room(ConversationPage copy) {
        return ChatSpeechRanges.hasRange(copy) ? GAP + SIZE : 0;
    }

    static int leftAfter(int identityRight) {
        return identityRight + GAP;
    }

    static boolean contains(double x, double y, int left, int top) {
        return LostTalesUiHitBox.contains(x, y, left, top, SIZE, SIZE);
    }

    void advance(boolean pointed, boolean pressed) {
        this.motion.advance(System.nanoTime(), pointed, pointed, pressed);
    }

    void draw(int left, int top, ChatSpeechRange range, int surfaceAlpha,
              int alpha) {
        draw(left, top, range, this.motion, surfaceAlpha, alpha);
    }

    static void drawAtRest(int left, int top, ChatSpeechRange range,
                           int surfaceAlpha, int alpha) {
        draw(left, top, range, RESTING, surfaceAlpha, alpha);
    }

    private static void draw(int left, int top, ChatSpeechRange range,
                             LostTalesUiButtonMotion motion, int surfaceAlpha,
                             int alpha) {
        float lit = motion.lit();
        LostTalesUiFramedButton.drawSurface(left, top, SIZE, SIZE, lit,
                surfaceAlpha);
        LostTalesUiSheet bubble = lit > 0.5F ? LostTalesUiSheet.SPEECH_BUBBLE_HOVER
                : LostTalesUiSheet.SPEECH_BUBBLE;
        int pips = range == null ? 2 : range.ordinal() + 1;
        int width = bubble.getWidth();
        int height = bubble.getHeight() + PIP + PIP;
        int x = left + (SIZE - width) / 2;
        int y = top + (SIZE - height) / 2;
        LostTalesUiInk.beginContent();
        LostTalesUiButton.beginPose(motion, x, y, width, height);
        try {
            bubble.drawWithShadow(x, y, alpha);
            int pipsWidth = pips * PIP + (pips - 1) * PIP;
            int pipLeft = x + (width - pipsWidth) / 2;
            int pipTop = y + bubble.getHeight() + PIP;
            int shadow = LostTalesUiInk.argb(LostTalesUiInk.SHADOW,
                    LostTalesUiInk.shadowAlpha(alpha));
            int ink = LostTalesUiInk.argb(LostTalesUiInk.IVORY, alpha);
            for (int pip = 0; pip < pips; pip++) {
                int pipX = pipLeft + pip * 2 * PIP;
                LostTalesUiInk.fillRect(pipX + LostTalesUiInk.SHADOW_OFFSET,
                        pipTop + LostTalesUiInk.SHADOW_OFFSET,
                        pipX + PIP + LostTalesUiInk.SHADOW_OFFSET,
                        pipTop + PIP + LostTalesUiInk.SHADOW_OFFSET, shadow);
                LostTalesUiInk.fillRect(pipX, pipTop, pipX + PIP, pipTop + PIP,
                        ink);
            }
        } finally {
            LostTalesUiButton.endPose();
        }
        LostTalesUiFramedButton.drawInk(left, top, SIZE, SIZE, lit, alpha);
    }

    static String tip(ChatSpeechRange range, int blocks) {
        String name = StatCollector.translateToLocal(
                "gui.losttales.chat.range." + range.id);
        return blocks > 0 ? StatCollector.translateToLocalFormatted(
                "gui.losttales.chat.range.tip", name, Integer.toString(blocks))
                : name;
    }
}
