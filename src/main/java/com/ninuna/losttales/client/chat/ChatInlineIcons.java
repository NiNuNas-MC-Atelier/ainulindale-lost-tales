package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.gui.style.LostTalesDisplayPixels;
import com.ninuna.losttales.gui.style.LostTalesUiCornerMark;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiItemIcon;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.chat.emoji.ChatEmoji;
import com.ninuna.losttales.chat.share.ChatShareKind;
import com.ninuna.losttales.gui.hud.compass.marker.LostTalesCompassMarker;
import com.ninuna.losttales.client.window.TabIcons;
import net.minecraft.client.Minecraft;

final class ChatInlineIcons {
    static final int SLOT_WIDTH = 10;
    // Set by hand, not measured. A space is 4 pixels wide and a bold one 5, so spaces can't add up
    // to 11.
    static final int HEAD_SLOT_WIDTH = 11;
    static final int MARK_HEAD_SLOT_WIDTH = 13;
    static final float HEAD_SLOT_INSET = 1.0F;
    static final int NAME_GAP = 2;
    static final float CONTENT_SIZE = 10.0F;
    static final int CONTENT_TOP_OFFSET = TabIcons.CONTENT_TOP_OFFSET;
    private ChatInlineIcons() {}

    static int declaredWidth(net.minecraft.util.IChatComponent part) {
        return declaredWidth(part, -1);
    }

    static int declaredWidth(net.minecraft.util.IChatComponent part,
                             int displayScaleFactor) {
        ChatHeadMarker.Data head = ChatHeadMarker.headOf(part);
        if (head != null) {
            if (head.avatar) {
                return 0;
            }
            int slot = head.mark() != null ? MARK_HEAD_SLOT_WIDTH
                    : HEAD_SLOT_WIDTH;
            return ChatPresenceMark.wears(head)
                    ? slot + LostTalesUiCornerMark.OVERHANG_X : slot;
        }
        if (ChatReplyMarker.isIconSlot(part)) {
            return ChatReplyMarker.ICON_SLOT_WIDTH;
        }
        int chip = ChatReactionMarker.widthOf(part);
        if (chip >= 0) {
            return chip;
        }
        ChatShowcaseMarker.Data share = ChatShowcaseMarker.decode(part);
        if (share != null && share.icon && share.kind == ChatShareKind.ITEM) {
            return displayScaleFactor < 0 ? itemSlotWidth()
                    : itemSlotWidth(displayScaleFactor);
        }
        int stamp = ChatStampMarker.widthOf(part);
        if (stamp >= 0) {
            return stamp;
        }
        if (ChatWorldMark.isMarker(part)) {
            return ChatWorldMark.RUN_WIDTH;
        }
        return ChatSpacerMarker.decode(part);
    }

    static int itemSlotWidth() {
        return itemSlotWidth(LostTalesDisplayPixels.scaleFactor());
    }

    static int itemSlotWidth(int displayScaleFactor) {
        int factor = Math.max(1, displayScaleFactor);
        int ratio = LostTalesUiItemIcon.wholePixelsPerTexel(CONTENT_SIZE * factor,
                (CONTENT_SIZE + 2 * LostTalesUiItemIcon.ITEM_OVERFLOW) * factor, LostTalesUiItemIcon.ICON_TEXELS);
        if (ratio <= 0) {
            return SLOT_WIDTH;
        }
        return Math.max(SLOT_WIDTH, (int)Math.ceil(
                ratio * LostTalesUiItemIcon.ICON_TEXELS / (double)factor - 1.0E-6D));
    }

    static float contentSize(int slotWidth) {
        return Math.min(CONTENT_SIZE, Math.max(0, slotWidth));
    }

    static float boxLeft(float slotX, int slotWidth) {
        return slotX + Math.max(0.0F, (slotWidth - contentSize(slotWidth)) / 2.0F);
    }

    static float boxTop(float textY, int slotWidth) {
        return textY + CONTENT_TOP_OFFSET
                + (CONTENT_SIZE - contentSize(slotWidth)) / 2.0F;
    }

