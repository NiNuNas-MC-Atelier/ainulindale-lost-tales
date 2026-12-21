package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.chat.ChatAction;
import com.ninuna.losttales.chat.ChatRoleCatalog;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatCommandText;
import com.ninuna.losttales.chat.ChatFellowship;
import com.ninuna.losttales.chat.ChatChannelAccess;
import com.ninuna.losttales.chat.ChatChannelGates;
import com.ninuna.losttales.chat.ChatChannelIconCatalog;
import com.ninuna.losttales.chat.ChatChannelScope;
import com.ninuna.losttales.chat.ChatChannelSuggester;
import com.ninuna.losttales.chat.ChatCodeNames;
import com.ninuna.losttales.chat.ChatConsoleEvent;
import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.chat.ChatMessageValidator;
import com.ninuna.losttales.chat.ChatNamedPlayer;
import com.ninuna.losttales.chat.ChatReplyReference;
import com.ninuna.losttales.chat.ChatRolePresentation;
import com.ninuna.losttales.chat.ChatRecipientRule;
import com.ninuna.losttales.chat.ChatSpeechRange;
import com.ninuna.losttales.chat.ChatTypedText;
import com.ninuna.losttales.chat.emoji.ChatForeignEmoji;
import com.ninuna.losttales.chat.moderation.ChatAuditLog;
import com.ninuna.losttales.chat.moderation.ChatMuteDurations;
import com.ninuna.losttales.chat.moderation.ChatMuteEntry;
import com.ninuna.losttales.chat.moderation.ChatMuteStorage;
import com.ninuna.losttales.chat.share.ChatShareKind;
import com.ninuna.losttales.chat.share.ChatShareReference;
import com.ninuna.losttales.chat.share.ChatShareTokenParser;
import com.ninuna.losttales.chat.share.ChatShowcase;
import com.ninuna.losttales.character.model.CharacterRoster;
import com.ninuna.losttales.character.server.CharacterJoin;
import com.ninuna.losttales.character.server.KnownAccounts;
import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.character.state.CharacterLastSeen;
import com.ninuna.losttales.character.identity.PlayableIdentity;
import com.ninuna.losttales.character.identity.PlayableIdentityResolver;
import com.ninuna.losttales.character.server.CharacterActiveResolver;
import com.ninuna.losttales.character.storage.CharacterStorage;
import com.ninuna.losttales.character.storage.CharacterWorldData;
import com.ninuna.losttales.character.validation.CharacterNames;
import com.ninuna.losttales.compat.discord.DiscordAvatarUrl;
import com.ninuna.losttales.compat.discord.DiscordBridgePolicy;
import com.ninuna.losttales.compat.discord.DiscordMessageSanitizer;
import com.ninuna.losttales.compat.discord.DiscordPostName;
import com.ninuna.losttales.compat.discord.LostTalesDiscordBridge;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerRecord;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerStorage;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerVisibilityPolicy;
import com.ninuna.losttales.mapmarker.LostTalesWaystonePlacers;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesChatAccessPacket;
import com.ninuna.losttales.network.packet.LostTalesChatConsoleSyncPacket;
import com.ninuna.losttales.network.packet.LostTalesChatHistorySyncPacket;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import com.ninuna.losttales.network.packet.LostTalesChatReactionSyncPacket;
import com.ninuna.losttales.network.packet.LostTalesChatSendPacket;
import com.ninuna.losttales.network.packet.LostTalesChatTypingSyncPacket;
import com.ninuna.losttales.network.packet.LostTalesChatUpdatePacket;
import com.ninuna.losttales.network.server.LostTalesRequestRateLimiter;
import com.ninuna.losttales.fellowship.model.Fellowship;
import com.ninuna.losttales.quest.LostTalesQuestShareResolver;
import com.ninuna.losttales.permission.LostTalesCapability;
import com.ninuna.losttales.permission.LostTalesPermissionCatalog;
import com.ninuna.losttales.permission.LostTalesPermissions;
import com.ninuna.losttales.util.LostTalesServerPlayers;
import com.ninuna.losttales.world.map.waypoint.LostTalesWaypointFastTravelPolicy;
import com.ninuna.losttales.chat.profanity.ChatProfanityCatalog;
import com.ninuna.losttales.chat.ChatNarrator;
import com.ninuna.losttales.chat.ChatUnseenVoice;
import com.ninuna.losttales.accessory.effect.AccessoryEffectService;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import cpw.mods.fml.common.FMLLog;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.World;

public final class LostTalesChatService {
    private LostTalesChatService() {}

    public static void send(EntityPlayerMP sender,
                            LostTalesChatSendPacket request) {
        if (sender == null || request == null) {
            return;
        }
        ChatHistory.Forwardable forward = null;
        if (request.getForwardOf() != ChatMessageIds.NONE) {
            forward = ChatHistory.forwardable(request.getForwardOf(),
                    requesterFor(sender));
            if (forward == null) {
                sender.addChatMessage(new ChatComponentTranslation(
                        "chat.losttales.forward.unavailable"));
                return;
            }
        }
        send(sender, request.getChannel(),
                forward == null ? request.getMessage() : forward.text,
                request.getReferences(), request.getTarget(),
                request.getIdentityKind(),
                request.getIdentityCharacterId(),
                request.isNarrating(),
                request.getReplyToMessageId(), request.getTargetIdentity(),
                request.getEchoNonce(), request.getTargetCharacterId(),
                request.quotesUnkept(), forward,
                forward == null ? request.isAction() : forward.action,
                forward == null ? request.getTyped() : "",
                request.getRange());
    }

