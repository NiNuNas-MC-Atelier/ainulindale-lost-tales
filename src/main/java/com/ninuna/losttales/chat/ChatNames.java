package com.ninuna.losttales.chat;

import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import com.ninuna.losttales.util.LostTalesWords;
import java.util.UUID;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;

public final class ChatNames {
    public static final String SERVER_KEY = "chat.losttales.server.name";
    public static final String CLIENT_KEY = "chat.losttales.client.name";
    public static final String NARRATOR_KEY = "chat.losttales.narrator";
    public static final String UNSEEN_VOICE_KEY = "chat.losttales.unseen_voice";
    public static final String FACTION_CHAT_KEY = "chat.losttales.channel.faction.of";

    private ChatNames() {}

    public static String channel(LostTalesWords words, ChatChannel channel) {
        if (channel == null) {
            return "";
        }
        String key = channel.getNameKey();
        if (key.length() == 0) {
            return channel.getDisplayName();
        }
        String said = words.format(key);
        return said == null || said.length() == 0 || said.equals(key)
                ? channel.getDisplayName() : said;
    }

    public static IChatComponent channelComponent(ChatChannel channel) {
        if (channel == null) {
            return new ChatComponentText("");
        }
        String key = channel.getNameKey();
        return key.length() == 0 ? new ChatComponentText(channel.getDisplayName())
                : new ChatComponentTranslation(key);
    }

    public static String factionChat(LostTalesWords words, String factionName) {
        return words.format(FACTION_CHAT_KEY, factionName);
    }

    public static String server(LostTalesWords words) {
        return words.format(SERVER_KEY);
    }

    public static String client(LostTalesWords words) {
        return words.format(CLIENT_KEY);
    }

    public static String narrator(LostTalesWords words) {
        return words.format(NARRATOR_KEY);
    }

    public static String unseenVoice(LostTalesWords words) {
        return words.format(UNSEEN_VOICE_KEY);
    }

    public static String sender(LostTalesWords words, UUID senderId,
                                String skinId, String signed) {
        if (LostTalesChatMessagePacket.isServerSender(senderId)) {
            return server(words);
        }
        if (LostTalesChatMessagePacket.isClientSender(senderId)) {
            return client(words);
        }
        if (ChatNarrator.SENDER_ID.equals(senderId)
                || ChatNarrator.isNarratorSkin(skinId)) {
            return narrator(words);
        }
        if (ChatUnseenVoice.SENDER_ID.equals(senderId)) {
            return unseenVoice(words);
        }
        return signed == null ? "" : signed;
    }
}
