package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatNarrator;
import com.ninuna.losttales.chat.ChatPresence;
import com.ninuna.losttales.gui.style.LostTalesUiCornerCut;
import com.ninuna.losttales.gui.style.LostTalesUiCornerMark;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

public final class ChatPresenceMarkTest {

    private static final int HEAD = 8;

    @Test
    public void theMarkStandsPastTheHeadsRightEdgeAndItsBottom() {
        assertEquals(5, LostTalesUiCornerMark.SIZE);
        assertEquals(3, LostTalesUiCornerMark.INSET_X);
        assertEquals(4, LostTalesUiCornerMark.INSET_Y);
        int left = HEAD - LostTalesUiCornerMark.INSET_X;
        int top = HEAD - LostTalesUiCornerMark.INSET_Y;
        assertEquals(HEAD + 2, left + LostTalesUiCornerMark.SIZE);
        assertEquals(HEAD + 1, top + LostTalesUiCornerMark.SIZE);
        assertEquals(2, LostTalesUiCornerMark.OVERHANG_X);
        assertEquals(1, LostTalesUiCornerMark.OVERHANG_Y);
    }

    @Test
    public void theCutIsTheMarksShapeGrownByAPixel() throws Exception {
        BufferedImage sheet = readSheet();
        int markX = HEAD - LostTalesUiCornerMark.INSET_X;
        int markY = HEAD - LostTalesUiCornerMark.INSET_Y;
        LostTalesUiCornerCut cut = ChatPresenceMark.cutFor(0.0F, 0.0F, HEAD);
        LostTalesUiSheet[] marks = {
                LostTalesUiSheet.PRESENCE_ONLINE,
                LostTalesUiSheet.PRESENCE_AWAY,
                LostTalesUiSheet.PRESENCE_BUSY,
                LostTalesUiSheet.PRESENCE_OFFLINE,
                LostTalesUiSheet.PRESENCE_SELECTED,
        };
        for (LostTalesUiSheet mark : marks) {
            for (int row = 0; row < LostTalesUiCornerMark.SIZE; row++) {
                assertEquals(mark + " row " + row,
                        LostTalesUiCornerMark.SPHERE_INK_LEFT[row],
                        firstInk(sheet, mark, row));
            }
            for (int y = 0; y < HEAD; y++) {
                for (int x = 0; x < HEAD; x++) {
                    boolean nearInk = false;
                    for (int dy = -1; dy <= 1 && !nearInk; dy++) {
                        for (int dx = -1; dx <= 1 && !nearInk; dx++) {
                            if (Math.abs(dx) + Math.abs(dy) > 1) {
                                continue;
                            }
                            int sx = x + dx - markX;
                            int sy = y + dy - markY;
                            nearInk = sx >= 0 && sy >= 0
                                    && sx < LostTalesUiCornerMark.SIZE
                                    && sy < LostTalesUiCornerMark.SIZE
                                    && inked(sheet, mark, sx, sy);
                        }
                    }
                    assertEquals(mark + " at " + x + "," + y, nearInk,
                            CornerCuts.cuts(cut, x, y));
                }
            }
        }
        assertFalse(CornerCuts.cuts(cut, markX, markY - 1));
        assertFalse(CornerCuts.cuts(cut, markX - 1, markY));
        assertTrue(CornerCuts.cuts(cut, markX + 1, markY - 1));
        assertTrue(CornerCuts.cuts(cut, markX - 1, markY + 1));
    }

    private static int firstInk(BufferedImage sheet, LostTalesUiSheet cell,
                                int row) {
        for (int x = 0; x < cell.getWidth(); x++) {
            if (inked(sheet, cell, x, row)) {
                return x;
            }
        }
        return cell.getWidth();
    }

    private static boolean inked(BufferedImage sheet, LostTalesUiSheet cell,
                                 int x, int y) {
        int argb = sheet.getRGB(cell.getTextureU() + x,
                cell.getTextureV() + y);
        return (argb >>> 24) > 0;
    }