    private static void send(EntityPlayerMP sender,
                             ChatChannel channel, String message,
                             List<ChatShareReference> references,
                             String target, int identityKind,
                             UUID identityCharacterId, boolean narrating,
                             long replyToMessageId, String requestedIdentity,
                             long echoNonce, UUID targetCharacterId,
                             boolean quotesUnkept,
                             ChatHistory.Forwardable forward,
                             boolean action, String typed,
                             ChatSpeechRange askedRange) {
        String targetIdentity = requestedIdentity == null ? "" : requestedIdentity;
        if (sender == null || sender.worldObj == null
                || sender.worldObj.isRemote || channel == null || message == null) {
            return;
        }
        ChatLinePipeline.Source source = narrating
                && ChatRolePresentation.isInCharacter(channel)
                ? ChatLinePipeline.Source.NARRATOR : ChatLinePipeline.Source.PLAYER;
        if (action && forward == null && !ChatAction.takesActions(channel)) {
            sender.addChatMessage(new ChatComponentTranslation(
                    "chat.losttales.action.console"));
            return;
        }
        Whispered whispered = null;
        EntityPlayerMP whisperTarget = null;
        String whisperIdentity = "";
        UUID whisperCharacterId = null;
        if (channel.getRecipientRule() == ChatRecipientRule.WHISPER) {
            whispered = addressWhisper(sender, target, targetIdentity,
                    targetCharacterId);
            if (whispered == null
                    || whispered.account.equals(sender.getUniqueID())) {
                sender.addChatMessage(new ChatComponentTranslation(
                        whispered != null
                                ? "chat.losttales.whisper.self"
                                : "chat.losttales.whisper.unavailable"));
                return;
            }
            if (!whispered.mayRead(channel)) {
                sender.addChatMessage(new ChatComponentTranslation(
                        "chat.losttales.whisper.unavailable"));
                return;
            }
            whisperTarget = whispered.online;
            whisperIdentity = whispered.addressed.name;
            whisperCharacterId = whispered.addressed.characterId;
        }

        boolean roleplaying = ChatRolePresentation.isInCharacter(channel);
        String notInCharacter = roleplaying ? CharacterJoin.inCharacterRefusal(sender) : null;
        if (notInCharacter != null) {
            sender.addChatMessage(new ChatComponentTranslation(notInCharacter));
            return;
        }
        ChatIdentitySelection.Worn named = ChatIdentitySelection.worn(sender,
                channel, identityKind, identityCharacterId);
        if (roleplaying && (!PlayableIdentityResolver.resolve(sender).isAvailable()
                || named.refused)) {
            sender.addChatMessage(new ChatComponentTranslation(
                    "chat.losttales.identity.unavailable"));
            return;
        }
        if (roleplaying && narrating && !ChatIdentitySelection.mayNarrate(sender)) {
            sender.addChatMessage(new ChatComponentTranslation(
                    "chat.losttales.narrator.unavailable"));
            return;
        }
        Speaking speaking = speaking(sender, channel, target, named.character);
        RoleplayCharacter worn = speaking.worn;
        boolean narrator = roleplaying && narrating;
        Fellowship fellowship = speaking.fellowship;
        String factionId = speaking.factionId;
        int wornRoles = speaking.roles;
        String refusal = speaking.refusal;
        if (refusal != null) {
            if (ChatChannelPolicy.isGateRefusal(refusal)) {
                sendAccess(sender);
            }
            sender.addChatMessage(new ChatComponentTranslation(refusal));
            return;
        }
        if (channel.getRecipientRule() != ChatRecipientRule.SELF) {
            ChatMuteEntry mute = activeMute(sender);
            if (mute != null) {
                tellMuted(sender, mute);
                return;
            }
        }
        message = forward != null ? message
                : ChatLinePipeline.words(message, action);
        if (message == null || !ChatMessageValidator.isValid(message)) {
            return;
        }
        if (roleplaying) {
            CharacterLastSeen.saw(sender.worldObj,
                    worn == null ? sender.getUniqueID() : worn.getCharacterId());
        }
        ChatSpeechRange range = ChatSpeechRange.forChannel(channel, askedRange);

        String accountName = sender.getGameProfile() == null
                ? sender.getCommandSenderName()
                : sender.getGameProfile().getName();
        boolean accountLine = worn == null && !narrator;
        String identityName = narrator ? ChatNarrator.NAME
                : accountLine ? accountName
                : characterNameOrFallback(worn, accountName);
        LostTalesChatPresentationResolver.Presentation presentation =
                LostTalesChatPresentationResolver.resolve(sender, worn);
        String skinId = narrator ? ChatNarrator.SKIN_ID
                : accountLine ? "" : worn.getSkinId();
        String title = accountLine || narrator ? "" : presentation.title;
        String titleFaction = accountLine || narrator ? "" : presentation.factionId;
        List<ChatShowcase> showcases = forward != null ? forward.showcases
                : resolveShowcases(sender, message, references);
        int roles = ChatRolePresentation.rolesShown(channel, wornRoles);
        int ivory = ChatRolePresentation.unassignedColor();
        int nameColor = narrator ? ChatNarrator.color()
                : ChatRolePresentation.nameColor(channel, roles, accountLine,
                        presentation.nameColor);
        String replyScope = ChatChannelPolicy.scopeValueOf(
                channel, fellowship, factionId);
        ChatHistory.Requester reader = requesterFor(sender);
        ChatHistory.Requester partner = whispered == null ? null
                : whisperTarget != null ? requesterFor(whisperTarget)
                : whispered.absentRequester(sender.worldObj);
        ChatReplyReference reply;
        if (forward != null) {
            if (!ChatHistory.mayShowTo(forward.messageId, channel, replyScope,
                    reader, partner)) {
                sender.addChatMessage(new ChatComponentTranslation(
                        "chat.losttales.forward.private"));
                return;
            }
            reply = forward.reference;
        } else if (replyToMessageId != ChatMessageIds.NONE) {
            reply = ChatHistory.quoteFor(replyToMessageId, reader, channel,
                    replyScope);
            if (reply.exists() && !ChatHistory.mayQuoteIn(replyToMessageId,
                    channel, replyScope, reader, partner)) {
                reply = ChatReplyReference.NONE;
            }
            if (!reply.exists() && channel == ChatChannel.SERVER_LOG) {
                reply = consoleQuote(sender, replyToMessageId);
            }
            if (!reply.exists()) {
                sender.addChatMessage(new ChatComponentTranslation(
                        "chat.losttales.reply.unavailable"));
            }
        } else if (quotesUnkept) {
            reply = ChatReplyReference.UNKEPT;
        } else {
            reply = ChatReplyReference.NONE;
        }
        LostTalesChatMessagePacket packet = new LostTalesChatMessagePacket(
                channel, sender.getUniqueID(), identityName,
                accountName,
                title,
                accountLine || narrator ? ivory : presentation.titleColor,
                nameColor,
                message, System.currentTimeMillis(),
                skinId,
                showcases,
                titleFaction,
                whispered == null ? "" : whispered.accountName,
                roles, accountLine,
                ChatMessageIdAllocator.next(), reply,
                whisperIdentity,
                echoNonce,
                worn == null ? null : worn.getCharacterId())
                .withAction(action)
                .withNotInWorld(!narrator && notPlayed(sender, worn))
                .withUnseen(ChatUnseenVoice.applies(channel,
                        AccessoryEffectService.isConcealed(sender), narrator))
                .withSpeechRange(range)
                .withScope(replyScope)
                .withNamedPlayers(forward != null
                        ? Collections.<ChatNamedPlayer>emptyList()
                        : ChatMentionTargets.of(sender,
                                LostTalesServerBroadcastHook.namedAs(sender, worn),
                                channel, replyScope,
                                whispered == null ? null : whispered.named(),
                                message))
                .withMentionedRoles(ChatLinePipeline.rolesOf(source,
                        forward != null, message))
                .withTyped(typed);

        FMLLog.info(action ? "[losttales/chat/%s] * %s (%s) %s%s%s"
                        : "[losttales/chat/%s] <%s (%s)> %s%s%s",
                logName(channel, replyScope), identityName, accountName,
                ChatMessageValidator.logged(message),
                whispered == null ? "" : " -> " + whispered.accountName,
                showcases.isEmpty() ? ""
                        : " [shared: " + showcases.size() + "]");

        ChatAuditLog.logMessage(packet.getMessageId(),
                logName(channel, replyScope), sender.getUniqueID(), accountName,
                worn == null ? null : worn.getCharacterId(),
                identityName,
                whispered == null ? "" : whispered.accountName,
                message, action);
        if (whispered != null) {
            UUID wornId = worn == null ? null : worn.getCharacterId();
            packet = packet.withConversation(wornId, whisperCharacterId);
            LostTalesChatMessagePacket partnerCopy = withPartner(
                    packet.withoutEcho(), accountName, identityName)
                    .withConversation(whisperCharacterId, wornId)
                    .narratedForOthers();
            LostTalesNetworkHandler.CHANNEL.sendTo(ChatReaderView.forReader(
                    packet, sender.getUniqueID(), moderates(sender), true),
                    sender);
            if (whisperTarget != null) {
                LostTalesNetworkHandler.CHANNEL.sendTo(ChatReaderView.forReader(
                        partnerCopy, whisperTarget.getUniqueID(),
                        moderates(whisperTarget), true), whisperTarget);
            }
            List<UUID> pair = Arrays.asList(sender.getUniqueID(),
                    whispered.account);
            ChatHistory.record(packet.getMessageId(),
                    sender.getUniqueID(), identityName,
                    packet.withoutEcho(), partnerCopy, pair,
                    ChatHistory.Audience.accounts(pair, false));
            if (narrator) {
                noteNarration(accountName, channel, replyScope,
                        packet.getMessageId(), null);
            }
            return;
        }
        deliver(packet, sender, ChatChannelPolicy.route(sender, channel,
                fellowship, factionId, range), sender.getUniqueID(), identityName);
        if (narrator) {
            noteNarration(accountName, channel, replyScope,
                    packet.getMessageId(),
                    fellowship == null ? null : fellowship.getName());
        }
        // Posts use the account head, since Discord can't fetch a character skin.
        if (DiscordBridgePolicy.relaysOutbound(channel)) {
            boolean forwarded = reply != null && reply.isForward();
            boolean told = narrator || (packet.isAction() && !forwarded);
            LostTalesDiscordBridge.getInstance().relayToDiscord(channel,
                    factionId,
                    told ? DiscordPostName.NARRATOR
                            : accountLine ? DiscordPostName.plain(identityName)
                            : presentation.discordName(identityName),
                    told ? "" : DiscordAvatarUrl.forPlayer(sender),
                    packet.isAction() ? DiscordMessageSanitizer.outboundAction(
                            forwarded ? reply.getAuthor() : identityName, message)
                            : DiscordMessageSanitizer.outbound(message),
                    packet.getMessageId(), reply, sender.getUniqueID(),
                    forwarded ? Collections.<ChatNamedPlayer>emptyList()
                            : packet.getNamedPlayers());
        }
    }

    public static void actOutOfCharacter(EntityPlayerMP sender, String words) {
        send(sender, ChatChannel.OOC, words,
                Collections.<ChatShareReference>emptyList(), "",
                LostTalesChatSendPacket.IDENTITY_ACCOUNT, null, false,
                ChatMessageIds.NONE, "", 0L, null, false, null, true,
                ChatTypedText.ACTION_PREFIX + words, ChatSpeechRange.TALK);
    }

    public static long sendFromDiscord(ChatChannel channel, String factionScope,
                                       String displayName, String guildName,
                                       String discordUserId, String message,
                                       String bodyJson,
                                       ChatReplyReference reply) {
        MinecraftServer server = MinecraftServer.getServer();
        if (!LostTalesConfig.discordEnabled
                || !DiscordBridgePolicy.acceptsInbound(channel)
                || displayName == null
                || displayName.length() == 0
                || !ChatMessageValidator.isValid(message) || server == null
                || server.getConfigurationManager() == null
                || server.getConfigurationManager().playerEntityList == null) {
            return ChatMessageIds.NONE;
        }
        UUID senderId = LostTalesChatMessagePacket.discordSenderId(
                discordUserId);
        if (isDiscordSenderMuted(server, senderId)) {
            FMLLog.info("[losttales/chat/discord] dropped a line from muted "
                    + "member %s", displayName);
            return ChatMessageIds.NONE;
        }
        if (!discordMemberWithinBudget(senderId,
                LostTalesRequestRateLimiter.RequestType.CHAT_MESSAGE, "Discord line")) {
            return ChatMessageIds.NONE;
        }
        int ivory = LostTalesColors.rgb(LostTalesColors.HUD_LABEL);
        long messageId = ChatMessageIdAllocator.next();
        ChatChannelPolicy.Routing routing = ChatChannelPolicy.route(null,
                channel, null, factionScope == null ? "" : factionScope);
        LostTalesChatMessagePacket packet = new LostTalesChatMessagePacket(
                channel, senderId, displayName,
                displayName, guildName == null ? "" : guildName,
                LostTalesColors.rgb(LostTalesColors.ROSE_GRAY), ivory, message,
                System.currentTimeMillis(), "", null, "", "", 0, true,
                messageId, reply)
                .withScope(factionScope == null ? "" : factionScope)
                .withServerBody(bodyJson, LostTalesDiscordBridge.getInstance()
                        .pingsFromDiscord(senderId, ChatMentionTargets.ofDiscordLine(
                                channel, factionScope, routing.recipients, message)));
        FMLLog.info("[losttales/chat/%s] <%s (discord)> %s",
                logName(channel, factionScope), displayName,
                ChatMessageValidator.logged(message));
        deliver(packet, null, routing,
                LostTalesChatMessagePacket.DISCORD_SENDER_ID, displayName);
        ChatAuditLog.logDiscordMessage(messageId, logName(channel, factionScope),
                senderId, displayName, message);
        return messageId;
    }

    public static long sayToFellowship(Fellowship fellowship, String message,
                                       String bodyJson,
                                       List<ChatShowcase> showcases) {
        MinecraftServer server = MinecraftServer.getServer();
        if (fellowship == null || !ChatMessageValidator.isValid(message)
                || server == null || server.getConfigurationManager() == null
                || server.getConfigurationManager().playerEntityList == null) {
            return ChatMessageIds.NONE;
        }
        String scope = fellowship.getFellowshipId().toString();
        long messageId = ChatMessageIdAllocator.next();
        ChatChannelPolicy.Routing routing = ChatChannelPolicy.route(null,
                ChatChannel.FELLOWSHIP, fellowship, "");
        LostTalesChatMessagePacket packet = new LostTalesChatMessagePacket(
                ChatChannel.FELLOWSHIP, LostTalesChatMessagePacket.SERVER_SENDER_ID,
                LostTalesServerBroadcastHook.SERVER_NAME,
                LostTalesServerBroadcastHook.SERVER_NAME, "",
                LostTalesColors.rgb(LostTalesColors.HUD_LABEL),
                ChatChannel.CONSOLE.getDisplayColor(), message,
                System.currentTimeMillis(), "", showcases, "", "", 0, true,
                messageId, ChatReplyReference.NONE)
                .withScope(scope)
                .withServerBody(bodyJson,
                        Collections.<ChatNamedPlayer>emptyList());
        FMLLog.info("[losttales/chat/%s] <%s> %s",
                logName(ChatChannel.FELLOWSHIP, scope),
                LostTalesServerBroadcastHook.SERVER_NAME,
                ChatMessageValidator.logged(message));
        deliver(packet, null, routing, LostTalesChatMessagePacket.SERVER_SENDER_ID,
                LostTalesServerBroadcastHook.SERVER_NAME);
        return messageId;
    }

