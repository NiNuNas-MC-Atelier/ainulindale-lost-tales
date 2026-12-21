package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.chat.ChatAccountRole;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatMentions;
import com.ninuna.losttales.chat.ChatNamedPlayer;
import com.ninuna.losttales.chat.ChatPresentationMode;
import com.ninuna.losttales.chat.ChatRoleCatalog;
import com.ninuna.losttales.compat.discord.DiscordMemberDirectory;
import com.ninuna.losttales.compat.discord.LostTalesDiscordBridge;
import com.ninuna.losttales.network.packet.LostTalesChatMembersPacket;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;

final class ChatMentionTargets {
    private ChatMentionTargets() {}

    static List<ChatNamedPlayer> of(EntityPlayerMP sender, ChatNamedPlayer senderAs,
                                    ChatChannel channel, String scope,
                                    ChatNamedPlayer whisperPartner,
                                    String message) {
        if (sender == null || channel == null || message == null
                || message.indexOf('@') < 0) {
            return Collections.emptyList();
        }
        List<ChatNamedPlayer> candidates;
        if (channel == ChatChannel.WHISPER) {
            candidates = new ArrayList<ChatNamedPlayer>(2);
            candidates.add(senderAs);
            if (whisperPartner != null) {
                candidates.add(whisperPartner);
            }
        } else {
            candidates = candidatesOf(
                    ChatMemberDirectory.answerFor(sender, channel, scope).members);
        }
        return ChatMentions.reached(message, candidates,
                ChatNamedPlayer.MAX_PER_LINE);
    }

    static List<String> rolesOf(String message) {
        if (message == null || message.indexOf('@') < 0) {
            return Collections.emptyList();
        }
        Map<String, List<String>> names = new LinkedHashMap<String, List<String>>();
        for (ChatAccountRole role : ChatRoleCatalog.server().roles()) {
            if (role.isMentionable()) {
                names.put(role.getId(), role.serverMentionNames());
            }
        }
        return ChatMentions.reachedRoles(message, names,
                ChatAccountRole.MAX_MENTIONS_PER_LINE);
    }

    static List<ChatNamedPlayer> ofDiscordLine(ChatChannel channel,
                                               String factionScope,
                                               Collection<EntityPlayerMP> reached,
                                               String message) {
        if (channel == null || message == null || message.indexOf('@') < 0) {
            return Collections.emptyList();
        }
        if (reached != null) {
            for (EntityPlayerMP player : reached) {
                if (player != null && player.getUniqueID() != null) {
                    return ChatLinePipeline.membersNamed(player, channel,
                            factionScope == null ? "" : factionScope, message, false);
                }
            }
        }
        List<ChatNamedPlayer> candidates = new ArrayList<ChatNamedPlayer>();
        for (DiscordMemberDirectory.Seen seen : LostTalesDiscordBridge.getInstance()
                .membersSeeing(channel, factionScope == null ? "" : factionScope)) {
            UUID senderId = LostTalesChatMessagePacket.discordSenderId(seen.userId);
            if (!LostTalesChatMessagePacket.DISCORD_SENDER_ID.equals(senderId)) {
                candidates.add(ChatNamedPlayer.account(senderId, seen.name));
            }
        }
        return ChatMentions.reached(message, candidates,
                ChatNamedPlayer.MAX_PER_LINE);
    }

    static List<ChatNamedPlayer> candidatesOf(
            List<LostTalesChatMembersPacket.Member> members) {
        List<ChatNamedPlayer> candidates = new ArrayList<ChatNamedPlayer>(
                members.size());
        for (LostTalesChatMembersPacket.Member member : members) {
            if (member == null || member.isNpc()
                    || member.getPlayerId() == null
                    || LostTalesChatMessagePacket.isSystemSender(member.getPlayerId())) {
                continue;
            }
            ChatNamedPlayer named = new ChatNamedPlayer(member.getPlayerId(),
                    member.getAccount(), member.getCharacterId(),
                    member.getName(), member.getSkinId());
            if (named.isValid()) {
                candidates.add(named);
            }
        }
        return candidates;
    }
}
