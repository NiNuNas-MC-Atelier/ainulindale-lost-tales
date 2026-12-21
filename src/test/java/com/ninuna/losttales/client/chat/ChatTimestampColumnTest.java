package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.gui.style.LostTalesUiInk;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class ChatTimestampColumnTest {

    private static final int WIDEST = 41 + 2 * ChatTimestampColumn.ITALIC_LEAN
            + LostTalesUiInk.SHADOW_OFFSET;

    @Test
    public void theAvatarStandsSevenPixelsFromEitherSide() {
        ChatTimestampColumn column = ChatTimestampColumn.forTimeWidth(0.0F);
        assertTrue(column.enabled);
        assertEquals(32, column.width);
        assertEquals(ChatTimestampColumn.AVATAR_GAP, column.avatarX(), 0.0F);
        assertEquals(7.0F, column.avatarX(), 0.0F);
        assertEquals(7.0F, column.separatorX()
                - (column.avatarX() + ChatAvatar.ICON_WIDTH), 0.0F);
        assertEquals(5.0F, column.messageX()
                - (column.separatorX() + ChatTimestampColumn.SEPARATOR_WIDTH),
                0.0F);
    }

    @Test
    public void aDrivenOutAreaTakesItsWordsToTheWindowsEdge() {
        ChatTimestampColumn whole = ChatTimestampColumn.forTimeWidth(0.0F);
        ChatTimestampColumn out = whole.drivenTo(0.0F);
        assertFalse(out.shows());
        assertEquals(ChatTimestampColumn.WORDS_GAP, out.messageX(), 0.0F);
        assertEquals(-ChatTimestampColumn.SEPARATOR_WIDTH, out.separatorX(),
                0.0F);
        ChatTimestampColumn half = whole.drivenTo(0.5F);
        assertTrue(half.shows());
        float travel = (whole.width + ChatTimestampColumn.SEPARATOR_WIDTH) / 2.0F;
        assertEquals(whole.messageX() - travel, half.messageX(), 1.0E-4F);
        assertEquals(whole.avatarX() - travel, half.avatarX(), 1.0E-4F);
        assertEquals(whole.separatorX() - travel, half.separatorX(), 1.0E-4F);
    }

    @Test
    public void theAreaHoldsTheWidestTimeAtEveryScale() {
        assertEquals(32, width(0.5F, 2.0F));
        assertEquals(34, width(2.0F / 3.0F, 3.0F));
        assertEquals(38, width(0.75F, 4.0F));
        assertEquals(40, width(0.8F, 5.0F));
        assertEquals(50, width(1.0F, 1.0F));
    }

    @Test
    public void aWiderAreaCentresTheAvatar() {
        ChatTimestampColumn scaleThree = ChatTimestampColumn.forTimeWidth(
                ChatTimestampColumn.timeRoom(WIDEST, 2.0F / 3.0F, 3.0F));
        assertEquals(8.0F, scaleThree.avatarX(), 0.0F);
        assertEquals(8.0F, scaleThree.separatorX()
                - (scaleThree.avatarX() + ChatAvatar.ICON_WIDTH), 0.0F);
        ChatTimestampColumn scaleFour = ChatTimestampColumn.forTimeWidth(
                ChatTimestampColumn.timeRoom(WIDEST, 0.75F, 4.0F));
        assertEquals(10.0F, scaleFour.avatarX(), 0.0F);
        assertEquals(10.0F, scaleFour.separatorX()
                - (scaleFour.avatarX() + ChatAvatar.ICON_WIDTH), 0.0F);
        assertEquals(scaleFour.width + ChatTimestampColumn.SEPARATOR_WIDTH
                + ChatTimestampColumn.WORDS_GAP, scaleFour.messageX(), 0.0F);
    }

    @Test
    public void aTimeIsCentredByItsInk() {
        ChatTimestampColumn column = ChatTimestampColumn.forTimeWidth(0.0F);
        assertEquals(7.0F, column.timeX(18.0F), 0.0F);
    }

    @Test
    public void theFeedIsOnlyItsEdgeGap() {
        ChatTimestampColumn column = ChatTimestampColumn.feed();
        assertFalse(column.enabled);
        assertEquals(ChatTimestampColumn.EDGE_GAP, column.messageX(), 0.0F);
    }

    @Test
    public void aFeedLineKeepsTwoClearPixelsPastTheMentionBar() {
        assertEquals(2.0F, ChatTimestampColumn.EDGE_GAP
                - LostTalesChatOverlayRenderer.MENTION_BAR_WIDTH, 0.0F);
        float band = 106.0F;
        float room = ChatTimestampColumn.feedRowRoom(band);
        assertEquals(ChatTimestampColumn.EDGE_GAP,
                band - ChatTimestampColumn.EDGE_GAP - room, 0.0F);
        assertEquals(room - 40.0F,
                ChatFeedAlignment.RIGHT.rowShift(room, 0.0F, 40.0F), 0.0F);
    }

    private static int width(float smallScale, float displayPixelsPerPixel) {
        return ChatTimestampColumn.forTimeWidth(ChatTimestampColumn.timeRoom(
                WIDEST, smallScale, displayPixelsPerPixel)).width;
    }
}