    public static void typingFromDiscord(ChatChannel channel, String factionScope,
                                         String displayName, String discordUserId,
                                         boolean typing) {
        MinecraftServer server = MinecraftServer.getServer();
        if (!LostTalesConfig.chatTypingIndicators || !LostTalesConfig.discordEnabled
                || !DiscordBridgePolicy.acceptsInbound(channel)
                || displayName == null || displayName.length() == 0
                || server == null || server.getConfigurationManager() == null
                || isDiscordSenderMuted(server,
                        LostTalesChatMessagePacket.discordSenderId(discordUserId))
                || !discordMemberWithinBudget(
                        LostTalesChatMessagePacket.discordSenderId(discordUserId),
                        LostTalesRequestRateLimiter.RequestType.CHAT_TYPING,
                        "Discord typing")) {
            return;
        }
        String scope = factionScope == null ? "" : factionScope;
        ChatChannelPolicy.Routing routing = ChatChannelPolicy.route(null, channel, null, scope);
        String scopeValue = ChatChannelPolicy.scopeValueOf(channel, null, scope);
        for (EntityPlayerMP recipient : routing.recipients) {
            LostTalesNetworkHandler.CHANNEL.sendTo(new LostTalesChatTypingSyncPacket(
                    channel, "", displayName, false, typing, scopeValue, ""),
                    recipient);
        }
    }

    private static String logName(ChatChannel channel, String scope) {
        String name = ChatCodeNames.of(channel,
                channel == ChatChannel.FACTION ? scope : "");
        return name == null ? channel.getId() : name;
    }

    static boolean discordMemberWithinBudget(UUID senderId,
                                             LostTalesRequestRateLimiter.RequestType type,
                                             String what) {
        return ChatLinePipeline.withinBudget(ChatLinePipeline.Source.DISCORD,
                senderId, type, what);
    }

    private static boolean isDiscordSenderMuted(MinecraftServer server,
                                                UUID senderId) {
        return ChatLinePipeline.muteOf(senderId) != null;
    }

    private static boolean storageFailureLogged;

    static void noteStorageFailure(String what,
                                   RuntimeException exception) {
        if (storageFailureLogged) {
            return;
        }
        storageFailureLogged = true;
        FMLLog.warning("[%s] Chat could not read %s from world storage. It runs without it"
                + " until the server restarts%s",
                LostTalesMetaData.MOD_ID, what,
                exception == null ? "" : ": " + exception.toString());
        console(ChatConsoleEvent.Kind.WARNING, ChatConsoleEvent.Severity.WARNING, "",
                "Chat could not read " + what + " from world storage, so the chat runs without"
                        + " it until the server restarts");
    }

    public static void console(ChatConsoleEvent.Kind kind,
                               ChatConsoleEvent.Severity severity, String actor,
                               String text) {
        console(kind, severity, actor, text, "");
    }

    public static void console(ChatConsoleEvent.Kind kind,
                               ChatConsoleEvent.Severity severity, String actor,
                               String text, String context) {
        console(kind, severity, actor, text, context, null);
    }

    public static void console(ChatConsoleEvent.Kind kind,
                               ChatConsoleEvent.Severity severity, String actor,
                               String text, String context,
                               ChatConsoleEvent.Report report) {
        console(kind, severity, actor, text, context, report, "");
    }

    static void console(ChatConsoleEvent.Kind kind,
                        ChatConsoleEvent.Severity severity, String actor,
                        String text, String context,
                        ChatConsoleEvent.Report report, String staffText) {
        if (kind == null || severity == null || text == null
                || text.trim().length() == 0) {
            return;
        }
        MinecraftServer server = MinecraftServer.getServer();
        ChatConsoleEvent event;
        try {
            event = new ChatConsoleEvent(ChatMessageIdAllocator.next(),
                    System.currentTimeMillis(), kind, severity, actor, text,
                    context, actorIdentity(server, actor), report)
                    .withStaffText(staffText);
        } catch (IllegalArgumentException refused) {
            return;
        }
        ChatConsoleStream.record(event);
        if (server == null || server.getConfigurationManager() == null
                || server.getConfigurationManager().playerEntityList == null) {
            return;
        }
        LostTalesChatConsoleSyncPacket forStaff = new LostTalesChatConsoleSyncPacket(
                Collections.singletonList(event.forReader(true)));
        LostTalesChatConsoleSyncPacket forOthers = new LostTalesChatConsoleSyncPacket(
                Collections.singletonList(event.forReader(false)));
        @SuppressWarnings("unchecked")
        List<EntityPlayerMP> online = server.getConfigurationManager().playerEntityList;
        for (EntityPlayerMP player : online) {
            if (player != null && ChatChannelPolicy.readsConsole(player)) {
                LostTalesNetworkHandler.CHANNEL.sendTo(
                        moderates(player) ? forStaff : forOthers, player);
            }
        }
    }

    private static List<ChatConsoleEvent> consoleFor(EntityPlayerMP player,
                                                     List<ChatConsoleEvent> events) {
        boolean staff = moderates(player);
        List<ChatConsoleEvent> shown = new ArrayList<ChatConsoleEvent>(events.size());
        for (ChatConsoleEvent event : events) {
            shown.add(event.forReader(staff));
        }
        return shown;
    }

    private static ChatNamedPlayer actorIdentity(MinecraftServer server,
                                                 String actor) {
        String account = actor == null ? "" : actor.trim();
        if (server == null || account.length() == 0
                || server.getConfigurationManager() == null
                || server.getConfigurationManager().playerEntityList == null) {
            return null;
        }
        @SuppressWarnings("unchecked")
        List<EntityPlayerMP> online = server.getConfigurationManager().playerEntityList;
        for (EntityPlayerMP player : online) {
            if (player != null && player.getGameProfile() != null
                    && account.equalsIgnoreCase(player.getGameProfile().getName())) {
                return LostTalesServerBroadcastHook.namedAccount(player);
            }
        }
        return null;
    }

    static void noteNarration(String account, ChatChannel channel,
                              String scope, long messageId,
                              String fellowshipName) {
        String link = ChatChannelSuggester.messageLink(channel, scope,
                messageId);
        String where = link != null ? link
                : "#" + logName(channel, scope);
        String fellowship = fellowshipName == null ? ""
                : fellowshipName.trim();
        console(ChatConsoleEvent.Kind.MODERATION, ChatConsoleEvent.Severity.INFO,
                account, "narrated " + where
                        + (fellowship.length() == 0 ? "" : " in " + fellowship));
    }

    public static void clear() {
        storageFailureLogged = false;
    }

    public static void editFromDiscord(long messageId, String message,
                                       String bodyJson) {
        MinecraftServer server = MinecraftServer.getServer();
        if (!ChatMessageValidator.isValid(message) || server == null) {
            return;
        }
        ChatNamedPlayer author = ChatHistory.authorOf(messageId);
        if (author == null || isDiscordSenderMuted(server, author.getPlayerId())
                || !discordMemberWithinBudget(author.getPlayerId(),
                        LostTalesRequestRateLimiter.RequestType.CHAT_REVISION,
                        "Discord edit")) {
            return;
        }
        ChatChannel channel = ChatHistory.channelOf(messageId);
        List<ChatNamedPlayer> named = LostTalesDiscordBridge.getInstance()
                .pingsFromDiscord(author.getPlayerId(), ChatMentionTargets.ofDiscordLine(
                        channel, ChatHistory.factionScopeOf(messageId),
                        onlineOf(ChatHistory.recipientsOf(messageId)), message));
        String body = bodyJson == null ? "" : bodyJson;
        Set<UUID> recipients = ChatHistory.applyEdit(messageId,
                LostTalesChatMessagePacket.DISCORD_SENDER_ID, message, body, named,
                Collections.<String>emptyList());
        if (recipients == null) {
            return;
        }
        body = ChatHistory.bodyOf(messageId);
        FMLLog.info("[losttales/chat/discord] edited message %d: %s",
                Long.valueOf(messageId), ChatMessageValidator.logged(message));
        ChatAuditLog.logDiscordEdit(messageId, author.getPlayerId(),
                author.getAccount(), message);
        tellReaders(messageId, recipients,
                LostTalesChatUpdatePacket.edited(messageId, message, body, named,
                        Collections.<String>emptyList()));
        LostTalesDiscordBridge.getInstance().relayEdit(messageId, message);
    }

    public static void deleteFromDiscord(long messageId) {
        ChatChannel saidIn = ChatHistory.channelOf(messageId);
        String saidToFaction = ChatHistory.factionScopeOf(messageId);
        ChatNamedPlayer author = ChatHistory.authorOf(messageId);
        Set<UUID> recipients = ChatHistory.remove(messageId,
                LostTalesChatMessagePacket.DISCORD_SENDER_ID);
        if (recipients == null) {
            return;
        }
        FMLLog.info("[losttales/chat/discord] deleted message %d",
                Long.valueOf(messageId));
        if (author != null) {
            ChatAuditLog.logDiscordDelete(messageId, author.getPlayerId(),
                    author.getAccount());
        }
        tellRecipients(recipients,
                LostTalesChatUpdatePacket.removed(messageId));
        LostTalesDiscordBridge.getInstance().relayDelete(messageId, saidIn,
                saidToFaction);
    }

