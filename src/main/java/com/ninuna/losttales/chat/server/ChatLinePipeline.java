package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.chat.ChatAction;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatMessageValidator;
import com.ninuna.losttales.chat.ChatNamedPlayer;
import com.ninuna.losttales.chat.moderation.ChatMuteEntry;
import com.ninuna.losttales.chat.moderation.ChatMuteStorage;
import com.ninuna.losttales.network.server.LostTalesRequestRateLimiter;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;

public final class ChatLinePipeline {
    public enum Source { PLAYER, NARRATOR, DISCORD, SERVER }

    private ChatLinePipeline() {}

    public static ChatMuteEntry muteOf(UUID senderId) {
        MinecraftServer server = MinecraftServer.getServer();
        if (senderId == null || server == null) {
            return null;
        }
        try {
            return server.worldServerForDimension(0) == null ? null
                    : ChatMuteStorage.get(server.worldServerForDimension(0))
                            .getActiveMute(senderId, System.currentTimeMillis());
        } catch (RuntimeException exception) {
            LostTalesChatService.noteStorageFailure("the mute list", exception);
            return null;
        }
    }

    public static boolean isMuted(EntityPlayerMP player) {
        return player != null && muteOf(player.getUniqueID()) != null;
    }

    public static boolean withinBudget(Source source, UUID senderId,
                                       LostTalesRequestRateLimiter.RequestType type,
                                       String what) {
        if (source != Source.DISCORD) {
            return true;
        }
        if (LostTalesRequestRateLimiter.allowSender(senderId, type)) {
            return true;
        }
        LostTalesRequestRateLimiter.logSenderRateLimited(senderId, type, what);
        return false;
    }

    public static String words(String message, boolean action) {
        String kept = action ? ChatAction.sentence(message) : message;
        return ChatMessageValidator.isValid(kept) ? kept : null;
    }

    public static boolean callsRoles(Source source, boolean forward) {
        return !forward && (source == Source.PLAYER || source == Source.NARRATOR);
    }

    static List<String> rolesOf(Source source, boolean forward, String message) {
        return callsRoles(source, forward) ? ChatMentionTargets.rolesOf(message)
                : Collections.<String>emptyList();
    }

    static List<ChatNamedPlayer> membersNamed(EntityPlayerMP viewer, ChatChannel channel,
                                              String scope, String message,
                                              boolean forward) {
        if (forward || viewer == null) {
            return Collections.emptyList();
        }
        return ChatMentionTargets.of(viewer, null, channel, scope, null, message);
    }
}
