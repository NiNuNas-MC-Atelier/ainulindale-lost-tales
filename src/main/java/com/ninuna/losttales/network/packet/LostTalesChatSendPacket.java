package com.ninuna.losttales.network.packet;

import com.ninuna.losttales.chat.ChatAction;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatFellowship;
import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.chat.ChatReplyReference;
import com.ninuna.losttales.chat.ChatMessageValidator;
import com.ninuna.losttales.chat.ChatSpeechRange;
import com.ninuna.losttales.chat.ChatTypedText;
import com.ninuna.losttales.chat.server.LostTalesChatService;
import com.ninuna.losttales.chat.share.ChatShareKind;
import com.ninuna.losttales.chat.share.ChatShareReference;
import com.ninuna.losttales.chat.share.ChatShareTokenParser;
import com.ninuna.losttales.network.server.LostTalesRequestRateLimiter;
import com.ninuna.losttales.network.server.LostTalesServerPacketDispatcher;
import com.ninuna.losttales.network.server.LostTalesServerTaskQueue;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;

public final class LostTalesChatSendPacket implements IMessage {
    public static final int IDENTITY_DEFAULT = 0;
    public static final int IDENTITY_ACCOUNT = 1;
    public static final int IDENTITY_CHARACTER = 2;

    private static final int MAX_PACKET_BYTES = 817
            + ChatMessageValidator.MAX_UTF8_BYTES
            + 5 + ChatTypedText.MAX_UTF8_BYTES
            + ChatShareTokenParser.MAX_TOKENS
            * (ChatShareReference.MAX_MARKER_ID_BYTES + 8);
    private static final int MAX_CHANNEL_BYTES = 16;
    private static final int MAX_TARGET_BYTES = 128;
    private static final int MAX_IDENTITY_BYTES = 256;

    private String channelId = "";
    private String message = "";
    private boolean action;
    private List<ChatShareReference> references = Collections.emptyList();
    private String target = "";
    private String targetIdentity = "";
    private UUID targetCharacterId;
    private long echoNonce;
    private int identityKind = IDENTITY_DEFAULT;
    private UUID identityCharacterId;
    private boolean narrating;
    // The server checks the message is still in reach and the sender was a recipient, otherwise it
    // drops the reference.
    private long replyToMessageId = ChatMessageIds.NONE;
    private boolean quotesUnkept;
    private long forwardOf = ChatMessageIds.NONE;
    private String typed = "";
    private ChatSpeechRange range = ChatSpeechRange.TALK;
    private boolean malformed;

    public LostTalesChatSendPacket() {}

    public static LostTalesChatSendPacket forward(ChatChannel channel,
                                                  String target,
                                                  int identityKind,
                                                  UUID identityCharacterId,
                                                  String targetIdentity,
                                                  UUID targetCharacterId,
                                                  long forwardOf) {
        LostTalesChatSendPacket packet = new LostTalesChatSendPacket();
        packet.channelId = channel == null ? "" : channel.getId();
        packet.target = target == null ? "" : target.trim();
        packet.identityKind = identityKind;
        packet.identityCharacterId = identityCharacterId;
        packet.targetIdentity = targetIdentity == null ? ""
                : targetIdentity.trim();
        packet.targetCharacterId = targetCharacterId;
        packet.forwardOf = forwardOf;
        packet.validate();
        return packet;
    }

    public LostTalesChatSendPacket(ChatChannel channel, String message,
                                   List<ChatShareReference> references,
                                   String target, int identityKind,
                                   UUID identityCharacterId,
                                   long replyToMessageId,
                                   String targetIdentity, long echoNonce,
                                   UUID targetCharacterId,
                                   boolean quotesUnkept, boolean action) {
        this.action = action;
        this.quotesUnkept = quotesUnkept;
        this.targetCharacterId = targetCharacterId;
        this.echoNonce = echoNonce;
        this.targetIdentity = targetIdentity == null ? ""
                : targetIdentity.trim();
        this.replyToMessageId = replyToMessageId;
        this.target = target == null ? "" : target.trim();
        this.channelId = channel == null ? "" : channel.getId();
        this.message = message == null ? "" : message;
        this.references = references == null || references.isEmpty()
                ? Collections.<ChatShareReference>emptyList()
                : Collections.unmodifiableList(
                        new ArrayList<ChatShareReference>(references));
        this.identityKind = identityKind;
        this.identityCharacterId = identityCharacterId;
        validate();
    }