    public static void typing(EntityPlayerMP sender, ChatChannel channel,
                              String target, boolean typing, int identityKind,
                              UUID identityCharacterId, boolean narrating,
                              String targetIdentity, UUID targetCharacterId,
                              ChatSpeechRange askedRange) {
        if (!LostTalesConfig.chatTypingIndicators || sender == null
                || sender.worldObj == null || sender.worldObj.isRemote
                || channel == null
                || channel.getRecipientRule() == ChatRecipientRule.SELF) {
            return;
        }
        // A muted player's typing indicator is dropped, since it would promise a message that can't
        // be sent.
        if (activeMute(sender) != null) {
            return;
        }
        boolean roleplaying = ChatRolePresentation.isInCharacter(channel);
        ChatIdentitySelection.Worn named = ChatIdentitySelection.worn(sender,
                channel, identityKind, identityCharacterId);
        if (roleplaying && (!PlayableIdentityResolver.resolve(sender).isAvailable()
                || named.refused
                || (narrating && !ChatIdentitySelection.mayNarrate(sender)))) {
            return;
        }
        Speaking speaking = speaking(sender, channel, target, named.character);
        RoleplayCharacter worn = speaking.worn;
        String accountName = sender.getGameProfile() == null
                ? sender.getCommandSenderName()
                : sender.getGameProfile().getName();
        narrating = roleplaying && narrating;
        String identityName = narrating ? ChatNarrator.NAME
                : worn == null ? accountName
                : characterNameOrFallback(worn, accountName);
        UUID typistAccount = narrating ? null : sender.getUniqueID();
        UUID typistCharacter = narrating || worn == null ? null
                : worn.getCharacterId();
        if (channel.getRecipientRule() == ChatRecipientRule.WHISPER) {
            Whispered whispered = addressWhisper(sender, target, targetIdentity,
                    targetCharacterId);
            EntityPlayerMP whisperTarget = whispered == null ? null
                    : whispered.online;
            if (whisperTarget != null && whisperTarget != sender
                    && whispered.mayRead(channel)
                    && ChatChannelPolicy.canSend(sender, channel,
                            ChatIdentitySelection.roles(sender))) {
                String recipientKey = whispered.addressed.characterId == null ? ""
                        : whispered.addressed.characterId.toString();
                LostTalesNetworkHandler.CHANNEL.sendTo(
                        new LostTalesChatTypingSyncPacket(channel, accountName,
                                identityName, narrating, typing, "", recipientKey)
                                .from(typistAccount, typistCharacter),
                        whisperTarget);
            }
            return;
        }
        if (speaking.refusal != null) {
            return;
        }
        Fellowship fellowship = speaking.fellowship;
        String factionId = speaking.factionId;
        if (typing && DiscordBridgePolicy.relaysOutbound(channel)) {
            LostTalesDiscordBridge.getInstance().relayTyping(channel, factionId);
        }
        String scope = ChatChannelPolicy.scopeValueOf(channel, fellowship,
                factionId);
        LostTalesChatTypingSyncPacket asTypist = new LostTalesChatTypingSyncPacket(
                channel, "", identityName, narrating, typing, scope, "")
                .from(typistAccount, typistCharacter);
        LostTalesChatTypingSyncPacket masked = ChatUnseenVoice.applies(channel,
                AccessoryEffectService.isConcealed(sender), narrating)
                ? LostTalesChatTypingSyncPacket.unseenVoice(channel, typing, scope)
                : null;
        for (EntityPlayerMP recipient : ChatChannelPolicy.route(
                sender, channel, fellowship, factionId,
                ChatSpeechRange.forChannel(channel, askedRange)).recipients) {
            if (recipient != sender) {
                LostTalesNetworkHandler.CHANNEL.sendTo(
                        masked != null && !moderates(recipient) ? masked : asTypist,
                        recipient);
            }
        }
    }

    private static final class Speaking {
        final RoleplayCharacter worn;
        final Fellowship fellowship;
        final String factionId;
        final int roles;
        final String refusal;

        Speaking(RoleplayCharacter worn, Fellowship fellowship, String factionId, int roles,
                 String refusal) {
            this.worn = worn;
            this.fellowship = fellowship;
            this.factionId = factionId;
            this.roles = roles;
            this.refusal = refusal;
        }
    }

    private static Speaking speaking(EntityPlayerMP sender, ChatChannel channel,
                                     String target, RoleplayCharacter named) {
        RoleplayCharacter worn = ChatRolePresentation.isInCharacter(channel)
                ? named : null;
        Fellowship fellowship = channel.getAccess() == ChatChannelAccess.FELLOWSHIP_MEMBERSHIP
                ? ChatIdentitySelection.fellowship(sender, ChatFellowship.idOf(target))
                : null;
        String factionId = ChatChannelPolicy.factionOf(worn);
        int roles = ChatAccountRoleResolver.resolve(sender,
                worn == null ? null : worn.getCharacterId());
        return new Speaking(worn, fellowship, factionId, roles,
                ChatChannelPolicy.sendRefusal(channel, fellowship,
                        ChatIdentitySelection.playedId(sender), roles,
                        LostTalesPermissions.isOperator(sender),
                        ChatChannelPolicy.readsConsole(sender)));
    }

    // Says nothing when an edit is refused, so the client can't learn about messages it never saw.
    public static void edit(EntityPlayerMP editor, long messageId,
                            String message) {
        edit(editor, messageId, message, "");
    }

    public static void edit(EntityPlayerMP editor, long messageId,
                            String message, String typed) {
        if (editor == null || editor.worldObj == null
                || editor.worldObj.isRemote
                || !ChatMessageValidator.isValid(message)) {
            return;
        }
        ChatMuteEntry mute = activeMute(editor);
        if (mute != null) {
            tellMuted(editor, mute);
            return;
        }
        ChatNamedPlayer author = ChatHistory.authorOf(messageId);
        ChatChannel channel = ChatHistory.channelOf(messageId);
        if (author == null || channel == null
                || !editor.getUniqueID().equals(author.getPlayerId())) {
            return;
        }
        String scope = ChatHistory.scopeOf(messageId);
        RoleplayCharacter wore = author.getCharacterId() == null ? null
                : ChatIdentitySelection.owned(editor, author.getCharacterId());
        Speaking speaking = speaking(editor, channel, scope,
                wore != null || author.getCharacterId() == null ? wore
                        : ChatIdentitySelection.played(editor));
        String refusal = editRefusal(channel, scope, speaking.refusal,
                ChatIdentitySelection.readsFaction(editor, scope) ? scope
                        : speaking.factionId);
        if (refusal != null) {
            if (ChatChannelPolicy.isGateRefusal(refusal)) {
                sendAccess(editor);
            }
            editor.addChatMessage(new ChatComponentTranslation(refusal));
            return;
        }
        if (ChatHistory.isAction(messageId)) {
            message = ChatAction.sentence(message);
        }
        List<ChatNamedPlayer> named = ChatMentionTargets.of(editor,
                LostTalesServerBroadcastHook.namedAs(editor, speaking.worn),
                channel, scope,
                channel == ChatChannel.WHISPER ? whisperPartnerOf(messageId, editor)
                        : null,
                message);
        List<String> roles = ChatMentionTargets.rolesOf(message);
        Set<UUID> recipients = ChatHistory.applyEdit(messageId,
                editor.getUniqueID(), message, "", named, roles, typed);
        if (recipients == null) {
            return;
        }
        FMLLog.info("[losttales/chat/edit] <%s> %s",
                editor.getCommandSenderName(),
                ChatMessageValidator.logged(message));
        ChatAuditLog.logEdit(messageId, editor.getUniqueID(),
                editor.getCommandSenderName(), message);
        LostTalesChatUpdatePacket update = LostTalesChatUpdatePacket.edited(
                messageId, message, "", named, roles);
        tellReaders(messageId, recipients, update, editor, update.withTyped(typed));
        LostTalesDiscordBridge.getInstance().relayEdit(messageId,
                ChatHistory.isAction(messageId)
                        ? DiscordMessageSanitizer.outboundAction(
                                author.getIdentityName(), message)
                        : DiscordMessageSanitizer.outbound(message));
    }

    static final String EDIT_FACTION_LEFT = "chat.losttales.edit.faction_left";

    static String editRefusal(ChatChannel channel, String lineScope,
                              String sendRefusal, String factionId) {
        if (sendRefusal != null) {
            return sendRefusal;
        }
        if (channel != null && channel.getScope() == ChatChannelScope.FACTION
                && !(lineScope == null ? "" : lineScope).equals(factionId)) {
            return EDIT_FACTION_LEFT;
        }
        return null;
    }

    public static void delete(EntityPlayerMP remover, long messageId) {
        if (remover == null || remover.worldObj == null
                || remover.worldObj.isRemote) {
            return;
        }
        ChatChannel saidIn = ChatHistory.channelOf(messageId);
        String saidToFaction = ChatHistory.factionScopeOf(messageId);
        Set<UUID> recipients = ChatHistory.remove(messageId,
                remover.getUniqueID());
        if (recipients == null) {
            if (!LostTalesPermissions.has(remover, LostTalesCapability.CHAT_MODERATE)) {
                return;
            }
            ChatHistory.Removal removal =
                    ChatHistory.removeByOperator(messageId, requesterFor(remover));
            if (removal == null) {
                return;
            }
            recipients = removal.recipients;
            FMLLog.info("[losttales/chat/delete] moderator <%s> removed "
                    + "message %d of <%s>", remover.getCommandSenderName(),
                    Long.valueOf(messageId), removal.staffAuthor);
            ChatAuditLog.logModerationDelete(messageId,
                    remover.getUniqueID(), remover.getCommandSenderName(),
                    removal.staffAuthor);
            console(ChatConsoleEvent.Kind.MODERATION, ChatConsoleEvent.Severity.NOTICE,
                    remover.getCommandSenderName(),
                    "removed a message of " + removal.author, "", null,
                    "removed a message of " + removal.staffAuthor);
        } else {
            FMLLog.info("[losttales/chat/delete] <%s> message %d",
                    remover.getCommandSenderName(), Long.valueOf(messageId));
            ChatAuditLog.logDelete(messageId, remover.getUniqueID(),
                    remover.getCommandSenderName());
        }
        tellRecipients(recipients,
                LostTalesChatUpdatePacket.removed(messageId));
        LostTalesDiscordBridge.getInstance().relayDelete(messageId,
                saidIn, saidToFaction);
    }