    private static BufferedImage readSheet() throws Exception {
        InputStream stream = ChatPresenceMarkTest.class.getResourceAsStream(
                "/assets/losttales/" + LostTalesUiSheet.TEXTURE_PATH);
        assertTrue("The window sheet is missing", stream != null);
        try {
            return ImageIO.read(stream);
        } finally {
            stream.close();
        }
    }

    @Test
    public void everyVoiceThatCanBeOnlineWearsAMark() {
        UUID player = UUID.randomUUID();
        assertTrue(ChatPresenceMark.wears(ownHead(ChatHeadMarker.encode(
                player, true, null, "", "", 0, 0))));
        assertTrue(ChatPresenceMark.wears(ownHead(ChatHeadMarker.encode(
                player, false, UUID.randomUUID(), "skin", "", 0, 0))));
        assertTrue(ChatPresenceMark.wears(ownHead(ChatHeadMarker.encode(
                LostTalesChatMessagePacket.SERVER_SENDER_ID, true, null, "",
                "", 0, 0))));
        assertFalse(ChatPresenceMark.wears(ownHead(ChatHeadMarker.encodeNpc(
                player, "skin", "", 0, 0))));
        assertFalse(ChatPresenceMark.wears(ownHead(ChatHeadMarker.encode(
                LostTalesChatMessagePacket.CLIENT_SENDER_ID, true, null, "",
                "", 0, 0))));
        assertFalse(ChatPresenceMark.wears(ownHead(ChatHeadMarker.encode(
                LostTalesChatMessagePacket.DISCORD_SENDER_ID, true, null, "",
                "", 0, 0))));
        assertFalse(ChatPresenceMark.wears(ownHead(ChatHeadMarker.encode(
                player, false, UUID.randomUUID(), ChatNarrator.SKIN_ID, "", 0, 0))));
        assertFalse(ChatPresenceMark.wears(
                ChatHeadMarker.Data.head(player, true, false, "")));
        assertFalse(ChatPresenceMark.wears(
                ChatHeadMarker.Data.head(player, false, false, "skin")));
        assertFalse(ChatPresenceMark.wears(null));
    }

    @Test
    public void aDiscordMemberWearsAStatusOnlyWhileTheServerFollowsThem() {
        UUID member = LostTalesChatMessagePacket.discordSenderId("80351110224678912");
        try {
            assertFalse(ChatPresenceMark.hasStatus(member, false, false));
            ClientChatPresence.setDiscordStatuses(true);
            assertTrue(ChatPresenceMark.hasStatus(member, false, false));
            assertEquals(ChatPresence.OFFLINE,
                    ChatPresenceMark.statusOf(member, true, null));
            assertFalse(ChatPresenceMark.hasStatus(
                    LostTalesChatMessagePacket.DISCORD_SENDER_ID, false, false));
        } finally {
            ClientChatPresence.clear();
        }
    }

    @Test
    public void theServerIsOnlineAndAnUnnamedCharacterIsOffline() {
        assertEquals(ChatPresence.ONLINE, ChatPresenceMark.statusOf(
                LostTalesChatMessagePacket.SERVER_SENDER_ID, true, null));
        assertEquals(ChatPresence.OFFLINE, ChatPresenceMark.statusOf(
                UUID.randomUUID(), false, null));
        assertFalse(ChatPresenceMark.hasStatus(null, false, false));
        assertFalse(ChatPresenceMark.hasStatus(UUID.randomUUID(), true, false));
        assertFalse(ChatPresenceMark.hasStatus(UUID.randomUUID(), false, true));
    }

    @Test
    public void aLinesOwnHeadNamesItsCharacter() {
        UUID player = UUID.randomUUID();
        UUID character = UUID.randomUUID();
        ChatHeadMarker.Data head = ownHead(ChatHeadMarker.encode(player,
                false, character, "skin", "hello", 0x123456, 0xA94B54));
        assertEquals(character, head.characterId);
        assertFalse(head.quoted);
        assertEquals("skin", head.skinId);
        assertEquals(0xA94B54, head.nameColor);
        assertEquals(null, ownHead(ChatHeadMarker.encode(player, true,
                character, "", "", 0, 0)).characterId);
    }

