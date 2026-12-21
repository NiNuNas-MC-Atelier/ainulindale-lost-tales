package com.ninuna.losttales.client.chat;

import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentText;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public final class ChatChannelLinkMarkerTest {

    @Test
    public void aLinkRoundTripsItsPageColourAndLine() {
        ChatComponentText run = ChatChannelLinkMarker.apply(
                new ChatComponentText("#Faction"), 0x577F9D,
                "faction|scope:gondor", -12);
        assertTrue(ChatChannelLinkMarker.isMarker(run));
        ChatChannelLinkMarker.Data data = ChatChannelLinkMarker.decode(run);
        assertEquals(0x577F9D, data.color);
        assertEquals("faction|scope:gondor", data.pageId);
        assertEquals(-12, data.chatLineId);
        assertEquals(Integer.valueOf(0x577F9D),
                ChatChannelLinkMarker.colorOf(run));
        ChatComponentText whisper = ChatChannelLinkMarker.apply(
                new ChatComponentText("#Steve"), 0xA0DDD3,
                "whisper:Steve|Aragorn|own:b0000000-0000-0000-0000-00000000000b", 0);
        assertEquals("whisper:Steve|Aragorn|own:b0000000-0000-0000-0000-00000000000b",
                ChatChannelLinkMarker.decode(whisper).pageId);
        assertEquals(0, ChatChannelLinkMarker.decode(whisper).chatLineId);
    }

    @Test
    public void aLinkToAMessageCarriesTheServersIdAndItsPiecesActTogether() {
        ChatComponentText name = ChatChannelLinkMarker.applyMessage(
                new ChatComponentText("#Global"), 0x577F9D, "all", 1757522000000L);
        ChatChannelLinkMarker.Data data = ChatChannelLinkMarker.decode(name);
        assertEquals(1757522000000L, data.messageId);
        assertEquals(0, data.chatLineId);
        assertEquals("all", data.pageId);
        assertTrue(data.linksMessage());
        assertFalse(ChatChannelLinkMarker.isIconSlot(name));
        ChatComponentText slot = ChatChannelLinkMarker.applyMessage(
                new ChatComponentText(ChatChannelLinkMarker.ICON_SLOT),
                0x577F9D, "all", 1757522000000L);
        assertTrue(ChatChannelLinkMarker.isIconSlot(slot));
        assertTrue(ChatChannelLinkMarker.sameLink(name, slot));
        ChatComponentText plainSlot = ChatChannelLinkMarker.apply(
                new ChatComponentText(ChatChannelLinkMarker.ICON_SLOT),
                0x577F9D, "all", 0);
        assertFalse(ChatChannelLinkMarker.isIconSlot(plainSlot));
        assertFalse(ChatChannelLinkMarker.decode(plainSlot).linksMessage());
        assertFalse(ChatChannelLinkMarker.sameLink(name, plainSlot));
        assertTrue(ChatChannelLinkMarker.decode(ChatChannelLinkMarker.apply(
                new ChatComponentText("#Global"), 0, "all", -7)).linksMessage());
        assertEquals(0L, ChatChannelLinkMarker.decode(ChatChannelLinkMarker.applyMessage(
                new ChatComponentText("#Global"), 0, "all", 0L)).messageId);
        ChatComponentText negative = new ChatComponentText("x");
        negative.setChatStyle(negative.getChatStyle().setChatClickEvent(
                new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
                        "losttales-chat-link:000000:0:YWxs:-5")));
        assertNull(ChatChannelLinkMarker.decode(negative));
    }

    @Test
    public void nothingElseReadsAsALink() {
        ChatComponentText plain = new ChatComponentText("all");
        assertFalse(ChatChannelLinkMarker.isMarker(plain));
        assertNull(ChatChannelLinkMarker.decode(plain));
        assertNull(ChatChannelLinkMarker.colorOf(plain));
        ChatComponentText empty = ChatChannelLinkMarker.apply(
                new ChatComponentText("#"), 0, "", 1);
        assertFalse(ChatChannelLinkMarker.isMarker(empty));
        ChatComponentText other = new ChatComponentText("x");
        other.setChatStyle(other.getChatStyle().setChatClickEvent(
                new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
                        "losttales-chat-reply:ffffff:5")));
        assertNull(ChatChannelLinkMarker.decode(other));
        ChatComponentText broken = new ChatComponentText("x");
        broken.setChatStyle(broken.getChatStyle().setChatClickEvent(
                new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
                        "losttales-chat-link:zz:1:YWxs")));
        assertNull(ChatChannelLinkMarker.decode(broken));
        assertTrue(ChatChannelLinkMarker.isMarker(broken));
    }
}