    public static void react(EntityPlayerMP player, long messageId,
                             String emojiName, boolean add, int identityKind,
                             UUID identityCharacterId) {
        if (player == null || player.worldObj == null
                || player.worldObj.isRemote) {
            return;
        }
        if (!ChatForeignEmoji.isReactionKey(emojiName)) {
            return;
        }
        ChatChannel channel = ChatHistory.channelOf(messageId);
        boolean consoleEntry = channel == null
                && ChatConsoleStream.find(messageId) != null
                && ChatChannelPolicy.readsConsole(player);
        if (channel == null && !consoleEntry) {
            return;
        }
        ChatMuteEntry mute = activeMute(player);
        if (mute != null) {
            tellMuted(player, mute);
            return;
        }
        if (consoleEntry) {
            if (ChatConsoleStream.react(messageId, player.getUniqueID(),
                    reactorName(player, ChatChannel.SERVER_LOG, null), emojiName,
                    add)) {
                tellConsoleReactions(messageId);
            }
            return;
        }
        ChatIdentitySelection.Worn worn = ChatIdentitySelection.worn(player,
                channel, identityKind, identityCharacterId);
        if (worn.refused || (worn.character != null
                && !ChatIdentitySelection.reads(player,
                        worn.character.getCharacterId()))) {
            return;
        }
        RoleplayCharacter as = worn.character;
        ChatHistory.ReactionChange change = ChatHistory.react(messageId,
                requesterFor(player),
                as == null ? player.getUniqueID() : as.getCharacterId(),
                reactorName(player, channel, as), emojiName, add,
                ChatUnseenVoice.applies(channel,
                        AccessoryEffectService.isConcealed(player), false));
        if (change == null) {
            return;
        }
        tellReactions(messageId, change.readers);
        relayReaction(messageId, change);
    }

    public static void reactFromDiscord(long messageId, String discordUserId,
                                        String name, String emoji,
                                        String emojiId, String originChannelId,
                                        boolean add) {
        boolean named = ChatForeignEmoji.isReactionKey(emoji);
        boolean byId = ChatForeignEmoji.isCustomId(emojiId);
        MinecraftServer server = MinecraftServer.getServer();
        if (!(named || byId) || discordUserId == null
                || discordUserId.length() == 0 || server == null) {
            return;
        }
        UUID senderId = LostTalesChatMessagePacket.discordSenderId(discordUserId);
        if (isDiscordSenderMuted(server, senderId)
                || !discordMemberWithinBudget(senderId,
                        LostTalesRequestRateLimiter.RequestType.CHAT_REACTION,
                        "Discord reaction")) {
            return;
        }
        ChatHistory.ReactionChange change = ChatHistory.reactFromDiscord(
                messageId,
                senderId,
                name, named ? emoji : null, byId ? emojiId : "",
                originChannelId, add);
        if (change != null) {
            tellReactions(messageId, change.readers);
            relayReaction(messageId, change);
        }
    }

    public static void setDiscordReactions(long messageId, String emoji,
                                           String emojiId, String originChannelId,
                                           java.util.Map<String, String> reactors,
                                           boolean complete) {
        boolean named = ChatForeignEmoji.isReactionKey(emoji);
        boolean byId = ChatForeignEmoji.isCustomId(emojiId);
        MinecraftServer server = MinecraftServer.getServer();
        if (!(named || byId) || reactors == null || originChannelId == null
                || originChannelId.length() == 0 || server == null) {
            return;
        }
        java.util.Map<UUID, String> listed = new java.util.LinkedHashMap<UUID, String>();
        Set<UUID> muted = new HashSet<UUID>();
        for (java.util.Map.Entry<String, String> member : reactors.entrySet()) {
            if (member.getKey() == null || member.getKey().length() == 0) {
                continue;
            }
            UUID senderId = LostTalesChatMessagePacket.discordSenderId(member.getKey());
            listed.put(senderId, member.getValue());
            if (isDiscordSenderMuted(server, senderId)) {
                muted.add(senderId);
            }
        }
        ChatHistory.ReactionChange change = ChatHistory.setDiscordReactions(messageId,
                named ? emoji : null, byId ? emojiId : "", originChannelId, listed,
                muted, complete);
        if (change != null) {
            tellReactions(messageId, change.readers);
            relayReaction(messageId, change);
        }
    }

    public static void clearDiscordReactions(long messageId, String emoji,
                                             String emojiId,
                                             String originChannelId) {
        ChatHistory.ReactionClear clear = ChatHistory.clearDiscordReactions(
                messageId, emoji, emojiId, originChannelId);
        if (clear == null) {
            return;
        }
        tellReactions(messageId, clear.readers);
        Set<String> relayed = new HashSet<String>();
        for (ChatHistory.ReactionChange change : clear.changes) {
            if (relayed.add(ChatForeignEmoji.discordForm(change.emoji))) {
                relayReaction(messageId, change);
            }
        }
    }

    private static void relayReaction(long messageId,
                                      ChatHistory.ReactionChange change) {
        if (!change.before.equals(change.after)) {
            LostTalesDiscordBridge.getInstance().relayReaction(messageId,
                    change.emoji, change.before, change.after);
        }
    }

    private static void tellReactions(long messageId, Set<UUID> readers) {
        for (EntityPlayerMP player : onlineReaders(messageId, readers)) {
            LostTalesNetworkHandler.CHANNEL.sendTo(
                    new LostTalesChatReactionSyncPacket(messageId,
                            ChatHistory.reactionsFor(messageId,
                                    ChatIdentitySelection.identityIds(player),
                                    moderates(player))),
                    player);
        }
    }

    private static void tellReaders(long messageId, Set<UUID> readers,
                                    LostTalesChatUpdatePacket update) {
        tellReaders(messageId, readers, update, null, update);
    }

    private static void tellReaders(long messageId, Set<UUID> readers,
                                    LostTalesChatUpdatePacket update,
                                    EntityPlayerMP editor,
                                    LostTalesChatUpdatePacket forEditor) {
        for (EntityPlayerMP player : onlineReaders(messageId, readers)) {
            LostTalesNetworkHandler.CHANNEL.sendTo(
                    player == editor ? forEditor : update, player);
        }
    }

