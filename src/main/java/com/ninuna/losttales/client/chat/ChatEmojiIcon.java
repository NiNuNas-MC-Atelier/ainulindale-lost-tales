package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.emoji.ChatEmoji;
import net.minecraft.client.Minecraft;

public final class ChatEmojiIcon {
    public static final int SIZE = ChatEmoji.SPRITE_SIZE;

    private ChatEmojiIcon() {}

    public static void draw(Minecraft minecraft, ChatEmoji emoji, int x, int y,
                            int alpha) {
        if (minecraft != null && emoji != null) {
            ChatInlineIcons.drawEmoji(minecraft, emoji, x, y, SIZE, alpha);
        }
    }
}
