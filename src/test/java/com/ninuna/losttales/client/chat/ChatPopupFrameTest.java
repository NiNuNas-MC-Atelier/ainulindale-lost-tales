package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.style.LostTalesUiWindowFrame;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public final class ChatPopupFrameTest {
    @Test
    public void aPopupWearsTheWindowFrameInsideItsFootprint() {
        assertEquals(LostTalesUiWindowFrame.WIDTH,
                WindowStyle.POPUP_FRAME);
        assertEquals("the frame and two clear pixels",
                LostTalesUiWindowFrame.WIDTH + 2,
                WindowStyle.POPUP_INSET);
    }

    @Test
    public void aOneLinePopupIsSixteenPixelsTall() {
        assertEquals(16, WindowStyle.POPUP_LINE_HEIGHT);
    }
}