    private static List<EntityPlayerMP> onlineReaders(long messageId,
                                                      Set<UUID> readers) {
        List<EntityPlayerMP> told = new ArrayList<EntityPlayerMP>();
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null
                || readers == null) {
            return told;
        }
        boolean asked = ChatHistory.asksCurrentAccess(messageId);
        @SuppressWarnings("unchecked")
        List<EntityPlayerMP> online =
                server.getConfigurationManager().playerEntityList;
        for (EntityPlayerMP player : online) {
            if (player != null && readers.contains(player.getUniqueID())
                    && (!asked || ChatHistory.mayRead(messageId,
                            requesterFor(player)))) {
                told.add(player);
            }
        }
        return told;
    }

    static void sendConsoleHistory(EntityPlayerMP player) {
        List<ChatConsoleEvent> events = consoleFor(player,
                ChatConsoleStream.replay(0L));
        for (IMessage packet : ChatLoginReplay.packets(
                Collections.<LostTalesChatMessagePacket>emptyList(), events,
                ChatMessageIdAllocator.next())) {
            LostTalesNetworkHandler.CHANNEL.sendTo(packet, player);
        }
        for (ChatConsoleEvent event : events) {
            if (!ChatConsoleStream.reactionsFor(event.getId(),
                    player.getUniqueID()).isEmpty()) {
                sendConsoleReactions(player, event.getId());
            }
        }
    }

    private static void tellConsoleReactions(long entryId) {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null) {
            return;
        }
        @SuppressWarnings("unchecked")
        List<EntityPlayerMP> online =
                server.getConfigurationManager().playerEntityList;
        for (EntityPlayerMP player : online) {
            if (player != null && ChatChannelPolicy.readsConsole(player)) {
                sendConsoleReactions(player, entryId);
            }
        }
    }

    private static void sendConsoleReactions(EntityPlayerMP player, long entryId) {
        LostTalesNetworkHandler.CHANNEL.sendTo(
                new LostTalesChatReactionSyncPacket(entryId,
                        ChatConsoleStream.reactionsFor(entryId,
                                player.getUniqueID())),
                player);
    }

    private static ChatReplyReference consoleQuote(EntityPlayerMP sender,
                                                   long entryId) {
        ChatConsoleEvent entry = ChatConsoleStream.find(entryId);
        if (entry == null || !ChatChannelPolicy.readsConsole(sender)) {
            return ChatReplyReference.NONE;
        }
        String actor = entry.getActor().trim();
        boolean byServer = actor.length() == 0
                || LostTalesServerBroadcastHook.SERVER_NAME.equalsIgnoreCase(actor);
        String words = entry.getKind() == ChatConsoleEvent.Kind.COMMAND
                ? actor + " used " + entry.getText()
                : byServer ? entry.getText() : actor + " " + entry.getText();
        return ChatReplyReference.of(entryId,
                LostTalesServerBroadcastHook.SERVER_NAME,
                ChatReplyReference.excerptOf(words),
                ChatChannel.SERVER_LOG.getDisplayColor())
                .withHead(LostTalesChatMessagePacket.SERVER_SENDER_ID, true, "");
    }

    public static ChatHistory.Requester requesterFor(EntityPlayerMP player) {
        return new ChatHistory.Requester(player.getUniqueID(),
                ChatChannelPolicy.selectedFactions(player),
                Fellowship.joinings(ChatIdentitySelection.fellowships(player),
                        ChatIdentitySelection.playedId(player)),
                readableChannels(player),
                ChatIdentitySelection.identityIds(player))
                .moderating(moderates(player));
    }

    private static boolean moderates(EntityPlayerMP player) {
        return LostTalesPermissions.has(player, LostTalesCapability.CHAT_MODERATE);
    }

    private static String reactorName(EntityPlayerMP player,
                                      ChatChannel channel,
                                      RoleplayCharacter as) {
        String account = player.getGameProfile() == null
                ? player.getCommandSenderName()
                : player.getGameProfile().getName();
        return as != null && ChatRolePresentation.isInCharacter(channel)
                ? characterNameOrFallback(as, account) : account;
    }

    static boolean notPlayed(EntityPlayerMP sender, RoleplayCharacter worn) {
        if (worn == null) {
            return false;
        }
        RoleplayCharacter played = ChatIdentitySelection.played(sender);
        return played == null
                || !worn.getCharacterId().equals(played.getCharacterId());
    }

    private static List<EntityPlayerMP> onlineOf(Set<UUID> accounts) {
        List<EntityPlayerMP> online = new ArrayList<EntityPlayerMP>();
        for (UUID account : accounts) {
            EntityPlayerMP player = LostTalesServerPlayers.findOnline(account);
            if (player != null) {
                online.add(player);
            }
        }
        return online;
    }

    private static ChatNamedPlayer whisperPartnerOf(long messageId,
                                                    EntityPlayerMP one) {
        for (UUID account : ChatHistory.recipientsOf(messageId)) {
            if (account.equals(one.getUniqueID())) {
                continue;
            }
            EntityPlayerMP online = LostTalesServerPlayers.findOnline(account);
            String name = online != null ? online.getCommandSenderName()
                    : KnownAccounts.nameOf(account);
            if (name.length() == 0) {
                return null;
            }
            AddressedIdentity addressed = resolveIdentity(one.worldObj, account,
                    name, "", ChatHistory.partnerCharacterOf(messageId));
            return new Whispered(account, name, online, addressed == null
                    ? new AddressedIdentity(name, null) : addressed).named();
        }
        return null;
    }

    private static void tellRecipients(Set<UUID> recipients,
                                       LostTalesChatUpdatePacket update) {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null) {
            return;
        }
        @SuppressWarnings("unchecked")
        List<EntityPlayerMP> online =
                server.getConfigurationManager().playerEntityList;
        for (EntityPlayerMP player : online) {
            if (player != null && recipients.contains(player.getUniqueID())) {
                LostTalesNetworkHandler.CHANNEL.sendTo(update, player);
            }
        }
    }

    private static LostTalesChatMessagePacket withPartner(
            LostTalesChatMessagePacket packet, String partner,
            String partnerIdentity) {
        return packet.withoutEcho().withPartner(partner, partnerIdentity);
    }

    static final class AddressedIdentity {
        final String name;
        final UUID characterId;
        final RoleplayCharacter character;

        AddressedIdentity(String name, UUID characterId) {
            this(name, characterId, null);
        }

        AddressedIdentity(String name, UUID characterId,
                          RoleplayCharacter character) {
            this.name = name;
            this.characterId = characterId;
            this.character = character;
        }
    }

    private static AddressedIdentity resolveIdentity(World world, UUID owner,
                                                     String accountName,
                                                     String identityName,
                                                     UUID characterId) {
        String named = identityName == null ? "" : identityName.trim();
        if (characterId == null
                && (named.length() == 0 || named.equalsIgnoreCase(accountName))) {
            return new AddressedIdentity(accountName, null);
        }
        try {
            CharacterRoster roster = CharacterStorage.get(world).getRoster(owner);
            List<RoleplayCharacter> characters = roster == null
                    ? Collections.<RoleplayCharacter>emptyList()
                    : roster.getCharacters();
            for (RoleplayCharacter character : characters) {
                if (character == null) {
                    continue;
                }
                boolean matches = characterId != null
                        ? characterId.equals(character.getCharacterId())
                        : named.equalsIgnoreCase(character.getName());
                if (matches) {
                    return new AddressedIdentity(character.getName(),
                            character.getCharacterId(), character);
                }
            }
        } catch (RuntimeException exception) {
            noteStorageFailure("the character roster", exception);
        }
        return null;
    }

    static final class Whispered {
        final UUID account;
        final String accountName;
        final EntityPlayerMP online;
        final AddressedIdentity addressed;

        Whispered(UUID account, String accountName, EntityPlayerMP online,
                  AddressedIdentity addressed) {
            this.account = account;
            this.accountName = accountName;
            this.online = online;
            this.addressed = addressed;
        }

        boolean mayRead(ChatChannel channel) {
            if (this.online != null) {
                return ChatChannelPolicy.canRead(this.online, channel,
                        ChatIdentitySelection.roles(this.online));
            }
            ChatAbsentReader reader = ChatAbsentReader.of(this.account,
                    this.accountName);
            return reader != null && reader.mayJoin()
                    && ChatChannelPolicy.canRead(reader, channel,
                            reader.accountRoles(), ChatChannelGates.current());
        }

        ChatNamedPlayer named() {
            RoleplayCharacter character = this.addressed.character;
            return character == null
                    ? ChatNamedPlayer.account(this.account, this.accountName)
                    : new ChatNamedPlayer(this.account, this.accountName,
                            character.getCharacterId(),
                            PlayableIdentity.displayName(character,
                                    this.accountName),
                            character.getSkinId());
        }

        ChatHistory.Requester absentRequester(World world) {
            ChatAbsentReader reader = ChatAbsentReader.of(this.account,
                    this.accountName);
            List<ChatChannel> readable = new ArrayList<ChatChannel>();
            Set<UUID> identities = new HashSet<UUID>();
            if (reader != null && reader.mayJoin()) {
                ChatChannelGates gates = ChatChannelGates.current();
                for (ChatChannel channel : ChatChannel.values()) {
                    if (!channel.isScoped() && ChatChannelPolicy.canRead(reader,
                            channel, reader.accountRoles(), gates)) {
                        readable.add(channel);
                    }
                }
            }
            try {
                CharacterRoster roster = CharacterStorage.get(world)
                        .getRoster(this.account);
                if (roster != null) {
                    for (RoleplayCharacter character : roster.getCharacters()) {
                        if (character != null) {
                            identities.add(character.getCharacterId());
                        }
                    }
                }
            } catch (RuntimeException exception) {
                noteStorageFailure("the character roster", exception);
            }
            return new ChatHistory.Requester(this.account,
                    Collections.<String, Long>emptyMap(),
                    Collections.<UUID, Long>emptyMap(), readable, identities);
        }
    }

    private static Whispered addressWhisper(EntityPlayerMP sender, String target,
                                            String targetIdentity,
                                            UUID targetCharacterId) {
        String typed = target == null ? "" : target.trim();
        if (typed.length() == 0 || sender.worldObj == null) {
            return null;
        }
        EntityPlayerMP online = LostTalesServerPlayers.findOnline(typed);
        if (online == null) {
            online = findOnlinePlayingAs(typed);
        }
        UUID account;
        String accountName;
        if (online != null) {
            account = online.getUniqueID();
            accountName = online.getCommandSenderName();
        } else {
            account = KnownAccounts.ownerNamed(sender.worldObj, typed);
            if (account == null) {
                RoleplayCharacter character = namedCharacter(sender, typed);
                account = character == null ? null : character.getOwnerId();
            }
            if (account == null) {
                return null;
            }
            accountName = KnownAccounts.nameOf(account);
            if (accountName.length() == 0) {
                return null;
            }
            online = LostTalesServerPlayers.findOnline(account);
        }
        AddressedIdentity addressed = resolveIdentity(sender.worldObj, account,
                accountName, addressedAs(accountName, typed, targetIdentity,
                        targetCharacterId), targetCharacterId);
        return addressed == null ? null
                : new Whispered(account, accountName, online, addressed);
    }

    private static RoleplayCharacter namedCharacter(EntityPlayerMP sender,
                                                    String name) {
        try {
            return CharacterNames.named(
                    CharacterStorage.get(sender.worldObj).getRosters(), name);
        } catch (RuntimeException exception) {
            noteStorageFailure("the character roster", exception);
            return null;
        }
    }

    static String addressedAs(String accountName, String target,
                              String targetIdentity, UUID targetCharacterId) {
        String named = targetIdentity == null ? "" : targetIdentity;
        String typed = target == null ? "" : target.trim();
        if (named.length() == 0 && targetCharacterId == null
                && !accountName.equalsIgnoreCase(typed)) {
            return typed;
        }
        return named;
    }

    private static EntityPlayerMP findOnlinePlayingAs(String characterName) {
        String named = characterName == null ? "" : characterName.trim();
        if (named.length() == 0) {
            return null;
        }
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null
                || server.getConfigurationManager().playerEntityList == null) {
            return null;
        }
        for (Object candidate : server.getConfigurationManager().playerEntityList) {
            if (!(candidate instanceof EntityPlayerMP)) {
                continue;
            }
            EntityPlayerMP player = (EntityPlayerMP)candidate;
            RoleplayCharacter played = CharacterActiveResolver.get(player);
            if (played != null && named.equalsIgnoreCase(played.getName())) {
                return player;
            }
            for (RoleplayCharacter read : ChatIdentitySelection.alsoRead(player)) {
                if (named.equalsIgnoreCase(read.getName())) {
                    return player;
                }
            }
        }
        return null;
    }

    public static boolean isMuted(EntityPlayerMP player) {
        return player != null && player.worldObj != null
                && !player.worldObj.isRemote && ChatLinePipeline.isMuted(player);
    }

    public static boolean refuseIfMuted(EntityPlayerMP player) {
        if (player == null || player.worldObj == null
                || player.worldObj.isRemote) {
            return false;
        }
        ChatMuteEntry mute = activeMute(player);
        if (mute == null) {
            return false;
        }
        tellMuted(player, mute);
        return true;
    }

    private static ChatMuteEntry activeMute(EntityPlayerMP player) {
        return ChatLinePipeline.muteOf(player.getUniqueID());
    }

    private static void tellMuted(EntityPlayerMP player, ChatMuteEntry mute) {
        boolean hasReason = mute.getReason().length() > 0;
        if (mute.isPermanent()) {
            player.addChatMessage(hasReason
                    ? new ChatComponentTranslation(
                            "chat.losttales.muted.because", mute.getReason())
                    : new ChatComponentTranslation("chat.losttales.muted"));
            return;
        }
        IChatComponent remaining = ChatMuteDurations.remaining(
                mute.getExpiresAtMillis() - System.currentTimeMillis())
                .component();
        player.addChatMessage(hasReason
                ? new ChatComponentTranslation(
                        "chat.losttales.muted.timed.because", remaining,
                        mute.getReason())
                : new ChatComponentTranslation(
                        "chat.losttales.muted.timed", remaining));
    }


    public static void sendAccess(EntityPlayerMP player) {
        sendAccess(player, roleHolders(null));
    }

    private static void sendAccess(
            EntityPlayerMP player,
            List<LostTalesChatAccessPacket.RoleHolder> roleHolders) {
        if (player == null || player.worldObj == null
                || player.worldObj.isRemote) {
            return;
        }
        boolean moderator = LostTalesPermissions.has(player,
                LostTalesCapability.CHAT_MODERATE);
        int roles = ChatIdentitySelection.roles(player);
        int accountRoles = ChatAccountRoleResolver.resolve(player, null);
        LostTalesNetworkHandler.CHANNEL.sendTo(
                new LostTalesChatAccessPacket(
                        roles,
                        roleHolders,
                        moderator ? mutedSenders(player)
                                : Collections.<UUID>emptyList(),
                        ChatRoleCatalog.server().roles(),
                        openChannelIds(player, roles, true),
                        openChannelIds(player, roles, false),
                        moderator,
                        LostTalesPermissions.has(player,
                                LostTalesCapability.SERVER_CONFIG),
                        heldCapabilityIds(player,
                                ChatAccountRoleResolver.grantingMask(player)),
                        accountRoles,
                        ChatChannelPolicy.ownCharacterRoles(player),
                        ChatSpeechRange.TALK.blocks(),
                        ChatChannelIconCatalog.current(),
                        ChatProfanityCatalog.serverWords())
                        .withSpeechRanges(ChatSpeechRange.WHISPER.blocks(),
                                ChatSpeechRange.SHOUT.blocks())
                        .withPrivateCommands(ChatCommandText.serverNames())
                        .withDiscordLinks(linksReadBy(
                                LostTalesDiscordBridge.getInstance().links(),
                                readerOf(player, roles)))
                        .withDiscordStatuses(LostTalesDiscordBridge.getInstance()
                                .followsMemberStatuses())
                        .withWhispersLogged(LostTalesConfig.chatAuditLogEnabled),
                player);
        ChatIdentitySelection.sendState(player);
    }

    interface ConversationReader {
        boolean reads(ChatChannel channel, String factionScope);
    }

    static List<String> linksReadBy(List<LostTalesDiscordBridge.Link> links,
                                    ConversationReader reader) {
        List<String> keys = new ArrayList<String>();
        for (LostTalesDiscordBridge.Link link : links) {
            if (link != null && link.channel != null
                    && reader.reads(link.channel, link.factionScope)) {
                keys.add(link.key);
            }
        }
        return keys;
    }

    private static ConversationReader readerOf(final EntityPlayerMP player,
                                               final int roles) {
        return new ConversationReader() {
            @Override
            public boolean reads(ChatChannel channel, String factionScope) {
                return ChatChannelPolicy.canRead(player, channel, roles)
                        && (factionScope.length() == 0
                                || ChatIdentitySelection.readsFaction(player,
                                        factionScope));
            }
        };
    }

    private static List<String> heldCapabilityIds(EntityPlayerMP player,
                                                  int grantingRoles) {
        ChatRoleCatalog roles = ChatRoleCatalog.server();
        LostTalesPermissionCatalog permissions = LostTalesPermissionCatalog.current();
        List<String> held = new ArrayList<String>();
        for (LostTalesCapability capability : LostTalesCapability.all()) {
            if (LostTalesPermissions.decide(
                    player.canCommandSenderUseCommand(capability.getRequiredOpLevel(),
                            LostTalesPermissions.NODE),
                    grantingRoles, capability, roles, permissions)) {
                held.add(capability.getId());
            }
        }
        return held;
    }

    private static List<String> openChannelIds(EntityPlayerMP player, int roles,
                                               boolean read) {
        List<String> open = new ArrayList<String>();
        for (ChatChannel channel : ChatChannel.values()) {
            boolean allowed = read
                    ? ChatChannelPolicy.canRead(player, channel, roles)
                    : ChatChannelPolicy.canSend(player, channel, roles);
            if (allowed) {
                open.add(channel.getId());
            }
        }
        return open;
    }

    private static List<UUID> mutedSenders(EntityPlayerMP moderator) {
        try {
            List<ChatMuteEntry> active = ChatMuteStorage.get(moderator.worldObj)
                    .getActiveMutes(System.currentTimeMillis());
            List<UUID> ids = new ArrayList<UUID>(active.size());
            for (ChatMuteEntry mute : active) {
                ids.add(mute.getAccountId());
            }
            return ids;
        } catch (RuntimeException exception) {
            noteStorageFailure("the mute list", exception);
            return Collections.emptyList();
        }
    }

    public static void sendAccessToModerators() {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null
                || server.getConfigurationManager().playerEntityList == null) {
            return;
        }
        List<LostTalesChatAccessPacket.RoleHolder> holders = roleHolders(null);
        @SuppressWarnings("unchecked")
        List<EntityPlayerMP> online =
                server.getConfigurationManager().playerEntityList;
        for (EntityPlayerMP player : online) {
            if (player != null && LostTalesPermissions.has(player,
                    LostTalesCapability.CHAT_MODERATE)) {
                sendAccess(player, holders);
            }
        }
    }

    public static void sendAccessToAll(EntityPlayerMP leaving) {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null
                || server.getConfigurationManager().playerEntityList == null) {
            return;
        }
        List<LostTalesChatAccessPacket.RoleHolder> holders =
                roleHolders(leaving);
        LostTalesChatRoleRosterWatcher.noteBroadcast(signatureOf(holders));
        @SuppressWarnings("unchecked")
        List<EntityPlayerMP> online =
                server.getConfigurationManager().playerEntityList;
        for (EntityPlayerMP recipient : online) {
            if (recipient != null && recipient != leaving) {
                sendAccess(recipient, holders);
            }
        }
    }

    static String roleRosterSignature() {
        return signatureOf(roleHolders(null));
    }

    private static String signatureOf(
            List<LostTalesChatAccessPacket.RoleHolder> holders) {
        List<String> entries = new ArrayList<String>(holders.size());
        for (LostTalesChatAccessPacket.RoleHolder holder : holders) {
            entries.add(holder.getName().toLowerCase(java.util.Locale.ROOT)
                    + ':' + holder.getMask() + ':' + holder.getAccountMask()
                    + ':' + holder.getCharacterId());
        }
        Collections.sort(entries);
        StringBuilder signature = new StringBuilder();
        for (int index = 0; index < entries.size(); index++) {
            signature.append(entries.get(index)).append(';');
        }
        return signature.toString();
    }

    private static List<LostTalesChatAccessPacket.RoleHolder> roleHolders(
            EntityPlayerMP excluded) {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null
                || server.getConfigurationManager().playerEntityList == null) {
            return Collections.emptyList();
        }
        @SuppressWarnings("unchecked")
        List<EntityPlayerMP> online =
                server.getConfigurationManager().playerEntityList;
        List<LostTalesChatAccessPacket.RoleHolder> holders =
                new ArrayList<LostTalesChatAccessPacket.RoleHolder>();
        for (EntityPlayerMP player : online) {
            if (player == null || player == excluded) {
                continue;
            }
            int mask = ChatChannelPolicy.playedRoles(player);
            if (mask != 0) {
                RoleplayCharacter active = CharacterActiveResolver.get(player);
                holders.add(new LostTalesChatAccessPacket.RoleHolder(
                        player.getGameProfile() == null
                                ? player.getCommandSenderName()
                                : player.getGameProfile().getName(),
                        mask, ChatAccountRoleResolver.resolve(player) & mask,
                        active == null ? null : active.getCharacterId()));
            }
        }
        return holders;
    }

    private static List<ChatShowcase> resolveShowcases(
            EntityPlayerMP sender, String message,
            List<ChatShareReference> references) {
        if (references == null || references.isEmpty()) {
            return Collections.emptyList();
        }
        List<ChatShareTokenParser.Token> tokens =
                ChatShareTokenParser.parse(message);
        int count = Math.min(tokens.size(), Math.min(
                references.size(), ChatShareTokenParser.MAX_TOKENS));
        List<ChatShowcase> result = new ArrayList<ChatShowcase>(count);
        boolean itemUnavailable = false;
        boolean itemTooLarge = false;
        boolean markerUnavailable = false;
        boolean questUnavailable = false;
        boolean overBudget = false;
        int budget = ChatShowcase.MAX_TOTAL_BYTES;
        for (int index = 0; index < count; index++) {
            ChatShareTokenParser.Token token = tokens.get(index);
            ChatShareReference reference = references.get(index);
            if (reference == null || reference.getKind() != token.kind) {
                if (token.kind == ChatShareKind.MARKER) {
                    markerUnavailable = true;
                } else if (token.kind == ChatShareKind.QUEST) {
                    questUnavailable = true;
                } else {
                    itemUnavailable = true;
                }
                continue;
            }
            if (token.kind == ChatShareKind.ITEM) {
                ItemStack stack = itemInSlot(sender.inventory, reference);
                if (stack == null) {
                    itemUnavailable = true;
                    continue;
                }
                byte[] encoded = ChatShowcase.encodeStack(stack.copy());
                if (encoded == null) {
                    itemTooLarge = true;
                    continue;
                }
                ChatShowcase item = ChatShowcase.item(index, encoded);
                if (item.serializedBytes() > budget) {
                    overBudget = true;
                    continue;
                }
                budget -= item.serializedBytes();
                result.add(item);
            } else if (token.kind == ChatShareKind.MARKER) {
                ChatShowcase marker = resolveMarker(sender, reference, index);
                if (marker == null) {
                    markerUnavailable = true;
                    continue;
                }
                if (marker.serializedBytes() > budget) {
                    overBudget = true;
                    continue;
                }
                budget -= marker.serializedBytes();
                result.add(marker);
            } else {
                ChatShowcase quest = LostTalesQuestShareResolver.resolve(
                        sender, reference.getQuestReference(), index);
                if (quest == null) {
                    questUnavailable = true;
                    continue;
                }
                if (quest.serializedBytes() > budget) {
                    overBudget = true;
                    continue;
                }
                budget -= quest.serializedBytes();
                result.add(quest);
            }
        }
        if (itemUnavailable) {
            sender.addChatMessage(new ChatComponentTranslation(
                    "chat.losttales.item.unavailable"));
        }
        if (itemTooLarge) {
            sender.addChatMessage(new ChatComponentTranslation(
                    "chat.losttales.item.too_large"));
        }
        if (markerUnavailable) {
            sender.addChatMessage(new ChatComponentTranslation(
                    "chat.losttales.marker.unavailable"));
        }
        if (questUnavailable) {
            sender.addChatMessage(new ChatComponentTranslation(
                    "chat.losttales.quest.unavailable"));
        }
        if (overBudget) {
            sender.addChatMessage(new ChatComponentTranslation(
                    "chat.losttales.share.too_many"));
        }
        return result;
    }

    static ItemStack itemInSlot(InventoryPlayer inventory,
                                ChatShareReference reference) {
        if (inventory == null || reference == null
                || reference.getKind() != ChatShareKind.ITEM
                || !reference.isResolved()) {
            return null;
        }
        ItemStack stack = inventory.getStackInSlot(reference.getSlot());
        if (stack == null || stack.getItem() == null || stack.stackSize <= 0) {
            return null;
        }
        return stack;
    }

    private static void deliver(LostTalesChatMessagePacket packet,
                                EntityPlayerMP sender,
                                ChatChannelPolicy.Routing routing,
                                UUID authorId, String identityName) {
        LostTalesChatMessagePacket shared = packet.withoutEcho()
                .narratedForOthers();
        ChatReplyReference quote = packet.getReply();
        boolean nearbyQuote = ChatHistory.quotesNearby(quote);
        boolean unseen = packet.isUnseen() || quote.isUnseen();
        Set<UUID> quoteReaders = nearbyQuote ? new HashSet<UUID>() : null;
        boolean nearby = sender != null
                && ChatSpeechRange.appliesTo(packet.getChannel());
        int rangeBlocks = packet.getSpeechRange().blocks();
        Set<UUID> nearReaders = new HashSet<UUID>();
        Set<UUID> farReaders = new HashSet<UUID>();
        for (EntityPlayerMP recipient : routing.recipients) {
            LostTalesChatMessagePacket copy =
                    sender != null && recipient == sender ? packet : shared;
            if (nearby && recipient != sender) {
                int step = ChatSpeechRange.stepFor(Math.sqrt(
                        recipient.getDistanceSqToEntity(sender)), rangeBlocks);
                copy = copy.withDistanceStep(step);
                if (step == ChatSpeechRange.NEAR_STEP) {
                    nearReaders.add(recipient.getUniqueID());
                } else if (step == ChatSpeechRange.FAR_STEP) {
                    farReaders.add(recipient.getUniqueID());
                }
            }
            if (nearbyQuote || unseen) {
                boolean heard = !nearbyQuote || ChatHistory.showsQuoteTo(
                        quote, requesterFor(recipient));
                if (heard && quoteReaders != null) {
                    quoteReaders.add(recipient.getUniqueID());
                }
                copy = ChatReaderView.forReader(copy, recipient.getUniqueID(),
                        unseen && moderates(recipient), heard);
            }
            LostTalesNetworkHandler.CHANNEL.sendTo(copy, recipient);
        }
        ChatHistory.record(packet.getMessageId(), authorId, identityName,
                packet.withoutEcho(), shared, routing.recipientIds(), routing.audience,
                quoteReaders, nearReaders, farReaders);
    }

    private static List<ChatChannel> readableChannels(EntityPlayerMP player) {
        int roles = ChatIdentitySelection.roles(player);
        List<ChatChannel> readable = new ArrayList<ChatChannel>();
        for (ChatChannel channel : ChatChannel.values()) {
            if (ChatChannelPolicy.canRead(player, channel, roles)) {
                readable.add(channel);
            }
        }
        return readable;
    }

    public static void sendContextHistory(EntityPlayerMP player, ChatChannel channel,
                                          String scopeValue, long sinceMessageId) {
        if (player == null || player.worldObj == null || player.worldObj.isRemote
                || channel == null || !channel.isScoped()
                || scopeValue == null || scopeValue.length() == 0) {
            return;
        }
        ChatHistory.Requester reader = requesterFor(player);
        if (!isIn(reader, channel, scopeValue)) {
            return;
        }
        List<LostTalesChatMessagePacket> lines = sendable(ChatHistory.replayForContext(
                reader, channel, scopeValue, sinceMessageId));
        if (!sendHistory(player, lines)) {
            return;
        }
        FMLLog.info("[losttales/chat/history] replayed %d lines of %s/%s to %s",
                Integer.valueOf(lines.size()), channel.getId(), scopeValue,
                player.getCommandSenderName());
    }

    public static void sendOlderHistory(EntityPlayerMP player, ChatChannel channel,
                                        String scopeValue, long beforeMessageId) {
        if (player == null || player.worldObj == null || player.worldObj.isRemote
                || channel == null || !ChatMessageIds.isServerId(beforeMessageId)) {
            return;
        }
        String scope = scopeValue == null ? "" : scopeValue.trim();
        if (channel == ChatChannel.WHISPER ? scope.length() == 0
                : channel.isScoped() == (scope.length() == 0)) {
            return;
        }
        ChatHistory.Requester reader = requesterFor(player);
        if (!readsConversation(reader, channel, scope)) {
            return;
        }
        List<LostTalesChatMessagePacket> lines = sendable(ChatHistory.replayBefore(
                reader, channel, scope, beforeMessageId));
        if (!sendHistory(player, lines)) {
            return;
        }
        FMLLog.info("[losttales/chat/history] replayed %d older lines of %s%s to %s",
                Integer.valueOf(lines.size()), channel.getId(),
                scope.length() == 0 ? "" : "/" + scope,
                player.getCommandSenderName());
    }

    static boolean readsConversation(ChatHistory.Requester reader,
                                     ChatChannel channel, String scope) {
        if (reader == null || channel == null
                || !reader.readableChannels.contains(channel.getId())) {
            return false;
        }
        if (!channel.isScoped()) {
            return true;
        }
        return scope != null && scope.length() > 0 && isIn(reader, channel, scope);
    }

    private static boolean isIn(ChatHistory.Requester reader, ChatChannel channel,
                                String scope) {
        if (channel.getScope() == ChatChannelScope.FELLOWSHIP) {
            UUID fellowshipId = ChatFellowship.idOf(scope);
            return reader.inFellowship(fellowshipId);
        }
        return reader.ownedFactions.containsKey(scope);
    }

    private static boolean sendHistory(EntityPlayerMP player,
                                       List<LostTalesChatMessagePacket> lines) {
        if (lines.isEmpty()) {
            return false;
        }
        for (int from = 0; from < lines.size();
             from += LostTalesChatHistorySyncPacket.MAX_MESSAGES) {
            LostTalesNetworkHandler.CHANNEL.sendTo(
                    new LostTalesChatHistorySyncPacket(lines.subList(from,
                            Math.min(lines.size(), from
                                    + LostTalesChatHistorySyncPacket.MAX_MESSAGES))),
                    player);
        }
        return true;
    }

    // Lines whose channel or role is gone are left out, otherwise the encoder would drop the
    // connection.
    private static List<LostTalesChatMessagePacket> sendable(
            List<LostTalesChatMessagePacket> lines) {
        List<LostTalesChatMessagePacket> kept =
                new ArrayList<LostTalesChatMessagePacket>(lines.size());
        int dropped = 0;
        for (LostTalesChatMessagePacket line : lines) {
            if (line != null && line.isWellFormed()) {
                kept.add(line);
            } else {
                dropped++;
            }
        }
        if (dropped > 0) {
            FMLLog.warning("[%s] %d kept chat lines can no longer be sent and were left out of a replay",
                    LostTalesMetaData.MOD_ID, Integer.valueOf(dropped));
        }
        return kept;
    }

    public static void sendLoginReplay(EntityPlayerMP player) {
        if (player == null || player.worldObj == null
                || player.worldObj.isRemote) {
            return;
        }
        long arrivalId = LostTalesServerBroadcastHook.takeJoinLine(
                player.getCommandSenderName());
        if (ChatMessageIds.isServerId(arrivalId)) {
            ChatHistory.namePlayer(arrivalId,
                    LostTalesServerBroadcastHook.namedAccount(player));
        } else {
            arrivalId = ChatMessageIdAllocator.next();
        }
        List<LostTalesChatMessagePacket> lines = sendable(ChatHistory.replayFor(
                requesterFor(player), ChatMessageIds.NONE));
        List<ChatConsoleEvent> events = ChatChannelPolicy.readsConsole(player)
                ? consoleFor(player, ChatConsoleStream.replay(0L))
                : Collections.<ChatConsoleEvent>emptyList();
        List<IMessage> packets = ChatLoginReplay.packets(lines, events,
                arrivalId);
        for (IMessage packet : packets) {
            LostTalesNetworkHandler.CHANNEL.sendTo(packet, player);
        }
        for (ChatConsoleEvent event : events) {
            if (!ChatConsoleStream.reactionsFor(event.getId(),
                    player.getUniqueID()).isEmpty()) {
                sendConsoleReactions(player, event.getId());
            }
        }
        FMLLog.info("[%s] Replayed %d of %d kept chat lines and %d console entries in %d packets to %s",
                LostTalesMetaData.MOD_ID, lines.size(), ChatHistory.size(),
                events.size(), packets.size(), player.getCommandSenderName());
    }

    private static ChatShowcase resolveMarker(EntityPlayerMP sender,
                                              ChatShareReference reference,
                                              int tokenIndex) {
        if (!reference.isResolved()) {
            return null;
        }
        try {
            LostTalesMapMarkerRecord record = LostTalesMapMarkerStorage
                    .get(sender.worldObj).getRecord(reference.getMarkerId());
            if (record == null
                    || !LostTalesMapMarkerVisibilityPolicy.canView(
                            record, sender)) {
                return null;
            }
            if (!LostTalesWaypointFastTravelPolicy.hasVisited(sender, record)) {
                return null;
            }
            return ChatShowcase.marker(tokenIndex, record.getId(),
                    record.getName(), LostTalesWaystonePlacers.shown(
                            sender.worldObj, record.getNamedAfter()),
                    record.getIconName(), record.getColorName(),
                    record.getDimensionId(), record.getX(), record.getZ());
        } catch (RuntimeException exception) {
            FMLLog.warning("[losttales/chat] Could not find the shared marker "
                    + "%s for %s: %s", reference.getMarkerId(),
                    sender.getUniqueID(), exception.toString());
            return null;
        }
    }

    private static String characterNameOrFallback(
            RoleplayCharacter character, String accountName) {
        return PlayableIdentity.displayName(character, accountName);
    }
}
