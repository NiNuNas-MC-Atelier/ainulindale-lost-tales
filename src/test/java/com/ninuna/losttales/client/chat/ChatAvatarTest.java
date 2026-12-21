package com.ninuna.losttales.client.chat;

import static org.junit.Assert.assertEquals;

import com.ninuna.losttales.gui.style.LostTalesUiCornerMark;
import org.junit.Test;

public final class ChatAvatarTest {

    @Test
    public void theAvatarIsTheFaceAtTwoPixelsATexel() {
        assertEquals(16, ChatAvatar.SIZE);
        assertEquals(2 * LostTalesChatOverlayRenderer.HEAD_SIZE,
                ChatAvatar.SIZE);
    }

    @Test
    public void theIconIsTheAvatarAndItsSphere() {
        assertEquals(ChatAvatar.SIZE + LostTalesUiCornerMark.OVERHANG_X,
                ChatAvatar.ICON_WIDTH);
    }

    @Test
    public void aMarkIsAsLargeAsTheAvatarOnTheDisplaysGrid() {
        assertEquals(15.0F, ChatAvatar.markSize(2.0F), 1.0E-4F);
        assertEquals(50.0F / 3.0F, ChatAvatar.markSize(3.0F), 1.0E-4F);
        assertEquals(15.0F, ChatAvatar.markSize(4.0F), 1.0E-4F);
        assertEquals(10.0F, ChatAvatar.markSize(1.0F), 1.0E-4F);
    }

    @Test
    public void theAvatarIsCentredAcrossTheNameAndTheFirstWords() {
        assertEquals(6, ChatAvatar.top(0, 16, 12));
        assertEquals(106, ChatAvatar.top(100, 16, 12));
        assertEquals(5, ChatAvatar.top(0, 15, 12));
        assertEquals(7, ChatAvatar.top(0, 18, 12));
        assertEquals(10, ChatAvatar.top(0, 24, 12));
    }
}