    @Override
    public void fromBytes(ByteBuf buffer) {
        this.malformed = false;
        try {
            if (buffer == null || buffer.readableBytes() > MAX_PACKET_BYTES) {
                throw new LostTalesPacketCodec.DecodeException(
                        "invalid chat request packet size");
            }
            this.channelId = LostTalesPacketCodec.readUtf8String(
                    buffer, MAX_CHANNEL_BYTES);
            this.message = LostTalesPacketCodec.readUtf8String(
                    buffer, ChatMessageValidator.MAX_UTF8_BYTES);
            this.action = buffer.readBoolean();
            int count = buffer.readUnsignedByte();
            if (count > ChatShareTokenParser.MAX_TOKENS) {
                throw new LostTalesPacketCodec.DecodeException(
                        "too many share references");
            }
            List<ChatShareReference> decoded =
                    new ArrayList<ChatShareReference>(count);
            for (int index = 0; index < count; index++) {
                ChatShareKind kind = ChatShareKind.fromCode(
                        buffer.readUnsignedByte());
                if (kind == ChatShareKind.ITEM) {
                    decoded.add(ChatShareReference.item(
                            buffer.readUnsignedByte()));
                } else if (kind == ChatShareKind.MARKER) {
                    decoded.add(ChatShareReference.marker(
                            LostTalesPacketCodec.readUtf8String(buffer,
                                    ChatShareReference.MAX_MARKER_ID_BYTES)));
                } else if (kind == ChatShareKind.QUEST) {
                    decoded.add(ChatShareReference.quest(
                            LostTalesPacketCodec.readUtf8String(buffer,
                                    ChatShareReference.MAX_QUEST_REFERENCE_BYTES)));
                } else {
                    throw new LostTalesPacketCodec.DecodeException(
                            "unknown share kind");
                }
            }
            this.references = Collections.unmodifiableList(decoded);
            this.target = LostTalesPacketCodec.readUtf8String(
                    buffer, MAX_TARGET_BYTES).trim();
            this.identityKind = buffer.readUnsignedByte();
            this.identityCharacterId =
                    this.identityKind == IDENTITY_CHARACTER
                            ? new UUID(buffer.readLong(), buffer.readLong())
                            : null;
            int voice = buffer.readUnsignedByte();
            if (voice > 1) {
                throw new LostTalesPacketCodec.DecodeException(
                        "invalid narrator flag");
            }
            this.narrating = voice == 1;
            this.replyToMessageId = buffer.readLong();
            this.targetIdentity = LostTalesPacketCodec.readUtf8String(
                    buffer, MAX_IDENTITY_BYTES).trim();
            this.echoNonce = buffer.readLong();
            boolean targeted = buffer.readBoolean();
            long most = buffer.readLong();
            long least = buffer.readLong();
            this.targetCharacterId = targeted ? new UUID(most, least) : null;
            this.quotesUnkept = buffer.readBoolean();
            this.forwardOf = buffer.readLong();
            this.typed = LostTalesPacketCodec.readUtf8String(buffer,
                    ChatTypedText.MAX_UTF8_BYTES);
            this.range = ChatSpeechRange.fromCode(buffer.readUnsignedByte());
            LostTalesPacketCodec.requireFinished(buffer);
            validate();
        } catch (RuntimeException exception) {
            this.malformed = true;
            this.range = ChatSpeechRange.TALK;
            this.action = false;
            this.quotesUnkept = false;
            this.targetCharacterId = null;
            this.target = "";
            this.references = Collections.emptyList();
            this.identityKind = IDENTITY_DEFAULT;
            this.identityCharacterId = null;
            this.narrating = false;
            this.replyToMessageId = ChatMessageIds.NONE;
            this.targetIdentity = "";
            this.echoNonce = 0L;
            this.forwardOf = ChatMessageIds.NONE;
            this.typed = "";
            LostTalesPacketCodec.discardRemaining(buffer);
        }
    }

