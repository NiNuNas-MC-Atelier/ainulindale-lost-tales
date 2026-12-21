package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.gui.animation.LostTalesGuiEasing;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.client.motion.MotionIds;

final class LostTalesChatMotion {
    private LostTalesChatMotion() {}

    static MessageSample message(float progress) {
        String id = MotionIds.CHAT_LINE_APPEAR;
        float rise = Motions.param(id, "rise", 7.0F);
        float slide = Motions.param(id, "slide", 14.0F);
        float followThrough = Motions.param(id, "follow_through", 6.0F);
        float fadeLead = Math.max(0.05F, Motions.param(id, "fade_lead", 0.58F));
        float p = LostTalesGuiEasing.clamp(progress);
        float settled = LostTalesGuiEasing.smoothStep(p);
        float slideIn = -slide * (1.0F - settled) * (1.0F - settled);
        float swing = followThrough * (1.0F - p)
                * (float)Math.sin(LostTalesGuiEasing.clamp((p - 0.35F) / 0.65F) * Math.PI);
        return new MessageSample(
                rise * (1.0F - settled),
                LostTalesGuiEasing.smoothStep(LostTalesGuiEasing.clamp(p / fadeLead)),
                slideIn + swing);
    }

    static final class MessageSample {
        final float stackOffsetY;
        final float opacity;
        final float slideOffsetX;

        private MessageSample(float stackOffsetY, float opacity,
                              float slideOffsetX) {
            this.stackOffsetY = stackOffsetY;
            this.opacity = opacity;
            this.slideOffsetX = slideOffsetX;
        }
    }
}
