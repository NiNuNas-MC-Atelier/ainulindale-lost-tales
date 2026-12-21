package com.ninuna.losttales.network.packet;

import com.ninuna.losttales.LostTalesMod;
import com.ninuna.losttales.chat.ChatAccountRole;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatConsoleEvent;
import com.ninuna.losttales.chat.ChatMessageValidator;
import com.ninuna.losttales.chat.ChatNamedPlayer;
import com.ninuna.losttales.chat.ChatReactionSummary;
import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.chat.ChatReplyReference;
import com.ninuna.losttales.chat.share.ChatQuestCard;
import com.ninuna.losttales.chat.share.ChatShareKind;
import com.ninuna.losttales.chat.share.ChatShareTokenParser;
import com.ninuna.losttales.chat.share.ChatShowcase;
import com.ninuna.losttales.chat.ChatNarrator;
import com.ninuna.losttales.chat.ChatSpeechRange;
import com.ninuna.losttales.chat.ChatTypedText;
import com.ninuna.losttales.chat.ChatUnseenVoice;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class LostTalesChatMessagePacket implements IMessage {
    public static final UUID DISCORD_SENDER_ID = UUID.nameUUIDFromBytes(
            "losttales:discord".getBytes(
                    java.nio.charset.Charset.forName("UTF-8")));

    public static UUID discordSenderId(String discordUserId) {
        if (discordUserId == null) {
            return DISCORD_SENDER_ID;
        }
        try {
            return new UUID(DISCORD_SENDER_ID.getMostSignificantBits(),
                    Long.parseUnsignedLong(discordUserId.trim()));
        } catch (NumberFormatException malformed) {
            return DISCORD_SENDER_ID;
        }
    }

    public static boolean isDiscordSender(UUID senderId) {
        return senderId != null && senderId.getMostSignificantBits()
                == DISCORD_SENDER_ID.getMostSignificantBits();
    }

    public static final UUID SERVER_SENDER_ID = UUID.nameUUIDFromBytes(
            "losttales:server".getBytes(
                    java.nio.charset.Charset.forName("UTF-8")));

    public static boolean isServerSender(UUID senderId) {
        return SERVER_SENDER_ID.equals(senderId);
    }

    public static final UUID CLIENT_SENDER_ID = UUID.nameUUIDFromBytes(
            "losttales:client".getBytes(
                    java.nio.charset.Charset.forName("UTF-8")));

    public static boolean isClientSender(UUID senderId) {
        return CLIENT_SENDER_ID.equals(senderId);
    }

    public static boolean isSystemSender(UUID senderId) {
        return isServerSender(senderId) || isClientSender(senderId);
    }


    public static String discordUserIdOf(UUID senderId) {
        if (!isDiscordSender(senderId) || DISCORD_SENDER_ID.equals(senderId)) {
            return "";
        }
        return Long.toUnsignedString(senderId.getLeastSignificantBits());
    }

    public static boolean mayCarryBody(UUID senderId) {
        return isSystemSender(senderId) || isDiscordSender(senderId);
    }

    public static final int MAX_BODY_BYTES = 8192;
    public static final int MAX_PACKET_BYTES = 2048
            + 1 + 1
            + ChatMessageValidator.MAX_UTF8_BYTES
            + ChatShowcase.MAX_TOTAL_BYTES
            + ChatReplyReference.MAX_AUTHOR_BYTES
            + ChatReplyReference.MAX_EXCERPT_BYTES
            + 4
            + 1 + 16 + 1 + 4 + ChatReplyReference.MAX_SKIN_ID_BYTES
            + 4 + ChatReplyReference.MAX_LINK_BYTES
            + 4 + MAX_BODY_BYTES
            + LostTalesChatNamedPlayerCodec.MAX_BYTES
            + LostTalesChatReactionCodec.MAX_BYTES
            + LostTalesChatRoleMentionCodec.MAX_BYTES
            + 1
            + 5 + ChatTypedText.MAX_UTF8_BYTES
            + 1 + 1
            + 1 + 1;
    private static final int MAX_CHANNEL_BYTES = 16;
    private static final int MAX_IDENTITY_BYTES = 256;
    private static final int MAX_ACCOUNT_NAME_BYTES = 64;
    private static final int MAX_TITLE_BYTES = 256;
    private static final int MAX_SKIN_ID_BYTES = 128;
    private static final int MAX_FACTION_ID_BYTES = 128;
    private static final int MAX_SCOPE_VALUE_BYTES = 128;
    private static final int MAX_PAGE_ID_BYTES = ChatConsoleEvent.MAX_CONTEXT_LENGTH;

    private String channelId = "";
    private UUID senderId;
    private String identityName = "";
    private String accountName = "";
    // A character's LOTR title as its lang key, or a Discord member's server name. Empty for none.
    private String title = "";
    private int titleColor;
    private int nameColor;
    private String message = "";
    private boolean action;
    private long timestampMillis;
    private String skinId = "";
    private List<ChatShowcase> showcases = Collections.emptyList();
    private String factionId = "";
    private String partner = "";
    private String partnerIdentity = "";
    private long echoNonce;
    private int roles;
    private boolean accountLine;
    private UUID identityCharacterId;
    private String scopeValue = "";
    // For a server line answering a command, the page it was typed in. The client files the answer
    // there.
    private String pageId = "";
    private UUID ownCharacterId;
    private UUID partnerCharacterId;
    private long messageId;
    private ChatReplyReference reply = ChatReplyReference.NONE;
    // A server line keeps its hover, colours and links, so a replay shows it like the live line.
    // Empty for player lines and for a component that wouldn't fit.
    private String bodyJson = "";
    private List<ChatNamedPlayer> namedPlayers = Collections.emptyList();
    // Added per reader, never stored, since "is it mine" is each reader's own.
    private ChatReactionSummary reactions = ChatReactionSummary.EMPTY;
    private List<String> mentionedRoles = Collections.emptyList();
    private boolean notInWorld;
    private String typed = "";
    private boolean unseen;
    private ChatSpeechRange speechRange = ChatSpeechRange.TALK;
    private int distanceStep = ChatSpeechRange.USUAL_STEP;
    private boolean malformed;

    public LostTalesChatMessagePacket() {}

    public LostTalesChatMessagePacket(
            ChatChannel channel, UUID senderId, String identityName,
            String accountName, String title,
            int titleColor, int nameColor,
            String message, long timestampMillis, String skinId,
            List<ChatShowcase> showcases, String factionId,
            String partner, int roles, boolean accountLine,
            long messageId, ChatReplyReference reply) {
        this(channel, senderId, identityName, accountName, title, titleColor,
                nameColor, message, timestampMillis, skinId, showcases,
                factionId, partner, roles, accountLine, messageId, reply,
                "", 0L, null, null, null, "");
    }

    public LostTalesChatMessagePacket(
            ChatChannel channel, UUID senderId, String identityName,
            String accountName, String title,
            int titleColor, int nameColor,
            String message, long timestampMillis, String skinId,
            List<ChatShowcase> showcases, String factionId,
            String partner, int roles, boolean accountLine,
            long messageId, ChatReplyReference reply,
            String partnerIdentity) {
        this(channel, senderId, identityName, accountName, title, titleColor,
                nameColor, message, timestampMillis, skinId, showcases,
                factionId, partner, roles, accountLine, messageId, reply,
                partnerIdentity, 0L, null, null, null, "");
    }

    public LostTalesChatMessagePacket(
            ChatChannel channel, UUID senderId, String identityName,
            String accountName, String title,
            int titleColor, int nameColor,
            String message, long timestampMillis, String skinId,
            List<ChatShowcase> showcases, String factionId,
            String partner, int roles, boolean accountLine,
            long messageId, ChatReplyReference reply,
            String partnerIdentity, long echoNonce,
            UUID identityCharacterId) {
        this(channel, senderId, identityName, accountName, title, titleColor,
                nameColor, message, timestampMillis, skinId, showcases,
                factionId, partner, roles, accountLine, messageId, reply,
                partnerIdentity, echoNonce, identityCharacterId, null, null,
                "");
    }

    private LostTalesChatMessagePacket(
            ChatChannel channel, UUID senderId, String identityName,
            String accountName, String title,
            int titleColor, int nameColor,
            String message, long timestampMillis, String skinId,
            List<ChatShowcase> showcases, String factionId,
            String partner, int roles, boolean accountLine,
            long messageId, ChatReplyReference reply,
            String partnerIdentity, long echoNonce,
            UUID identityCharacterId, UUID ownCharacterId,
            UUID partnerCharacterId, String scopeValue) {
        this.scopeValue = scopedChannel(channel) && scopeValue != null
                ? scopeValue.trim() : "";
        this.identityCharacterId = accountLine ? null : identityCharacterId;
        boolean whisper = channel == ChatChannel.WHISPER;
        this.ownCharacterId = whisper ? ownCharacterId : null;
        this.partnerCharacterId = whisper ? partnerCharacterId : null;
        this.echoNonce = echoNonce;
        this.partnerIdentity = partnerIdentity == null ? ""
                : partnerIdentity.trim();
        this.reply = reply == null ? ChatReplyReference.NONE : reply;
        this.messageId = messageId;
        this.accountLine = accountLine;
        this.roles = roles;
        this.partner = partner == null ? "" : partner.trim();
        this.channelId = channel == null ? "" : channel.getId();
        this.senderId = senderId;
        this.identityName = identityName == null ? "" : identityName;
        this.accountName = accountName == null ? "" : accountName;
        this.title = title == null ? "" : title;
        this.titleColor = titleColor;
        this.nameColor = nameColor;
        this.message = message == null ? "" : message;
        this.timestampMillis = timestampMillis;
        this.skinId = skinId == null ? "" : skinId;
        this.showcases = showcases == null || showcases.isEmpty()
                ? Collections.<ChatShowcase>emptyList()
                : Collections.unmodifiableList(
                        new ArrayList<ChatShowcase>(showcases));
        this.factionId = factionId == null ? "" : factionId;
        validate();
    }

    @Override
    public void fromBytes(ByteBuf buffer) {
        this.malformed = false;
        try {
            if (buffer == null || buffer.readableBytes() > MAX_PACKET_BYTES) {
                throw new LostTalesPacketCodec.DecodeException(
                        "invalid chat message packet size");
            }
            this.channelId = LostTalesPacketCodec.readUtf8String(
                    buffer, MAX_CHANNEL_BYTES);
            this.senderId = new UUID(buffer.readLong(), buffer.readLong());
            this.identityName = LostTalesPacketCodec.readUtf8String(
                    buffer, MAX_IDENTITY_BYTES);
            this.accountName = LostTalesPacketCodec.readUtf8String(
                    buffer, MAX_ACCOUNT_NAME_BYTES);
            this.title = LostTalesPacketCodec.readUtf8String(
                    buffer, MAX_TITLE_BYTES);
            this.titleColor = buffer.readInt();
            this.nameColor = buffer.readInt();
            this.message = LostTalesPacketCodec.readUtf8String(
                    buffer, ChatMessageValidator.MAX_UTF8_BYTES);
            this.action = buffer.readBoolean();
            this.timestampMillis = buffer.readLong();
            this.skinId = LostTalesPacketCodec.readUtf8String(
                    buffer, MAX_SKIN_ID_BYTES);
            int count = buffer.readUnsignedByte();
            if (count > ChatShareTokenParser.MAX_TOKENS) {
                throw new LostTalesPacketCodec.DecodeException(
                        "too many showcases");
            }
            List<ChatShowcase> decoded = new ArrayList<ChatShowcase>(count);
            for (int index = 0; index < count; index++) {
                decoded.add(readShowcase(buffer));
            }
            this.showcases = Collections.unmodifiableList(decoded);
            this.factionId = LostTalesPacketCodec.readUtf8String(
                    buffer, MAX_FACTION_ID_BYTES);
            this.partner = LostTalesPacketCodec.readUtf8String(
                    buffer, MAX_IDENTITY_BYTES).trim();
            this.accountLine = buffer.readBoolean();
            this.messageId = buffer.readLong();
            long replyTo = buffer.readLong();
            this.partnerIdentity = LostTalesPacketCodec.readUtf8String(
                    buffer, MAX_IDENTITY_BYTES).trim();
            this.echoNonce = buffer.readLong();
            this.reply = replyTo == ChatMessageIds.NONE
                    ? ChatReplyReference.NONE
                    : ChatReplyReference.of(replyTo,
                            LostTalesPacketCodec.readUtf8String(buffer,
                                    ChatReplyReference.MAX_AUTHOR_BYTES),
                            LostTalesPacketCodec.readUtf8String(buffer,
                                    ChatReplyReference.MAX_EXCERPT_BYTES));
            if (ChatMessageIds.isLocalId(replyTo)
                    || (replyTo != ChatMessageIds.NONE
                            && !this.reply.exists())) {
                throw new LostTalesPacketCodec.DecodeException(
                        "invalid chat reply reference");
            }
            if (this.messageId < ChatMessageIds.NONE) {
                throw new LostTalesPacketCodec.DecodeException(
                        "invalid chat message id");
            }
            this.roles = buffer.readInt();
            this.identityCharacterId = readOptionalUuid(buffer);
            if (this.identityCharacterId != null && this.accountLine) {
                throw new LostTalesPacketCodec.DecodeException(
                        "an account line has a character");
            }
            this.ownCharacterId = readOptionalUuid(buffer);
            this.partnerCharacterId = readOptionalUuid(buffer);
            if ((this.ownCharacterId != null || this.partnerCharacterId != null)
                    && ChatChannel.fromId(this.channelId) != ChatChannel.WHISPER) {
                throw new LostTalesPacketCodec.DecodeException(
                        "conversation ids on a line that is not a whisper");
            }
            String scope = LostTalesPacketCodec.readUtf8String(
                    buffer, MAX_SCOPE_VALUE_BYTES);
            if (scope.length() > 0 && !scopedChannel(getChannel())) {
                throw new LostTalesPacketCodec.DecodeException(
                        "a conversation scope on a channel without scopes");
            }
            this.scopeValue = scope;
            if (this.reply.isAnchored()) {
                this.reply = ChatReplyReference.of(
                        this.reply.getMessageId(), this.reply.getAuthor(),
                        this.reply.getExcerpt(), buffer.readInt());
            } else {
                this.reply = buffer.readBoolean() ? ChatReplyReference.UNKEPT
                        : ChatReplyReference.NONE;
            }
            UUID quotedSender = readOptionalUuid(buffer);
            boolean quotedAccountLine = buffer.readBoolean();
            String quotedSkin = LostTalesPacketCodec.readUtf8String(
                    buffer, ChatReplyReference.MAX_SKIN_ID_BYTES);
            if (quotedSender != null) {
                if (!this.reply.isAnchored()) {
                    throw new LostTalesPacketCodec.DecodeException(
                            "a head on a quote without a message");
                }
                this.reply = this.reply.withHead(quotedSender,
                        quotedAccountLine, quotedSkin);
            }
            boolean quotedAction = buffer.readBoolean();
            if (quotedAction && !this.reply.isAnchored()) {
                throw new LostTalesPacketCodec.DecodeException(
                        "an empty action quote");
            }
            this.reply = this.reply.asAction(quotedAction);
            String forwardedFrom = LostTalesPacketCodec.readUtf8String(
                    buffer, ChatReplyReference.MAX_LINK_BYTES);
            if (forwardedFrom.length() > 0) {
                if (!this.reply.isAnchored()
                        || this.reply.getExcerpt().length() > 0
                        || this.reply.isAction()
                        || forwardedFrom.charAt(0) != '#') {
                    throw new LostTalesPacketCodec.DecodeException(
                            "invalid chat forward");
                }
                this.reply = ChatReplyReference.forward(
                        this.reply.getMessageId(), this.reply.getAuthor(),
                        this.reply.getAuthorColor(), forwardedFrom)
                        .withHeadOf(this.reply);
            }
            String body = LostTalesPacketCodec.readUtf8String(
                    buffer, MAX_BODY_BYTES);
            if (body.length() > 0 && !mayCarryBody(this.senderId)) {
                throw new LostTalesPacketCodec.DecodeException(
                        "a component on a player's line");
            }
            this.bodyJson = body;
            this.namedPlayers = LostTalesChatNamedPlayerCodec.read(buffer);
            this.reactions = LostTalesChatReactionCodec.read(buffer);
            this.pageId = LostTalesPacketCodec.readUtf8String(buffer,
                    MAX_PAGE_ID_BYTES);
            this.mentionedRoles = LostTalesChatRoleMentionCodec.read(buffer);
            this.notInWorld = buffer.readBoolean();
            this.typed = LostTalesPacketCodec.readUtf8String(buffer,
                    ChatTypedText.MAX_UTF8_BYTES);
            this.unseen = buffer.readBoolean();
            if (isUnseenVoice() && !this.unseen) {
                throw new LostTalesPacketCodec.DecodeException(
                        "an unseen voice on a line that was not hidden");
            }
            boolean quotedUnseen = buffer.readBoolean();
            if (quotedUnseen && !this.reply.isAnchored()) {
                throw new LostTalesPacketCodec.DecodeException(
                        "an empty unseen voice quote");
            }
            this.reply = this.reply.asUnseen(quotedUnseen);
            this.speechRange = ChatSpeechRange.fromCode(
                    buffer.readUnsignedByte());
            if (this.speechRange == null) {
                throw new LostTalesPacketCodec.DecodeException(
                        "an unknown speech range");
            }
            this.distanceStep = buffer.readUnsignedByte() - 1;
            if (!ChatSpeechRange.isStep(this.distanceStep)) {
                throw new LostTalesPacketCodec.DecodeException(
                        "an unknown size step");
            }
            LostTalesPacketCodec.requireFinished(buffer);
            validate(false);
        } catch (RuntimeException exception) {
            this.malformed = true;
            this.action = false;
            this.bodyJson = "";
            this.namedPlayers = Collections.emptyList();
            this.reactions = ChatReactionSummary.EMPTY;
            this.showcases = Collections.emptyList();
            this.factionId = "";
            this.partner = "";
            this.roles = 0;
            this.accountLine = false;
            this.identityCharacterId = null;
            this.ownCharacterId = null;
            this.partnerCharacterId = null;
            this.scopeValue = "";
            this.pageId = "";
            this.mentionedRoles = Collections.emptyList();
            this.notInWorld = false;
            this.typed = "";
            this.unseen = false;
            this.speechRange = ChatSpeechRange.TALK;
            this.distanceStep = ChatSpeechRange.USUAL_STEP;
            this.messageId = ChatMessageIds.NONE;
            this.reply = ChatReplyReference.NONE;
            this.partnerIdentity = "";
            this.echoNonce = 0L;
            LostTalesPacketCodec.discardRemaining(buffer);
        }
    }

    private static ChatShowcase readShowcase(ByteBuf buffer) {
        int tokenIndex = buffer.readUnsignedByte();
        ChatShareKind kind = ChatShareKind.fromCode(buffer.readUnsignedByte());
        if (kind == ChatShareKind.ITEM) {
            return ChatShowcase.item(tokenIndex,
                    LostTalesPacketCodec.readBytes(
                            buffer, ChatShowcase.MAX_STACK_BYTES));
        }
        if (kind == ChatShareKind.MARKER) {
            String id = LostTalesPacketCodec.readUtf8String(
                    buffer, ChatShowcase.MAX_MARKER_ID_BYTES);
            String name = LostTalesPacketCodec.readUtf8String(
                    buffer, ChatShowcase.MAX_MARKER_NAME_BYTES);
            String namedAfter = LostTalesPacketCodec.readUtf8String(
                    buffer, ChatShowcase.MAX_MARKER_NAMED_AFTER_BYTES);
            String icon = LostTalesPacketCodec.readUtf8String(
                    buffer, ChatShowcase.MAX_MARKER_STYLE_BYTES);
            String color = LostTalesPacketCodec.readUtf8String(
                    buffer, ChatShowcase.MAX_MARKER_STYLE_BYTES);
            int dimension = buffer.readInt();
            double x = buffer.readDouble();
            double z = buffer.readDouble();
            return ChatShowcase.marker(tokenIndex, id, name, namedAfter, icon,
                    color, dimension, x, z);
        }
        if (kind == ChatShareKind.QUEST) {
            String reference = LostTalesPacketCodec.readUtf8String(buffer,
                    ChatShowcase.MAX_QUEST_REFERENCE_BYTES);
            ChatQuestCard card = readQuestCard(buffer);
            return ChatShowcase.quest(tokenIndex, reference, card,
                    readStrictBoolean(buffer));
        }
        throw new LostTalesPacketCodec.DecodeException("unknown showcase kind");
    }

    static ChatQuestCard readQuestCard(ByteBuf buffer) {
        ChatQuestCard.Source source = ChatQuestCard.Source.fromCode(
                readUnsignedByte(buffer));
        if (source == null) {
            throw new LostTalesPacketCodec.DecodeException(
                    "unknown quest card source");
        }
        String title = LostTalesPacketCodec.readUtf8String(buffer,
                ChatQuestCard.MAX_TITLE_BYTES);
        String category = LostTalesPacketCodec.readUtf8String(buffer,
                ChatQuestCard.MAX_CATEGORY_BYTES);
        int objectiveCount = readUnsignedByte(buffer);
        if (objectiveCount > ChatQuestCard.MAX_OBJECTIVES) {
            throw new LostTalesPacketCodec.DecodeException(
                    "too many quest card objectives");
        }
        List<ChatQuestCard.Objective> objectives =
                new ArrayList<ChatQuestCard.Objective>(objectiveCount);
        for (int index = 0; index < objectiveCount; index++) {
            String id = LostTalesPacketCodec.readUtf8String(buffer,
                    ChatQuestCard.MAX_OBJECTIVE_ID_BYTES);
            String type = LostTalesPacketCodec.readUtf8String(buffer,
                    ChatQuestCard.MAX_OBJECTIVE_TYPE_BYTES);
            int targetCount = readUnsignedByte(buffer);
            if (targetCount > ChatQuestCard.TARGET_PARAMS.size()) {
                throw new LostTalesPacketCodec.DecodeException(
                        "too many quest card targets");
            }
            Map<String, String> targets = new LinkedHashMap<String, String>();
            for (int target = 0; target < targetCount; target++) {
                String param = LostTalesPacketCodec.readUtf8String(buffer,
                        ChatQuestCard.MAX_REWARD_KEY_BYTES);
                String value = LostTalesPacketCodec.readUtf8String(buffer,
                        ChatQuestCard.MAX_TARGET_BYTES);
                if (targets.containsKey(param)) {
                    throw new LostTalesPacketCodec.DecodeException(
                            "repeated quest card target");
                }
                targets.put(param, value);
            }
            int count = readInt(buffer);
            int progress = readInt(buffer);
            boolean optional = readStrictBoolean(buffer);
            String text = LostTalesPacketCodec.readUtf8String(buffer,
                    ChatQuestCard.MAX_OBJECTIVE_TEXT_BYTES);
            objectives.add(new ChatQuestCard.Objective(id, type, targets,
                    count, progress, optional, text));
        }
        int rewardCount = readUnsignedByte(buffer);
        if (rewardCount > ChatQuestCard.MAX_REWARDS) {
            throw new LostTalesPacketCodec.DecodeException(
                    "too many quest card rewards");
        }
        Map<String, String> rewards = new LinkedHashMap<String, String>();
        for (int index = 0; index < rewardCount; index++) {
            String key = LostTalesPacketCodec.readUtf8String(buffer,
                    ChatQuestCard.MAX_REWARD_KEY_BYTES);
            String value = LostTalesPacketCodec.readUtf8String(buffer,
                    ChatQuestCard.MAX_REWARD_VALUE_BYTES);
            if (key.length() == 0 || rewards.containsKey(key)) {
                throw new LostTalesPacketCodec.DecodeException(
                        "invalid quest card reward");
            }
            rewards.put(key, value);
        }
        return new ChatQuestCard(source, title, category, objectives, rewards);
    }

    static void writeQuestCard(ByteBuf buffer, ChatQuestCard card) {
        buffer.writeByte(card.getSource().getCode());
        LostTalesPacketCodec.writeUtf8String(buffer, card.getTitle(),
                ChatQuestCard.MAX_TITLE_BYTES);
        LostTalesPacketCodec.writeUtf8String(buffer, card.getCategory(),
                ChatQuestCard.MAX_CATEGORY_BYTES);
        buffer.writeByte(card.getObjectives().size());
        for (ChatQuestCard.Objective objective : card.getObjectives()) {
            LostTalesPacketCodec.writeUtf8String(buffer, objective.getId(),
                    ChatQuestCard.MAX_OBJECTIVE_ID_BYTES);
            LostTalesPacketCodec.writeUtf8String(buffer, objective.getType(),
                    ChatQuestCard.MAX_OBJECTIVE_TYPE_BYTES);
            buffer.writeByte(objective.getTargets().size());
            for (Map.Entry<String, String> target
                    : objective.getTargets().entrySet()) {
                LostTalesPacketCodec.writeUtf8String(buffer, target.getKey(),
                        ChatQuestCard.MAX_REWARD_KEY_BYTES);
                LostTalesPacketCodec.writeUtf8String(buffer, target.getValue(),
                        ChatQuestCard.MAX_TARGET_BYTES);
            }
            buffer.writeInt(objective.getCount());
            buffer.writeInt(objective.getProgress());
            buffer.writeBoolean(objective.isOptional());
            LostTalesPacketCodec.writeUtf8String(buffer, objective.getText(),
                    ChatQuestCard.MAX_OBJECTIVE_TEXT_BYTES);
        }
        buffer.writeByte(card.getRewards().size());
        for (Map.Entry<String, String> entry : card.getRewards().entrySet()) {
            LostTalesPacketCodec.writeUtf8String(buffer, entry.getKey(),
                    ChatQuestCard.MAX_REWARD_KEY_BYTES);
            LostTalesPacketCodec.writeUtf8String(buffer, entry.getValue(),
                    ChatQuestCard.MAX_REWARD_VALUE_BYTES);
        }
    }

    private static int readUnsignedByte(ByteBuf buffer) {
        if (buffer == null || !buffer.isReadable()) {
            throw new LostTalesPacketCodec.DecodeException("truncated packet");
        }
        return buffer.readUnsignedByte();
    }

    private static int readInt(ByteBuf buffer) {
        if (buffer == null || buffer.readableBytes() < 4) {
            throw new LostTalesPacketCodec.DecodeException("truncated packet");
        }
        return buffer.readInt();
    }

    private static boolean readStrictBoolean(ByteBuf buffer) {
        int value = readUnsignedByte(buffer);
        if (value > 1) {
            throw new LostTalesPacketCodec.DecodeException("invalid boolean");
        }
        return value == 1;
    }

    @Override
    public void toBytes(ByteBuf buffer) {
        validate();
        LostTalesPacketCodec.writeUtf8String(
                buffer, this.channelId, MAX_CHANNEL_BYTES);
        buffer.writeLong(this.senderId.getMostSignificantBits());
        buffer.writeLong(this.senderId.getLeastSignificantBits());
        LostTalesPacketCodec.writeUtf8String(
                buffer, this.identityName, MAX_IDENTITY_BYTES);
        LostTalesPacketCodec.writeUtf8String(
                buffer, this.accountName, MAX_ACCOUNT_NAME_BYTES);
        LostTalesPacketCodec.writeUtf8String(
                buffer, this.title, MAX_TITLE_BYTES);
        buffer.writeInt(this.titleColor);
        buffer.writeInt(this.nameColor);
        LostTalesPacketCodec.writeUtf8String(
                buffer, this.message, ChatMessageValidator.MAX_UTF8_BYTES);
        buffer.writeBoolean(this.action);
        buffer.writeLong(this.timestampMillis);
        LostTalesPacketCodec.writeUtf8String(
                buffer, this.skinId, MAX_SKIN_ID_BYTES);
        buffer.writeByte(this.showcases.size());
        for (ChatShowcase showcase : this.showcases) {
            buffer.writeByte(showcase.getTokenIndex());
            buffer.writeByte(showcase.getKind().getCode());
            if (showcase.getKind() == ChatShareKind.ITEM) {
                LostTalesPacketCodec.writeBytes(buffer,
                        showcase.getStackData(),
                        ChatShowcase.MAX_STACK_BYTES);
            } else if (showcase.getKind() == ChatShareKind.MARKER) {
                LostTalesPacketCodec.writeUtf8String(buffer,
                        showcase.getMarkerId(),
                        ChatShowcase.MAX_MARKER_ID_BYTES);
                LostTalesPacketCodec.writeUtf8String(buffer,
                        showcase.getMarkerName(),
                        ChatShowcase.MAX_MARKER_NAME_BYTES);
                LostTalesPacketCodec.writeUtf8String(buffer,
                        showcase.getMarkerNamedAfter(),
                        ChatShowcase.MAX_MARKER_NAMED_AFTER_BYTES);
                LostTalesPacketCodec.writeUtf8String(buffer,
                        showcase.getMarkerIcon(),
                        ChatShowcase.MAX_MARKER_STYLE_BYTES);
                LostTalesPacketCodec.writeUtf8String(buffer,
                        showcase.getMarkerColor(),
                        ChatShowcase.MAX_MARKER_STYLE_BYTES);
                buffer.writeInt(showcase.getMarkerDimension());
                buffer.writeDouble(showcase.getMarkerX());
                buffer.writeDouble(showcase.getMarkerZ());
            } else {
                LostTalesPacketCodec.writeUtf8String(buffer,
                        showcase.getQuestReference(),
                        ChatShowcase.MAX_QUEST_REFERENCE_BYTES);
                writeQuestCard(buffer, showcase.getQuestCard());
                buffer.writeBoolean(showcase.isQuestJoinable());
            }
        }
        LostTalesPacketCodec.writeUtf8String(
                buffer, this.factionId, MAX_FACTION_ID_BYTES);
        LostTalesPacketCodec.writeUtf8String(
                buffer, this.partner, MAX_IDENTITY_BYTES);
        buffer.writeBoolean(this.accountLine);
        buffer.writeLong(this.messageId);
        buffer.writeLong(this.reply.getMessageId());
        LostTalesPacketCodec.writeUtf8String(buffer, this.partnerIdentity,
                MAX_IDENTITY_BYTES);
        buffer.writeLong(this.echoNonce);
        if (this.reply.isAnchored()) {
            LostTalesPacketCodec.writeUtf8String(buffer,
                    this.reply.getAuthor(),
                    ChatReplyReference.MAX_AUTHOR_BYTES);
            LostTalesPacketCodec.writeUtf8String(buffer,
                    this.reply.getExcerpt(),
                    ChatReplyReference.MAX_EXCERPT_BYTES);
        }
        buffer.writeInt(this.roles);
        writeOptionalUuid(buffer, this.identityCharacterId);
        writeOptionalUuid(buffer, this.ownCharacterId);
        writeOptionalUuid(buffer, this.partnerCharacterId);
        LostTalesPacketCodec.writeUtf8String(buffer, this.scopeValue,
                MAX_SCOPE_VALUE_BYTES);
        boolean anchored = this.reply.isAnchored();
        if (anchored) {
            buffer.writeInt(this.reply.getAuthorColor());
        } else {
            buffer.writeBoolean(this.reply.exists());
        }
        writeOptionalUuid(buffer, anchored ? this.reply.getSenderId() : null);
        buffer.writeBoolean(anchored && this.reply.isAccountLine());
        LostTalesPacketCodec.writeUtf8String(buffer,
                anchored ? this.reply.getSkinId() : "",
                ChatReplyReference.MAX_SKIN_ID_BYTES);
        buffer.writeBoolean(anchored && this.reply.isAction());
        LostTalesPacketCodec.writeUtf8String(buffer,
                this.reply.getForwardedFrom(),
                ChatReplyReference.MAX_LINK_BYTES);
        LostTalesPacketCodec.writeUtf8String(buffer, this.bodyJson,
                MAX_BODY_BYTES);
        LostTalesChatNamedPlayerCodec.write(buffer, this.namedPlayers);
        LostTalesChatReactionCodec.write(buffer, this.reactions);
        LostTalesPacketCodec.writeUtf8String(buffer, this.pageId, MAX_PAGE_ID_BYTES);
        LostTalesChatRoleMentionCodec.write(buffer, this.mentionedRoles);
        buffer.writeBoolean(this.notInWorld);
        LostTalesPacketCodec.writeUtf8String(buffer, this.typed,
                ChatTypedText.MAX_UTF8_BYTES);
        buffer.writeBoolean(this.unseen);
        buffer.writeBoolean(this.reply.isAnchored() && this.reply.isUnseen());
        buffer.writeByte(this.speechRange.code());
        buffer.writeByte(this.distanceStep + 1);
    }

    private static void writeOptionalUuid(ByteBuf buffer, UUID value) {
        buffer.writeBoolean(value != null);
        buffer.writeLong(value == null ? 0L : value.getMostSignificantBits());
        buffer.writeLong(value == null ? 0L : value.getLeastSignificantBits());
    }

    private static UUID readOptionalUuid(ByteBuf buffer) {
        boolean present = buffer.readBoolean();
        long most = buffer.readLong();
        long least = buffer.readLong();
        return present ? new UUID(most, least) : null;
    }

    // Asked before handing a kept line to the encoder, since an exception there ends the
    // connection.
    public boolean isWellFormed() {
        try {
            validate();
            return true;
        } catch (RuntimeException malformed) {
            return false;
        }
    }

    private void validate() {
        validate(true);
    }

    // A client can decode a line before the server's channels and roles reach it, so it only checks
    // the shape.
    private void validate(boolean known) {
        if ((known ? ChatChannel.fromId(this.channelId) == null
                        : this.channelId.trim().length() == 0)
                || this.senderId == null
                || this.identityName.length() == 0
                || !LostTalesPacketCodec.isUtf8WithinLimit(
                        this.identityName, MAX_IDENTITY_BYTES)
                || this.accountName.length() == 0
                || !LostTalesPacketCodec.isUtf8WithinLimit(
                        this.accountName, MAX_ACCOUNT_NAME_BYTES)
                || !LostTalesPacketCodec.isUtf8WithinLimit(
                        this.title, MAX_TITLE_BYTES)
                || !ChatMessageValidator.isValid(this.message)
                || !LostTalesPacketCodec.isUtf8WithinLimit(
                        this.skinId, MAX_SKIN_ID_BYTES)
                || !LostTalesPacketCodec.isUtf8WithinLimit(
                        this.factionId, MAX_FACTION_ID_BYTES)
                || !LostTalesPacketCodec.isUtf8WithinLimit(
                        this.partner, MAX_IDENTITY_BYTES)
                || !LostTalesPacketCodec.isUtf8WithinLimit(
                        this.reply.getSkinId(),
                        ChatReplyReference.MAX_SKIN_ID_BYTES)
                || !LostTalesPacketCodec.isUtf8WithinLimit(
                        this.reply.getForwardedFrom(),
                        ChatReplyReference.MAX_LINK_BYTES)
                || !LostTalesPacketCodec.isUtf8WithinLimit(
                        this.bodyJson, MAX_BODY_BYTES)
                || (this.bodyJson.length() > 0
                        && !mayCarryBody(this.senderId))
                || (this.action && isSystemSender(this.senderId))
                || (ChatNarrator.SENDER_ID.equals(this.senderId)
                        && (!isNarrator() || this.accountLine
                                || this.identityCharacterId != null))
                || (ChatUnseenVoice.SENDER_ID.equals(this.senderId)
                        != ChatUnseenVoice.isUnseenSkin(this.skinId))
                || (ChatUnseenVoice.SENDER_ID.equals(this.senderId)
                        && (this.accountLine
                                || this.identityCharacterId != null))
                || !LostTalesPacketCodec.isUtf8WithinLimit(this.pageId,
                        MAX_PAGE_ID_BYTES)
                || !ChatConsoleEvent.isContext(this.pageId)
                || (this.pageId.length() > 0 && !isSystemSender(this.senderId))
                || this.namedPlayers.size() > ChatNamedPlayer.MAX_PER_LINE
                || !LostTalesChatRoleMentionCodec.isValid(this.mentionedRoles)
                || !ChatTypedText.isValid(this.typed)
                || (this.notInWorld && (this.accountLine
                        || this.identityCharacterId == null))
                || (ChatChannel.fromId(this.channelId) == ChatChannel.WHISPER
                        && this.partner.length() == 0)
                || this.timestampMillis <= 0L
                || this.speechRange == null
                || !ChatSpeechRange.isStep(this.distanceStep)
                || (known && !ChatSpeechRange.appliesTo(ChatChannel.fromId(
                        this.channelId)) && (this.speechRange != ChatSpeechRange.TALK
                                || this.distanceStep != ChatSpeechRange.USUAL_STEP))
                || (known && !ChatAccountRole.isValidMask(this.roles))
                || this.showcases.size() > ChatShareTokenParser.MAX_TOKENS
                || ChatShowcase.serializedBytes(this.showcases)
                        > ChatShowcase.MAX_TOTAL_BYTES) {
            throw new IllegalArgumentException("invalid chat message");
        }
        // Each token index may carry one showcase of the token's own kind, and every index must
        // point at a token the message contains.
        List<ChatShareTokenParser.Token> tokens =
                ChatShareTokenParser.parse(this.message);
        boolean[] used = new boolean[ChatShareTokenParser.MAX_TOKENS];
        for (ChatShowcase showcase : this.showcases) {
            if (showcase == null || showcase.getTokenIndex() >= tokens.size()
                    || used[showcase.getTokenIndex()]
                    || tokens.get(showcase.getTokenIndex()).kind
                            != showcase.getKind()) {
                throw new IllegalArgumentException(
                        "invalid chat showcase index");
            }
            used[showcase.getTokenIndex()] = true;
        }
    }

    public LostTalesChatMessagePacket withMessage(String message) {
        LostTalesChatMessagePacket copy = rebuild(message, this.partner,
                this.partnerIdentity, this.reply, this.echoNonce);
        copy.bodyJson = "";
        copy.typed = "";
        return copy;
    }

    public LostTalesChatMessagePacket withReply(ChatReplyReference reply) {
        return rebuild(this.message, this.partner, this.partnerIdentity, reply,
                this.echoNonce);
    }

    public LostTalesChatMessagePacket withPartner(String partner,
                                                  String partnerIdentity) {
        return rebuild(this.message, partner, partnerIdentity, this.reply,
                this.echoNonce);
    }

    public LostTalesChatMessagePacket withConversation(UUID ownCharacterId,
                                                       UUID partnerCharacterId) {
        return rebuild(this.message, this.partner, this.partnerIdentity, this.reply,
                this.echoNonce, ownCharacterId, partnerCharacterId);
    }

    private LostTalesChatMessagePacket rebuild(String message, String partner,
                                               String partnerIdentity,
                                               ChatReplyReference reply,
                                               long echoNonce) {
        return rebuild(message, partner, partnerIdentity, reply, echoNonce,
                this.ownCharacterId, this.partnerCharacterId);
    }

    private LostTalesChatMessagePacket rebuild(String message, String partner,
                                               String partnerIdentity,
                                               ChatReplyReference reply,
                                               long echoNonce, UUID ownCharacterId,
                                               UUID partnerCharacterId) {
        return carrying(new LostTalesChatMessagePacket(getChannel(), this.senderId,
                this.identityName, this.accountName, this.title,
                this.titleColor, this.nameColor, message,
                this.timestampMillis, this.skinId, this.showcases,
                this.factionId, partner, this.roles,
                this.accountLine, this.messageId, reply,
                partnerIdentity, echoNonce, this.identityCharacterId,
                ownCharacterId, partnerCharacterId, this.scopeValue));
    }

    private LostTalesChatMessagePacket carrying(LostTalesChatMessagePacket copy) {
        copy.action = this.action;
        copy.bodyJson = this.bodyJson;
        copy.namedPlayers = this.namedPlayers;
        copy.reactions = this.reactions;
        copy.pageId = this.pageId;
        copy.mentionedRoles = this.mentionedRoles;
        copy.notInWorld = this.notInWorld
                && !copy.accountLine && copy.identityCharacterId != null;
        copy.typed = this.typed;
        copy.unseen = this.unseen;
        copy.speechRange = this.speechRange;
        copy.distanceStep = this.distanceStep;
        return copy;
    }

    public LostTalesChatMessagePacket withAction(boolean action) {
        LostTalesChatMessagePacket copy = withNameColor(this.nameColor);
        copy.action = action && !isSystemSender(this.senderId);
        return copy;
    }

    public boolean isAction() { return this.action; }

    public LostTalesChatMessagePacket withPageId(String pageId) {
        LostTalesChatMessagePacket copy = withNameColor(this.nameColor);
        String id = pageId == null ? "" : pageId.trim();
        copy.pageId = isSystemSender(this.senderId)
                && ChatConsoleEvent.isContext(id)
                && LostTalesPacketCodec.isUtf8WithinLimit(id, MAX_PAGE_ID_BYTES)
                ? id : "";
        return copy;
    }

    public String getPageId() { return this.pageId; }

    public LostTalesChatMessagePacket withMentionedRoles(List<String> roleIds) {
        LostTalesChatMessagePacket copy = withNameColor(this.nameColor);
        List<String> ids = new ArrayList<String>();
        if (!isSystemSender(this.senderId) && !isDiscordSender(this.senderId)) {
            for (int index = 0; roleIds != null && index < roleIds.size()
                    && ids.size() < ChatAccountRole.MAX_MENTIONS_PER_LINE; index++) {
                String id = roleIds.get(index);
                if (ChatAccountRole.isWellFormedId(id) && !ids.contains(id)) {
                    ids.add(id);
                }
            }
        }
        copy.mentionedRoles = ids.isEmpty() ? Collections.<String>emptyList()
                : Collections.unmodifiableList(ids);
        return copy;
    }

    public List<String> getMentionedRoles() { return this.mentionedRoles; }

    public LostTalesChatMessagePacket withNotInWorld(boolean away) {
        LostTalesChatMessagePacket copy = withNameColor(this.nameColor);
        copy.notInWorld = away && !copy.accountLine
                && copy.identityCharacterId != null;
        return copy;
    }

    public boolean isNotInWorld() { return this.notInWorld; }

    public LostTalesChatMessagePacket withUnseen(boolean unseen) {
        LostTalesChatMessagePacket copy = withNameColor(this.nameColor);
        copy.unseen = unseen && !isSystemSender(this.senderId)
                && !isDiscordSender(this.senderId) && !isNarrator();
        return copy;
    }

    public boolean isUnseen() { return this.unseen; }

    public LostTalesChatMessagePacket withSpeechRange(ChatSpeechRange range) {
        LostTalesChatMessagePacket copy = withNameColor(this.nameColor);
        copy.speechRange = ChatSpeechRange.forChannel(getChannel(), range);
        if (!ChatSpeechRange.appliesTo(getChannel())) {
            copy.distanceStep = ChatSpeechRange.USUAL_STEP;
        }
        return copy;
    }

    public ChatSpeechRange getSpeechRange() { return this.speechRange; }

    public LostTalesChatMessagePacket withDistanceStep(int step) {
        LostTalesChatMessagePacket copy = withNameColor(this.nameColor);
        copy.distanceStep = ChatSpeechRange.appliesTo(getChannel())
                && ChatSpeechRange.isStep(step) ? step
                : ChatSpeechRange.USUAL_STEP;
        return copy;
    }

    public int getDistanceStep() { return this.distanceStep; }

    public boolean isUnseenVoice() {
        return ChatUnseenVoice.SENDER_ID.equals(this.senderId);
    }

    public LostTalesChatMessagePacket unseenForOthers() {
        if (!this.unseen || isUnseenVoice()) {
            return this;
        }
        return carrying(new LostTalesChatMessagePacket(getChannel(),
                ChatUnseenVoice.SENDER_ID, ChatUnseenVoice.NAME,
                ChatUnseenVoice.NAME, "", this.titleColor,
                ChatUnseenVoice.color(), this.message, this.timestampMillis,
                ChatUnseenVoice.SKIN_ID, this.showcases, "", this.partner, 0,
                false, this.messageId, this.reply, this.partnerIdentity,
                this.echoNonce, null, this.ownCharacterId,
                this.partnerCharacterId, this.scopeValue));
    }

    public LostTalesChatMessagePacket withTyped(String typed) {
        LostTalesChatMessagePacket copy = withNameColor(this.nameColor);
        copy.typed = ChatTypedText.kept(typed, this.message);
        return copy;
    }

    public String getTyped() { return this.typed; }

    public LostTalesChatMessagePacket withReactions(ChatReactionSummary reactions) {
        LostTalesChatMessagePacket copy = withNameColor(this.nameColor);
        copy.reactions = reactions == null ? ChatReactionSummary.EMPTY
                : reactions;
        return copy;
    }

    public ChatReactionSummary getReactions() { return this.reactions; }

    public LostTalesChatMessagePacket withServerBody(
            String componentJson, List<ChatNamedPlayer> named) {
        LostTalesChatMessagePacket copy = carrying(withNameColor(
                this.nameColor));
        String body = componentJson == null ? "" : componentJson;
        copy.bodyJson = mayCarryBody(this.senderId)
                && LostTalesPacketCodec.isUtf8WithinLimit(body,
                        MAX_BODY_BYTES) ? body : "";
        List<ChatNamedPlayer> players = new ArrayList<ChatNamedPlayer>();
        for (int index = 0; named != null && index < named.size()
                && players.size() < ChatNamedPlayer.MAX_PER_LINE; index++) {
            ChatNamedPlayer player = named.get(index);
            if (player != null && player.isValid()
                    && LostTalesPacketCodec.isUtf8WithinLimit(
                            player.getAccount(),
                            ChatNamedPlayer.MAX_ACCOUNT_BYTES)
                    && LostTalesPacketCodec.isUtf8WithinLimit(
                            player.getIdentityName(),
                            ChatNamedPlayer.MAX_IDENTITY_BYTES)
                    && LostTalesPacketCodec.isUtf8WithinLimit(
                            player.getSkinId(),
                            ChatNamedPlayer.MAX_SKIN_ID_BYTES)) {
                players.add(player);
            }
        }
        copy.namedPlayers = players.isEmpty()
                ? Collections.<ChatNamedPlayer>emptyList()
                : Collections.unmodifiableList(players);
        return copy;
    }

    public LostTalesChatMessagePacket withNamedPlayers(
            List<ChatNamedPlayer> named) {
        return withServerBody(this.bodyJson, named);
    }

    public String getBodyJson() { return this.bodyJson; }

    public List<ChatNamedPlayer> getNamedPlayers() { return this.namedPlayers; }

    public LostTalesChatMessagePacket withScope(String scopeValue) {
        return carrying(new LostTalesChatMessagePacket(getChannel(), this.senderId,
                this.identityName, this.accountName, this.title,
                this.titleColor, this.nameColor, this.message,
                this.timestampMillis, this.skinId, this.showcases,
                this.factionId, this.partner, this.roles,
                this.accountLine, this.messageId, this.reply,
                this.partnerIdentity, this.echoNonce, this.identityCharacterId,
                this.ownCharacterId, this.partnerCharacterId, scopeValue));
    }

    public LostTalesChatMessagePacket withNameColor(int color) {
        return carrying(new LostTalesChatMessagePacket(getChannel(), this.senderId,
                this.identityName, this.accountName, this.title,
                this.titleColor, color, this.message,
                this.timestampMillis, this.skinId, this.showcases,
                this.factionId, this.partner, this.roles,
                this.accountLine, this.messageId, this.reply,
                this.partnerIdentity, this.echoNonce, this.identityCharacterId,
                this.ownCharacterId, this.partnerCharacterId, this.scopeValue));
    }

    public String getScopeValue() { return this.scopeValue; }

    public boolean isNarrator() { return ChatNarrator.isNarratorSkin(this.skinId); }

    public LostTalesChatMessagePacket narratedForOthers() {
        if (!isNarrator() || ChatNarrator.SENDER_ID.equals(this.senderId)) {
            return this;
        }
        return carrying(new LostTalesChatMessagePacket(getChannel(),
                ChatNarrator.SENDER_ID, ChatNarrator.NAME, ChatNarrator.NAME,
                "", this.titleColor, this.nameColor, this.message,
                this.timestampMillis, this.skinId, this.showcases,
                "", this.partner, 0, false, this.messageId,
                this.reply, this.partnerIdentity, this.echoNonce, null,
                this.ownCharacterId, this.partnerCharacterId, this.scopeValue));
    }

    private static boolean scopedChannel(ChatChannel channel) {
        return channel != null && channel.isScoped();
    }

    public ChatChannel getChannel() {
        return ChatChannel.fromId(this.channelId);
    }
    public UUID getSenderId() { return this.senderId; }
    public String getIdentityName() { return this.identityName; }
    public String getAccountName() { return this.accountName; }
    public String getTitle() { return this.title; }
    public int getTitleColor() { return this.titleColor & 0xFFFFFF; }
    public int getNameColor() { return this.nameColor & 0xFFFFFF; }
    public String getMessage() { return this.message; }
    public long getTimestampMillis() { return this.timestampMillis; }
    public String getSkinId() { return this.skinId; }
    public String getFactionId() { return this.factionId; }
    public String getPartner() { return this.partner; }
    public String getPartnerIdentity() { return this.partnerIdentity; }
    public long getEchoNonce() { return this.echoNonce; }

    // What everyone but the sender gets, since the private name means nothing to them.
    public LostTalesChatMessagePacket withoutEcho() {
        if (this.echoNonce == 0L && this.typed.length() == 0) {
            return this;
        }
        LostTalesChatMessagePacket copy = rebuild(this.message, this.partner,
                this.partnerIdentity, this.reply, 0L);
        copy.typed = "";
        return copy;
    }
    public UUID getIdentityCharacterId() { return this.identityCharacterId; }
    public UUID getOwnCharacterId() { return this.ownCharacterId; }
    public UUID getPartnerCharacterId() { return this.partnerCharacterId; }
    public int getRoles() { return this.roles; }
    public boolean isAccountLine() { return this.accountLine; }
    public long getMessageId() { return this.messageId; }
    public ChatReplyReference getReply() { return this.reply; }
    public List<ChatShowcase> getShowcases() { return this.showcases; }
    public boolean isMalformed() { return this.malformed; }

    public static final class Handler implements IMessageHandler<
            LostTalesChatMessagePacket, IMessage> {
        @Override
        public IMessage onMessage(final LostTalesChatMessagePacket message,
                                  MessageContext context) {
            if (message == null || message.isMalformed()) {
                return null;
            }
            LostTalesMod.proxy.scheduleClientTask(new Runnable() {
                @Override
                public void run() {
                    LostTalesMod.proxy.handleChatMessage(message);
                }
            });
            return null;
        }
    }
}
