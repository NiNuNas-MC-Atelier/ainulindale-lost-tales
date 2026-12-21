package com.ninuna.losttales.network.packet;

import com.ninuna.losttales.LostTalesMod;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatUnseenVoice;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import java.util.UUID;

// Names the typist by account and character, so ignores and the dots over a head use the same ids
// as a line. Expires on the client if not refreshed, so a lost stop never leaves a ghost.
public final class LostTalesChatTypingSyncPacket implements IMessage {
    private static final int MAX_PACKET_BYTES = 560;
    private static final int MAX_CHANNEL_BYTES = 16;
    private static final int MAX_NAME_BYTES = 128;

    private String channelId = "";
    private String partner = "";
    private String identityName = "";
    private String scopeValue = "";
    private String recipientIdentity = "";
    private boolean typing;
    private boolean narrator;
    private UUID accountId;
    private UUID characterId;
    private boolean unseen;
    private boolean malformed;

    public LostTalesChatTypingSyncPacket() {}

    public LostTalesChatTypingSyncPacket(ChatChannel channel, String partner,
                                         String identityName, boolean narrator,
                                         boolean typing, String scopeValue,
                                         String recipientIdentity) {
        this.scopeValue = scopeValue == null ? "" : scopeValue;
        this.recipientIdentity = recipientIdentity == null ? "" : recipientIdentity;
        this.channelId = channel == null ? "" : channel.getId();
        this.partner = partner == null ? "" : partner.trim();
        this.identityName = identityName == null ? "" : identityName.trim();
        this.narrator = narrator;
        this.typing = typing;
        validate();
    }

    @Override
    public void fromBytes(ByteBuf buffer) {
        this.malformed = false;
        try {
            if (buffer == null || buffer.readableBytes() > MAX_PACKET_BYTES) {
                throw new LostTalesPacketCodec.DecodeException(
                        "invalid chat typing sync packet size");
            }
            this.channelId = LostTalesPacketCodec.readUtf8String(
                    buffer, MAX_CHANNEL_BYTES);
            this.partner = LostTalesPacketCodec.readUtf8String(
                    buffer, MAX_NAME_BYTES).trim();
            this.identityName = LostTalesPacketCodec.readUtf8String(
                    buffer, MAX_NAME_BYTES).trim();
            this.narrator = buffer.readBoolean();
            this.typing = buffer.readBoolean();
            this.scopeValue = LostTalesPacketCodec.readUtf8String(buffer, 128);
            this.recipientIdentity = LostTalesPacketCodec.readUtf8String(buffer, 36);
            this.accountId = LostTalesPacketCodec.readNullableUuid(buffer);
            this.characterId = LostTalesPacketCodec.readNullableUuid(buffer);
            this.unseen = buffer.readBoolean();
            LostTalesPacketCodec.requireFinished(buffer);
            validate();
        } catch (RuntimeException exception) {
            this.malformed = true;
            this.accountId = null;
            this.characterId = null;
            this.unseen = false;
            this.channelId = "";
            this.partner = "";
            this.identityName = "";
            this.narrator = false;
            this.typing = false;
            this.scopeValue = "";
            this.recipientIdentity = "";
            LostTalesPacketCodec.discardRemaining(buffer);
        }
    }

    @Override
    public void toBytes(ByteBuf buffer) {
        validate();
        LostTalesPacketCodec.writeUtf8String(buffer, this.channelId,
                MAX_CHANNEL_BYTES);
        LostTalesPacketCodec.writeUtf8String(buffer, this.partner,
                MAX_NAME_BYTES);
        LostTalesPacketCodec.writeUtf8String(buffer, this.identityName,
                MAX_NAME_BYTES);
        buffer.writeBoolean(this.narrator);
        buffer.writeBoolean(this.typing);
        LostTalesPacketCodec.writeUtf8String(buffer, this.scopeValue, 128);
        LostTalesPacketCodec.writeUtf8String(buffer, this.recipientIdentity, 36);
        LostTalesPacketCodec.writeNullableUuid(buffer, this.accountId);
        LostTalesPacketCodec.writeNullableUuid(buffer, this.characterId);
        buffer.writeBoolean(this.unseen);
    }

    private void validate() {
        ChatChannel channel = ChatChannel.fromId(this.channelId);
        if (channel == null || this.identityName.length() == 0
                || !LostTalesPacketCodec.isUtf8WithinLimit(this.scopeValue, 128)
                || !LostTalesPacketCodec.isUtf8WithinLimit(this.recipientIdentity, 36)
                || !LostTalesPacketCodec.isUtf8WithinLimit(
                        this.channelId, MAX_CHANNEL_BYTES)
                || !LostTalesPacketCodec.isUtf8WithinLimit(
                        this.partner, MAX_NAME_BYTES)
                || !LostTalesPacketCodec.isUtf8WithinLimit(
                        this.identityName, MAX_NAME_BYTES)
                || (channel == ChatChannel.WHISPER
                        && this.partner.length() == 0)
                || (channel != ChatChannel.WHISPER
                        && this.partner.length() > 0)
                || (this.characterId != null && this.accountId == null)
                || ((this.narrator || this.unseen)
                        && (this.accountId != null || this.characterId != null))
                || (this.unseen && (this.narrator || channel == ChatChannel.WHISPER
                        || !ChatUnseenVoice.NAME.equals(this.identityName)))) {
            throw new IllegalArgumentException("invalid chat typing sync");
        }
    }

    public LostTalesChatTypingSyncPacket from(UUID accountId, UUID characterId) {
        this.accountId = accountId;
        this.characterId = accountId == null ? null : characterId;
        validate();
        return this;
    }

    public static LostTalesChatTypingSyncPacket unseenVoice(ChatChannel channel,
                                                            boolean typing,
                                                            String scopeValue) {
        LostTalesChatTypingSyncPacket packet = new LostTalesChatTypingSyncPacket(
                channel, "", ChatUnseenVoice.NAME, false, typing, scopeValue, "");
        packet.unseen = true;
        packet.validate();
        return packet;
    }

    public ChatChannel getChannel() {
        return ChatChannel.fromId(this.channelId);
    }
    public String getPartner() { return this.partner; }
    public String getIdentityName() { return this.identityName; }
    public boolean isNarrator() { return this.narrator; }
    public String getScopeValue() { return this.scopeValue; }
    public String getRecipientIdentity() { return this.recipientIdentity; }
    public UUID getAccountId() { return this.accountId; }
    public UUID getCharacterId() { return this.characterId; }
    public boolean isUnseen() { return this.unseen; }
    public boolean isTyping() { return this.typing; }
    public boolean isMalformed() { return this.malformed; }

    public static final class Handler implements IMessageHandler<
            LostTalesChatTypingSyncPacket, IMessage> {
        @Override
        public IMessage onMessage(final LostTalesChatTypingSyncPacket message,
                                  MessageContext context) {
            if (message == null || message.isMalformed()) {
                return null;
            }
            LostTalesMod.proxy.scheduleClientTask(new Runnable() {
                @Override
                public void run() {
                    LostTalesMod.proxy.handleChatTyping(message);
                }
            });
            return null;
        }
    }
}