    @Override
    public void toBytes(ByteBuf buffer) {
        validate();
        LostTalesPacketCodec.writeUtf8String(
                buffer, this.channelId, MAX_CHANNEL_BYTES);
        LostTalesPacketCodec.writeUtf8String(
                buffer, this.message, ChatMessageValidator.MAX_UTF8_BYTES);
        buffer.writeBoolean(this.action);
        buffer.writeByte(this.references.size());
        for (ChatShareReference reference : this.references) {
            buffer.writeByte(reference.getKind().getCode());
            if (reference.getKind() == ChatShareKind.ITEM) {
                buffer.writeByte(reference.getSlot());
            } else if (reference.getKind() == ChatShareKind.MARKER) {
                LostTalesPacketCodec.writeUtf8String(buffer,
                        reference.getMarkerId(),
                        ChatShareReference.MAX_MARKER_ID_BYTES);
            } else {
                LostTalesPacketCodec.writeUtf8String(buffer,
                        reference.getQuestReference(),
                        ChatShareReference.MAX_QUEST_REFERENCE_BYTES);
            }
        }
        LostTalesPacketCodec.writeUtf8String(buffer, this.target,
                MAX_TARGET_BYTES);
        buffer.writeByte(this.identityKind);
        if (this.identityKind == IDENTITY_CHARACTER) {
            buffer.writeLong(
                    this.identityCharacterId.getMostSignificantBits());
            buffer.writeLong(
                    this.identityCharacterId.getLeastSignificantBits());
        }
        buffer.writeBoolean(this.narrating);
        buffer.writeLong(this.replyToMessageId);
        LostTalesPacketCodec.writeUtf8String(buffer, this.targetIdentity,
                MAX_IDENTITY_BYTES);
        buffer.writeLong(this.echoNonce);
        buffer.writeBoolean(this.targetCharacterId != null);
        buffer.writeLong(this.targetCharacterId == null ? 0L
                : this.targetCharacterId.getMostSignificantBits());
        buffer.writeLong(this.targetCharacterId == null ? 0L
                : this.targetCharacterId.getLeastSignificantBits());
        buffer.writeBoolean(this.quotesUnkept);
        buffer.writeLong(this.forwardOf);
        LostTalesPacketCodec.writeUtf8String(buffer, this.typed,
                ChatTypedText.MAX_UTF8_BYTES);
        buffer.writeByte(this.range.code());
    }

    private void validate() {
        if (this.replyToMessageId != ChatMessageIds.NONE
                && !ChatMessageIds.isServerId(this.replyToMessageId)
                || (this.replyToMessageId != ChatMessageIds.NONE
                        && this.quotesUnkept)
                || this.identityKind < IDENTITY_DEFAULT
                || this.identityKind > IDENTITY_CHARACTER
                || (this.identityKind == IDENTITY_CHARACTER
                        && this.identityCharacterId == null)
                || (this.narrating && this.identityKind == IDENTITY_ACCOUNT)
                || ChatChannel.fromId(this.channelId) == null
                || !LostTalesPacketCodec.isUtf8WithinLimit(
                        this.target, MAX_TARGET_BYTES)
                || !LostTalesPacketCodec.isUtf8WithinLimit(
                        this.targetIdentity, MAX_IDENTITY_BYTES)
                || (this.targetIdentity.length() > 0
                        && ChatChannel.fromId(this.channelId)
                                != ChatChannel.WHISPER)
                || !ChatChannel.targetFits(ChatChannel.fromId(this.channelId),
                        this.target)
                || !LostTalesPacketCodec.isUtf8WithinLimit(
                        this.channelId, MAX_CHANNEL_BYTES)
                || !LostTalesPacketCodec.isUtf8WithinLimit(
                        this.message, ChatMessageValidator.MAX_UTF8_BYTES)
                || (this.forwardOf == ChatMessageIds.NONE
                        ? !ChatMessageValidator.isValid(this.message)
                        : !isBareForward())
                || (this.action && !ChatAction.isValid(this.message))
                || !ChatTypedText.isValid(this.typed)
                || (this.forwardOf != ChatMessageIds.NONE && this.typed.length() > 0)
                || this.range == null
                || (this.range != ChatSpeechRange.TALK && !ChatSpeechRange
                        .appliesTo(ChatChannel.fromId(this.channelId)))
                || this.references.size() > ChatShareTokenParser.MAX_TOKENS) {
            throw new IllegalArgumentException("invalid chat request");
        }
        for (ChatShareReference reference : this.references) {
            if (reference == null) {
                throw new IllegalArgumentException("invalid share reference");
            }
        }
    }

