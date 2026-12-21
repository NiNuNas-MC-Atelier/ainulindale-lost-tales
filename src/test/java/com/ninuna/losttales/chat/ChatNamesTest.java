package com.ninuna.losttales.chat;

import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import com.ninuna.losttales.util.EnglishWords;
import com.ninuna.losttales.util.LostTalesWords;
import java.util.UUID;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public final class ChatNamesTest {
    private static final LostTalesWords GERMAN = new LostTalesWords() {
        @Override
        public String format(String key, Object... arguments) {
            if (ChatNames.FACTION_CHAT_KEY.equals(key)) {
                return arguments[0] + "-Chat";
            }
            return "de:" + key;
        }
    };

    @Test
    public void everyBuiltInChannelIsNamedByItsLangLine() {
        for (ChatChannel channel : ChatChannel.values()) {
            if (ChatChannel.isBuiltIn(channel)) {
                assertEquals("chat.losttales.channel." + channel.getId(),
                        channel.getNameKey());
                assertEquals("de:" + channel.getNameKey(),
                        ChatNames.channel(GERMAN, channel));
                assertEquals(channel.getDisplayName(),
                        ChatNames.channel(EnglishWords.INSTANCE, channel));
            }
        }
        assertEquals("Whisper", ChatNames.channel(EnglishWords.INSTANCE, ChatChannel.WHISPER));
        assertEquals("", ChatNames.channel(GERMAN, null));
    }

    @Test
    public void aServersOwnChannelReadsAsItsConfigNamesIt() {
        ChatChannelDescriptor trade = new ChatChannelDescriptor("trade", "Trade",
                ChatPresentationMode.OUT_OF_CHARACTER, ChatRecipientRule.EVERYONE,
                ChatChannelAccess.NONE, 0xC9A227, false, ChatChannelScope.NONE);
        assertEquals("", trade.getNameKey());
        ChatChannel.installDefined(java.util.Collections.singletonList(trade), null);
        try {
            assertEquals("Trade", ChatNames.channel(GERMAN, ChatChannel.fromId("trade")));
        } finally {
            ChatChannel.resetToBuiltIn();
        }
    }

    @Test
    public void aChannelTheLangFileDoesNotNameKeepsItsEnglishName() {
        LostTalesWords none = new LostTalesWords() {
            @Override
            public String format(String key, Object... arguments) {
                return key;
            }
        };
        assertEquals("OOC Chat", ChatNames.channel(none, ChatChannel.OOC));
    }

    @Test
    public void aFactionsChatIsNamedByTheFactionInTheSameWords() {
        assertEquals("Gondor Chat", ChatNames.factionChat(EnglishWords.INSTANCE, "Gondor"));
        assertEquals("Gondor-Chat", ChatNames.factionChat(GERMAN, "Gondor"));
    }

    @Test
    public void theVoicesAreNamedByTheirWordsWhateverTheLineWasSignedWith() {
        assertEquals("Server", ChatNames.server(EnglishWords.INSTANCE));
        assertEquals("Client", ChatNames.client(EnglishWords.INSTANCE));
        assertEquals(ChatNarrator.NAME, ChatNames.narrator(EnglishWords.INSTANCE));
        assertEquals("de:" + ChatNames.SERVER_KEY, ChatNames.sender(GERMAN,
                LostTalesChatMessagePacket.SERVER_SENDER_ID, "", "Server"));
        assertEquals("de:" + ChatNames.CLIENT_KEY, ChatNames.sender(GERMAN,
                LostTalesChatMessagePacket.CLIENT_SENDER_ID, "", "Client"));
        assertEquals("de:" + ChatNames.NARRATOR_KEY, ChatNames.sender(GERMAN,
                ChatNarrator.SENDER_ID, "", ChatNarrator.NAME));
        assertEquals("de:" + ChatNames.NARRATOR_KEY, ChatNames.sender(GERMAN,
                UUID.randomUUID(), ChatNarrator.SKIN_ID, ChatNarrator.NAME));
        UUID player = UUID.randomUUID();
        assertEquals("Server", ChatNames.sender(GERMAN, player, "", "Server"));
        assertEquals("Narrator", ChatNames.sender(GERMAN, player, "", "Narrator"));
        assertEquals("Aldric", ChatNames.sender(GERMAN, null, null, "Aldric"));
        assertEquals("", ChatNames.sender(GERMAN, player, "", null));
    }
}