    static int markerRgb(String colorName) {
        float[] color = LostTalesCompassMarker.parseColor(colorName);
        return (Math.round(color[0] * 255.0F) << 16)
                | (Math.round(color[1] * 255.0F) << 8)
                | Math.round(color[2] * 255.0F);
    }

    static int markerTextRgb(String colorName) {
        int rgb = markerRgb(colorName);
        return rgb == markerRgb("white") ? LostTalesUiInk.IVORY : rgb;
    }

    static void drawEmoji(Minecraft minecraft, ChatEmoji emoji,
                          float boxX, float boxY, float size, int alpha,
                          boolean silhouette) {
        if (silhouette) {
            ChatEmojiRenderer.drawShadow(minecraft, emoji, boxX, boxY, size,
                    LostTalesUiInk.SHADOW, alpha);
        } else {
            ChatEmojiRenderer.draw(minecraft, emoji, boxX, boxY, size, alpha);
        }
    }


    static void drawMarker(Minecraft minecraft, String iconName, int rgb,
                           float boxX, float boxY, float size, int alpha,
                           boolean silhouette) {
        if (silhouette) {
            ChatMapMarkerRenderer.drawShadow(minecraft, iconName, boxX, boxY,
                    size, LostTalesUiInk.SHADOW, alpha);
        } else {
            ChatMapMarkerRenderer.draw(minecraft, iconName, boxX, boxY, size,
                    rgb, alpha);
        }
    }

    static float spriteStart(float boxStart, float size, int extent) {
        return (float)Math.floor(boxStart + (size - extent) / 2.0F);
    }

    static float spriteTop(float boxTop, float size, int extent) {
        return (float)Math.ceil(boxTop + (size - extent) / 2.0F - 0.001F);
    }

    static void drawSheetSprite(LostTalesUiSheet sprite, float boxX,
                                float boxY, float size, int rgb, int alpha,
                                boolean silhouette) {
        if (sprite == null || size <= 0.0F) {
            return;
        }
        float x = spriteStart(boxX, size, sprite.getWidth());
        float y = spriteTop(boxY, size, sprite.getHeight());
        sprite.drawSilhouette(silhouette
                ? LostTalesUiInk.SHADOW : rgb, x, y, alpha);
    }

    static void drawSheetSprite(LostTalesUiSheet sprite, float boxX,
                                float boxY, float size, int rgb, int alpha) {
        int shadow = LostTalesUiInk.shadowAlpha(alpha);
        if (shadow > 0) {
            drawSheetSprite(sprite,
                    boxX + LostTalesUiInk.SHADOW_OFFSET,
                    boxY + LostTalesUiInk.SHADOW_OFFSET, size, rgb,
                    shadow, true);
        }
        drawSheetSprite(sprite, boxX, boxY, size, rgb, alpha, false);
    }

    static void drawEmoji(Minecraft minecraft, ChatEmoji emoji,
                          float boxX, float boxY, float size, int alpha) {
        int shadow = LostTalesUiInk.shadowAlpha(alpha);
        if (shadow > 0) {
            drawEmoji(minecraft, emoji, boxX + LostTalesUiInk.SHADOW_OFFSET,
                    boxY + LostTalesUiInk.SHADOW_OFFSET, size, shadow,
                    true);
        }
        drawEmoji(minecraft, emoji, boxX, boxY, size, alpha, false);
    }

    static void drawMarker(Minecraft minecraft, String iconName, int rgb,
                           float boxX, float boxY, float size, int alpha) {
        int shadow = LostTalesUiInk.shadowAlpha(alpha);
        if (shadow > 0) {
            drawMarker(minecraft, iconName, rgb,
                    boxX + LostTalesUiInk.SHADOW_OFFSET,
                    boxY + LostTalesUiInk.SHADOW_OFFSET, size, shadow,
                    true);
        }
        drawMarker(minecraft, iconName, rgb, boxX, boxY, size, alpha, false);
    }
}