    // A forward carries nothing of its own, since the server builds the line.
    private boolean isBareForward() {
        return ChatMessageIds.isServerId(this.forwardOf)
                && this.message.length() == 0 && this.references.isEmpty()
                && this.replyToMessageId == ChatMessageIds.NONE
                && !this.quotesUnkept && this.echoNonce == 0L
                && !this.action && !this.narrating;
    }

    public LostTalesChatSendPacket typed(String typed) {
        this.typed = ChatTypedText.kept(typed, this.message);
        validate();
        return this;
    }

    public String getTyped() { return this.typed; }

    public LostTalesChatSendPacket range(ChatSpeechRange range) {
        this.range = range == null ? ChatSpeechRange.TALK : range;
        validate();
        return this;
    }

    public ChatSpeechRange getRange() { return this.range; }

    public LostTalesChatSendPacket narrating(boolean on) {
        this.narrating = on;
        validate();
        return this;
    }

    public ChatChannel getChannel() {
        return ChatChannel.fromId(this.channelId);
    }
    public String getMessage() { return this.message; }
    public boolean isAction() { return this.action; }
    public List<ChatShareReference> getReferences() { return this.references; }
    public String getTarget() { return this.target; }
    public UUID getFellowshipId() {
        return getChannel() == ChatChannel.FELLOWSHIP ? ChatFellowship.idOf(this.target) : null;
    }
    public String getTargetIdentity() { return this.targetIdentity; }
    public UUID getTargetCharacterId() { return this.targetCharacterId; }
    public long getEchoNonce() { return this.echoNonce; }
    public int getIdentityKind() { return this.identityKind; }
    public UUID getIdentityCharacterId() {
        return this.identityCharacterId;
    }
    public boolean isNarrating() { return this.narrating; }
    public long getReplyToMessageId() {
        return this.replyToMessageId;
    }
    public boolean quotesUnkept() { return this.quotesUnkept; }
    public long getForwardOf() { return this.forwardOf; }
    public boolean isMalformed() { return this.malformed; }

    public static final class Handler implements IMessageHandler<
            LostTalesChatSendPacket, IMessage> {
        @Override
        public IMessage onMessage(final LostTalesChatSendPacket message,
                                  MessageContext context) {
            EntityPlayerMP player =
                    LostTalesServerPacketDispatcher.getPlayer(context);
            if (player == null || message == null) {
                return null;
            }
            LostTalesServerPacketDispatcher.submit(
                    player,
                    LostTalesRequestRateLimiter.RequestType.CHAT_MESSAGE,
                    message.isMalformed(),
                    "LostTalesChatSendPacket",
                    new LostTalesServerTaskQueue.PlayerTask() {
                        @Override
                        public void run(EntityPlayerMP livePlayer) {
                            LostTalesChatService.send(livePlayer, message);
                        }
                    });
            return null;
        }
    }
}
