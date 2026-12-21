package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.gui.style.LostTalesDisplayPixels;
import net.minecraft.client.gui.FontRenderer;

final class ChatTrailingStrip {
    final int x;
    final int y;
    final float fractionX;
    final float fractionY;
    final int room;

    private ChatTrailingStrip(int x, int y, float fractionX, float fractionY,
                              int room) {
        this.x = x;
        this.y = y;
        this.fractionX = fractionX;
        this.fractionY = fractionY;
        this.room = room;
    }

    static ChatTrailingStrip of(ChatFrame frame, FontRenderer font) {
        ChatTimestampColumn columns = ChatTimestampColumn.of(frame, font);
        double originX = LostTalesDisplayPixels.snap(
                frame.contentLeft() + columns.messageX() * frame.scale);
        double originY = frame.linesBaseline();
        int wholeX = (int)Math.floor(originX);
        int wholeY = (int)Math.floor(originY);
        int room = (int)Math.round(frame.contentWidth()
                - ChatMemberList.drawnWidth(frame) * frame.scale
                - (originX - frame.contentLeft())) - 6;
        return new ChatTrailingStrip(wholeX,
                wholeY + LostTalesChatOverlayRenderer.LINE_HEIGHT
                        - LostTalesChatOverlayRenderer.TEXT_OFFSET,
                (float)(originX - wholeX), (float)(originY - wholeY), room);
    }
}
