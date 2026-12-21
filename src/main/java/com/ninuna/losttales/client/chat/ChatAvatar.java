package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.emoji.ChatEmoji;
import com.ninuna.losttales.gui.style.LostTalesUiCornerMark;
import com.ninuna.losttales.gui.style.LostTalesUiItemIcon;
import net.minecraft.util.IChatComponent;

final class ChatAvatar {
    static final int SIZE = 2 * LostTalesChatOverlayRenderer.HEAD_SIZE;
    static final int ICON_WIDTH = SIZE + LostTalesUiCornerMark.OVERHANG_X;
    static final int MARK_OVERFLOW = 1;

    private ChatAvatar() {}

    static int top(int headerTop, int headerHeight, int bodyHeight) {
        return headerTop + Math.floorDiv(headerHeight + bodyHeight - SIZE, 2);
    }

    static float markSize(float displayPixelsPerPixel) {
        float perPixel = Math.max(0.001F, displayPixelsPerPixel);
        int texels = ChatEmoji.SPRITE_SIZE;
        int ratio = LostTalesUiItemIcon.wholePixelsPerTexel(SIZE * perPixel,
                (SIZE + 2 * MARK_OVERFLOW) * perPixel, texels);
        return Math.max(1, ratio) * texels / perPixel;
    }

    static ChatHeadMarker.Data of(IChatComponent row) {
        if (row == null || !ChatLayoutMarker.isHeaderRow(row)) {
            return null;
        }
        for (Object value : row) {
            if (value instanceof IChatComponent) {
                ChatHeadMarker.Data head =
                        ChatHeadMarker.decode((IChatComponent)value);
                if (head != null) {
                    return head.avatar ? head : null;
                }
            }
        }
        return null;
    }

    static int headIndex(IChatComponent row) {
        int index = -1;
        for (Object value : row) {
            if (!(value instanceof IChatComponent)) {
                continue;
            }
            index++;
            ChatHeadMarker.Data head =
                    ChatHeadMarker.decode((IChatComponent)value);
            if (head != null && head.avatar) {
                return index;
            }
        }
        return -1;
    }
}
