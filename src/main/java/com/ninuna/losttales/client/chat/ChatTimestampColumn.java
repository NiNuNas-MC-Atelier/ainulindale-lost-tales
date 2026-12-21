package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.gui.style.LostTalesDisplayPixels;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import net.minecraft.client.gui.FontRenderer;

final class ChatTimestampColumn {
    static final int EDGE_GAP = 4;
    static final int SEPARATOR_WIDTH = 1;
    static final int AVATAR_GAP = 7;
    static final int TIME_GAP = 2;
    static final int WORDS_GAP = 5;
    static final int AVATAR_WIDTH =
            AVATAR_GAP + ChatAvatar.ICON_WIDTH + AVATAR_GAP;
    static final int ITALIC_LEAN = 1;

    private static final ChatTimestampColumn FEED =
            new ChatTimestampColumn(false, 0, 0.0F);

    final boolean enabled;
    final int width;
    final float share;

    private ChatTimestampColumn(boolean enabled, int width, float share) {
        this.enabled = enabled;
        this.width = Math.max(0, width);
        this.share = Math.max(0.0F, Math.min(1.0F, share));
    }

    static ChatTimestampColumn current(FontRenderer font) {
        if (font == null) {
            return forTimeWidth(0.0F);
        }
        return forTimeWidth(timeRoom(widestTimeFootprint(font),
                LostTalesChatVisualStyle.stackSmallScale(),
                LostTalesDisplayPixels.scaleFactor()
                        * LostTalesChatVisualStyle.chatScale()));
    }

    static ChatTimestampColumn of(ChatFrame frame, FontRenderer font) {
        return current(font).drivenTo(frame == null ? 1.0F : frame.areaShare());
    }

    ChatTimestampColumn drivenTo(float share) {
        return new ChatTimestampColumn(this.enabled, this.width, share);
    }

    static ChatTimestampColumn feed() {
        return FEED;
    }

    static float feedRowRoom(float bandWidth) {
        return bandWidth - 2 * EDGE_GAP;
    }

    boolean shows() {
        return this.enabled && this.share > 0.0F;
    }

    float slide() {
        return (1.0F - this.share) * (this.width + SEPARATOR_WIDTH);
    }

    static ChatTimestampColumn forTimeWidth(float timeWidth) {
        return new ChatTimestampColumn(true, Math.max(AVATAR_WIDTH,
                (int)Math.ceil(Math.max(0.0F, timeWidth) - 1.0E-4F)), 1.0F);
    }

    static float timeRoom(int footprint, float smallScale,
                          float displayPixelsPerPixel) {
        return footprint * smallScale + 2 * TIME_GAP
                + 2.0F / Math.max(0.001F, displayPixelsPerPixel);
    }

    static int widestTimeFootprint(FontRenderer font) {
        return widestTime(font) + 2 * ITALIC_LEAN
                + LostTalesUiInk.SHADOW_OFFSET;
    }

    static int widestTime(FontRenderer font) {
        int digit = LostTalesChatVisualStyle.widestDigitWidth(font);
        int widest = 0;
        for (String time : ChatTimestampFormatter.widestTimes()) {
            int width = 0;
            for (int index = 0; index < time.length(); index++) {
                char glyph = time.charAt(index);
                width += glyph >= '0' && glyph <= '9'
                        ? digit : font.getCharWidth(glyph);
            }
            widest = Math.max(widest, width);
        }
        return widest - 1;
    }

    float avatarX() {
        return Math.floorDiv(this.width - ChatAvatar.ICON_WIDTH, 2) - slide();
    }

    float timeX(float width) {
        return (this.width - width) / 2.0F - slide();
    }

    float separatorX() {
        return this.width - slide();
    }

    float messageX() {
        return this.enabled
                ? separatorX() + SEPARATOR_WIDTH + WORDS_GAP : EDGE_GAP;
    }
}