    private static ChatHeadMarker.Data ownHead(String value) {
        net.minecraft.util.ChatComponentText slot =
                new net.minecraft.util.ChatComponentText("  ");
        slot.setChatStyle(new net.minecraft.util.ChatStyle().setChatClickEvent(
                new net.minecraft.event.ClickEvent(
                        net.minecraft.event.ClickEvent.Action.SUGGEST_COMMAND,
                        value)));
        return ChatHeadMarker.decode(slot);
    }

    @Test
    public void everyPresenceHasItsOwnMark() {
        assertEquals(LostTalesUiSheet.PRESENCE_ONLINE,
                ChatPresenceMark.markOf(ChatPresence.ONLINE));
        assertEquals(LostTalesUiSheet.PRESENCE_AWAY,
                ChatPresenceMark.markOf(ChatPresence.AWAY));
        assertEquals(LostTalesUiSheet.PRESENCE_BUSY,
                ChatPresenceMark.markOf(ChatPresence.DO_NOT_DISTURB));
        assertEquals(LostTalesUiSheet.PRESENCE_OFFLINE,
                ChatPresenceMark.markOf(ChatPresence.OFFLINE));
        assertEquals(LostTalesUiSheet.PRESENCE_OFFLINE,
                ChatPresenceMark.markOf(ChatPresence.INVISIBLE));
        assertEquals(LostTalesUiSheet.PRESENCE_OFFLINE,
                ChatPresenceMark.markOf(null));
        assertNotSame(LostTalesUiSheet.PRESENCE_SELECTED,
                ChatPresenceMark.markOf(ChatPresence.ONLINE));
    }

    @Test
    public void theMarksAreTheSheetsOwnSize() {
        LostTalesUiSheet[] marks = {
                LostTalesUiSheet.PRESENCE_ONLINE,
                LostTalesUiSheet.PRESENCE_AWAY,
                LostTalesUiSheet.PRESENCE_BUSY,
                LostTalesUiSheet.PRESENCE_OFFLINE,
                LostTalesUiSheet.PRESENCE_SELECTED,
        };
        for (LostTalesUiSheet mark : marks) {
            assertEquals(mark.name(), LostTalesUiCornerMark.SIZE,
                    mark.getWidth());
            assertEquals(mark.name(), LostTalesUiCornerMark.SIZE,
                    mark.getHeight());
        }
    }

    @Test
    public void everyStatusButOnlineWearsAShapeOfItsOwn() throws Exception {
        BufferedImage sheet = readSheet();
        LostTalesUiSheet[] shaped = {
                LostTalesUiSheet.PRESENCE_AWAY,
                LostTalesUiSheet.PRESENCE_BUSY,
                LostTalesUiSheet.PRESENCE_OFFLINE,
        };
        java.util.Set<String> hollows = new java.util.HashSet<String>();
        for (LostTalesUiSheet mark : shaped) {
            StringBuilder hollow = new StringBuilder();
            for (int y = 0; y < LostTalesUiCornerMark.SIZE; y++) {
                for (int x = 0; x < LostTalesUiCornerMark.SIZE; x++) {
                    boolean solid = opaque(sheet, LostTalesUiSheet.PRESENCE_ONLINE,
                            x, y);
                    hollow.append(solid && !opaque(sheet, mark, x, y) ? '#' : '.');
                }
            }
            assertTrue(mark.name(), hollow.indexOf("#") >= 0);
            assertTrue(mark.name(), hollows.add(hollow.toString()));
        }
    }

    private static boolean opaque(BufferedImage sheet, LostTalesUiSheet cell,
                                  int x, int y) {
        return sheet.getRGB(cell.getTextureU() + x, cell.getTextureV() + y)
                >>> 24 == 0xFF;
    }
}
