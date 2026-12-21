package com.ninuna.losttales.chat;

import com.ninuna.losttales.gui.style.LostTalesColors;
import org.junit.After;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public final class ChatChannelRegistryTest {

    private static final String CUSTOM_ID = "losttales_test_channel";

    @After
    public void tearDown() {
        ChatChannel.resetToBuiltIn();
    }

    @Test
    public void theBuiltInChannelsAreInForceBeforeAnythingIsRegistered() {
        List<ChatChannel> built = Arrays.asList(ChatChannel.GLOBAL,
                ChatChannel.PROXIMITY, ChatChannel.FELLOWSHIP, ChatChannel.FACTION,
                ChatChannel.OOC, ChatChannel.OPERATOR, ChatChannel.CONSOLE,
                ChatChannel.SERVER_LOG, ChatChannel.WHISPER);
        List<ChatChannel> inForce = Arrays.asList(ChatChannel.values());

        assertEquals(built.size(), inForce.size());
        assertTrue(inForce.containsAll(built));
    }

    @Test
    public void aRegisteredChannelIsFoundByItsId() {
        ChatChannel custom = register();

        assertSame(custom, ChatChannel.fromId(CUSTOM_ID));
        assertSame("and however it is spelled",
                custom, ChatChannel.fromId("  " + CUSTOM_ID.toUpperCase() + " "));
        assertTrue(Arrays.asList(ChatChannel.values()).contains(custom));
    }

    @Test
    public void aRegisteredChannelIsPresentedAfterTheBuiltIns() {
        ChatChannel custom = register();
        List<ChatChannel> order = ChatChannel.presentationOrder();

        assertEquals("it comes last", custom, order.get(order.size() - 1));
        assertEquals("the built-ins keep their own order",
                ChatChannel.GLOBAL, order.get(0));
        assertFalse("whispers are still not a row of their own",
                order.contains(ChatChannel.WHISPER));
    }

    @Test
    public void aRegisteredChannelCarriesTheFactsAChannelIsDecidedBy() {
        ChatChannel custom = register();

        assertEquals(ChatRecipientRule.EVERYONE, custom.getRecipientRule());
        assertEquals(ChatChannelAccess.NONE, custom.getAccess());
        assertEquals(ChatPresentationMode.OUT_OF_CHARACTER,
                custom.getPresentation());
        assertEquals(ChatChannelScope.NONE, custom.getScope());
        assertFalse(custom.isScoped());
        assertFalse(custom.isBridgeable());
    }

    @Test
    public void anIdIsNeverRegisteredTwice() {
        register();
        try {
            register();
            fail("the same id was registered twice");
        } catch (IllegalStateException expected) {
            assertTrue(expected.getMessage().contains(CUSTOM_ID));
        }
        try {
            ChatChannel.register(new ChatChannelDescriptor(
                    ChatChannel.GLOBAL.getId(), "Impostor",
                    ChatPresentationMode.OUT_OF_CHARACTER,
                    ChatRecipientRule.EVERYONE, ChatChannelAccess.NONE, 0, false, ChatChannelScope.NONE));
            fail("a built-in id was taken over");
        } catch (IllegalStateException expected) {
            assertTrue(expected.getMessage().contains(ChatChannel.GLOBAL.getId()));
        }
    }

    @Test
    public void resettingKeepsTheBuiltInsAndDropsTheRest() {
        int builtIn = ChatChannel.values().length;
        register();
        assertEquals(builtIn + 1, ChatChannel.values().length);

        ChatChannel.resetToBuiltIn();

        assertEquals(builtIn, ChatChannel.values().length);
        assertSame("a built-in is the same channel it always was",
                ChatChannel.GLOBAL, ChatChannel.fromId("global"));
        assertEquals("and the one the config named is gone",
                null, ChatChannel.fromId(CUSTOM_ID));

        assertSame(ChatChannel.fromId(CUSTOM_ID), null);
        register();
        assertEquals(builtIn + 1, ChatChannel.values().length);
    }

    @Test
    public void anUnknownIdNamesNothing() {
        assertEquals(null, ChatChannel.fromId("discord"));
        assertEquals(null, ChatChannel.fromId("nothing_named_this"));
    }

    private static ChatChannel register() {
        return ChatChannel.register(new ChatChannelDescriptor(
                CUSTOM_ID, "Test", ChatPresentationMode.OUT_OF_CHARACTER,
                ChatRecipientRule.EVERYONE, ChatChannelAccess.NONE,
                LostTalesColors.rgb(LostTalesColors.HONEY), false, ChatChannelScope.NONE));
    }
}
