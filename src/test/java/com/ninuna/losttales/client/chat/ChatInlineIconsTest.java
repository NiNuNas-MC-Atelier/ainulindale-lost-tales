package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.share.ChatShareKind;
import com.ninuna.losttales.gui.style.LostTalesUiItemIcon;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public final class ChatInlineIconsTest {

    private static final int TEXELS = LostTalesUiItemIcon.ICON_TEXELS;
    private static final double BOX = ChatInlineIcons.CONTENT_SIZE;
    private static final double ROOM = BOX + 2 * LostTalesUiItemIcon.ITEM_OVERFLOW;

    private static int pixelsPerTexel(int guiScale) {
        return LostTalesUiItemIcon.wholePixelsPerTexel(BOX * guiScale,
                ROOM * guiScale, TEXELS);
    }

    @Test
    public void theNearestWholeSizeWinsAndATieGoesToTheSmaller() {
        assertEquals(0, pixelsPerTexel(1));
        assertEquals(1, pixelsPerTexel(2));
        assertEquals(2, pixelsPerTexel(3));
        assertEquals(2, pixelsPerTexel(4));
        assertEquals(3, pixelsPerTexel(5));
        assertEquals(4, pixelsPerTexel(6));
        assertEquals(6, pixelsPerTexel(9));
    }

    @Test
    public void aSizePastTheRoomGivesWayToTheLargestThatFits() {
        assertEquals(1, LostTalesUiItemIcon.wholePixelsPerTexel(30, 30, TEXELS));
        assertEquals(2, LostTalesUiItemIcon.wholePixelsPerTexel(30, 32, TEXELS));
        assertEquals(2, LostTalesUiItemIcon.wholePixelsPerTexel(32, 34, TEXELS));
        assertEquals(0, LostTalesUiItemIcon.wholePixelsPerTexel(10, 12, TEXELS));
        assertEquals(0, LostTalesUiItemIcon.wholePixelsPerTexel(0, 12, TEXELS));
        assertEquals(0, LostTalesUiItemIcon.wholePixelsPerTexel(10, 12, 0));
    }

    @Test
    public void theSlotWidensOnlyWhereTheIconReachesPastTheBox() {
        assertEquals(10, ChatInlineIcons.itemSlotWidth(1));
        assertEquals(10, ChatInlineIcons.itemSlotWidth(2));
        assertEquals(11, ChatInlineIcons.itemSlotWidth(3));
        assertEquals(10, ChatInlineIcons.itemSlotWidth(4));
        assertEquals(10, ChatInlineIcons.itemSlotWidth(5));
        assertEquals(11, ChatInlineIcons.itemSlotWidth(6));
        assertEquals(11, ChatInlineIcons.itemSlotWidth(9));
        assertEquals(10, ChatInlineIcons.itemSlotWidth(0));
        assertEquals(10, ChatInlineIcons.itemSlotWidth(-1));
        assertTrue(2 * LostTalesUiItemIcon.ITEM_OVERFLOW
                <= LostTalesChatOverlayRenderer.LINE_HEIGHT
                        - LostTalesChatOverlayRenderer.CONTENT_BOX_HEIGHT);
        for (int factor = 1; factor <= 12; factor++) {
            int slot = ChatInlineIcons.itemSlotWidth(factor);
            assertTrue("factor " + factor,
                    slot >= ChatInlineIcons.SLOT_WIDTH
                            && slot <= ChatInlineIcons.SLOT_WIDTH
                                    + 2 * LostTalesUiItemIcon.ITEM_OVERFLOW);
        }
    }

    @Test
    public void anItemSlotDeclaresItsWidthAndAMarkerSlotIsMeasured() {
        ChatComponentText item =
                ChatShowcaseMarker.createIcon(ChatShareKind.ITEM, 7);
        assertEquals(11, ChatInlineIcons.declaredWidth(item, 3));
        assertEquals(10, ChatInlineIcons.declaredWidth(item, 2));
        ChatComponentText marker =
                ChatShowcaseMarker.createIcon(ChatShareKind.MARKER, 7);
        assertEquals(-1, ChatInlineIcons.declaredWidth(marker, 3));
        ChatComponentText name = ChatShowcaseMarker.createText(
                ChatShareKind.ITEM, 7, "Iron Sword", EnumChatFormatting.WHITE,
                0xFFFFFF);
        assertEquals(-1, ChatInlineIcons.declaredWidth(name, 3));
        assertEquals(-1, ChatInlineIcons.declaredWidth(
                new ChatComponentText("plain"), 3));
    }
}
