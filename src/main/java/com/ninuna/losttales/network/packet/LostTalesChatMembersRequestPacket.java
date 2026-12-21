package com.ninuna.losttales.network.packet;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatSpeechRange;
import com.ninuna.losttales.chat.server.ChatMemberDirectory;
import com.ninuna.losttales.chat.server.ChatMemberWatches;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.server.LostTalesRequestRateLimiter;
import com.ninuna.losttales.network.server.LostTalesServerPacketDispatcher;
import com.ninuna.losttales.network.server.LostTalesServerTaskQueue;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;

public final class LostTalesChatMembersRequestPacket implements IMessage {
    private static final int MAX_CHANNEL_ID_BYTES = 64;
    private static final int MAX_PARTNER_BYTES = 128;
    private static final int MAX_IDENTITY_BYTES = 128;
    private static final int MAX_PACKET_BYTES = 5 + MAX_CHANNEL_ID_BYTES
            + 5 + LostTalesChatMembersPacket.MAX_CONVERSATION_KEY_BYTES
            + 5 + MAX_PARTNER_BYTES + 5 + MAX_IDENTITY_BYTES + 17 + 17 + 8
            + 1;

    private String channelId = "";
    private String conversationKey = "";
    private String partnerAccount = "";
    private String partnerIdentity = "";
    private UUID partnerCharacterId;
    private UUID heldCharacterId;
    private long heldFingerprint;
    private ChatSpeechRange range = ChatSpeechRange.TALK;
    private boolean malformed;

    public LostTalesChatMembersRequestPacket() {}

    public LostTalesChatMembersRequestPacket(ChatChannel channel,
                                             String conversationKey,
                                             String partnerAccount,
                                             String partnerIdentity,
                                             UUID partnerCharacterId,
                                             UUID heldCharacterId,
                                             long heldFingerprint) {
        this.channelId = channel == null ? "" : channel.getId();
        this.conversationKey = conversationKey == null ? "" : conversationKey;
        this.partnerAccount = partnerAccount == null ? "" : partnerAccount.trim();
        this.partnerIdentity = partnerIdentity == null ? "" : partnerIdentity.trim();
        this.partnerCharacterId = partnerCharacterId;
        this.heldCharacterId = heldCharacterId;
        this.heldFingerprint = heldFingerprint;
        validate();
    }

    @Override
    public void fromBytes(ByteBuf buffer) {
        this.malformed = false;
        try {
            if (buffer == null || buffer.readableBytes() > MAX_PACKET_BYTES) {
                throw new LostTalesPacketCodec.DecodeException(
                        "invalid chat members request size");
            }
            this.channelId = LostTalesPacketCodec.readUtf8String(buffer,
                    MAX_CHANNEL_ID_BYTES);
            this.conversationKey = LostTalesPacketCodec.readUtf8String(buffer,
                    LostTalesChatMembersPacket.MAX_CONVERSATION_KEY_BYTES);
            this.partnerAccount = LostTalesPacketCodec.readUtf8String(buffer,
                    MAX_PARTNER_BYTES);
            this.partnerIdentity = LostTalesPacketCodec.readUtf8String(buffer,
                    MAX_IDENTITY_BYTES);
            this.partnerCharacterId = LostTalesPacketCodec.readNullableUuid(buffer);
            this.heldCharacterId = LostTalesPacketCodec.readNullableUuid(buffer);
            this.heldFingerprint = buffer.readLong();
            this.range = ChatSpeechRange.fromCode(buffer.readUnsignedByte());
            LostTalesPacketCodec.requireFinished(buffer);
            validate();
        } catch (RuntimeException exception) {
            this.malformed = true;
            this.channelId = "";
            this.conversationKey = "";
            this.partnerAccount = "";
            this.partnerIdentity = "";
            this.partnerCharacterId = null;
            this.heldCharacterId = null;
            this.heldFingerprint = 0L;
            this.range = ChatSpeechRange.TALK;
            LostTalesPacketCodec.discardRemaining(buffer);
        }
    }

    @Override
    public void toBytes(ByteBuf buffer) {
        validate();
        LostTalesPacketCodec.writeUtf8String(buffer, this.channelId,
                MAX_CHANNEL_ID_BYTES);
        LostTalesPacketCodec.writeUtf8String(buffer, this.conversationKey,
                LostTalesChatMembersPacket.MAX_CONVERSATION_KEY_BYTES);
        LostTalesPacketCodec.writeUtf8String(buffer, this.partnerAccount,
                MAX_PARTNER_BYTES);
        LostTalesPacketCodec.writeUtf8String(buffer, this.partnerIdentity,
                MAX_IDENTITY_BYTES);
        LostTalesPacketCodec.writeNullableUuid(buffer, this.partnerCharacterId);
        LostTalesPacketCodec.writeNullableUuid(buffer, this.heldCharacterId);
        buffer.writeLong(this.heldFingerprint);
        buffer.writeByte(this.range.code());
    }

    private void validate() {
        if (ChatChannel.fromId(this.channelId) == null
                || !LostTalesPacketCodec.isUtf8WithinLimit(this.conversationKey,
                        LostTalesChatMembersPacket.MAX_CONVERSATION_KEY_BYTES)
                || !LostTalesPacketCodec.isUtf8WithinLimit(this.partnerAccount,
                        MAX_PARTNER_BYTES)
                || !LostTalesPacketCodec.isUtf8WithinLimit(this.partnerIdentity,
                        MAX_IDENTITY_BYTES)
                || this.range == null
                || (this.range != ChatSpeechRange.TALK
                        && !ChatSpeechRange.appliesTo(getChannel()))
                || (getChannel() != ChatChannel.WHISPER
                        && (this.partnerAccount.length() > 0
                                || this.partnerIdentity.length() > 0
                                || this.partnerCharacterId != null
                                || this.heldCharacterId != null))) {
            throw new IllegalArgumentException("invalid chat members request");
        }
    }

    public ChatChannel getChannel() { return ChatChannel.fromId(this.channelId); }

    public String getConversationKey() { return this.conversationKey; }

    public String getPartnerAccount() { return this.partnerAccount; }

    public String getPartnerIdentity() { return this.partnerIdentity; }

    public UUID getPartnerCharacterId() { return this.partnerCharacterId; }

    public UUID getHeldCharacterId() { return this.heldCharacterId; }

    public long getHeldFingerprint() { return this.heldFingerprint; }

    public LostTalesChatMembersRequestPacket range(ChatSpeechRange range) {
        this.range = range == null ? ChatSpeechRange.TALK : range;
        validate();
        return this;
    }

    public ChatSpeechRange getRange() { return this.range; }

    public boolean isMalformed() { return this.malformed; }

    public static final class Handler implements IMessageHandler<
            LostTalesChatMembersRequestPacket, IMessage> {
        @Override
        public IMessage onMessage(final LostTalesChatMembersRequestPacket message,
                                  MessageContext context) {
            EntityPlayerMP player =
                    LostTalesServerPacketDispatcher.getPlayer(context);
            if (player == null || message == null) {
                return null;
            }
            LostTalesServerPacketDispatcher.submit(player,
                    LostTalesRequestRateLimiter.RequestType.CHAT_MEMBERS,
                    message.isMalformed(), "LostTalesChatMembersRequestPacket",
                    new LostTalesServerTaskQueue.PlayerTask() {
                        @Override
                        public void run(EntityPlayerMP serverPlayer) {
                            LostTalesChatMembersPacket full =
                                    ChatMemberDirectory.listFor(serverPlayer,
                                            message);
                            LostTalesNetworkHandler.CHANNEL.sendTo(
                                    full.getFingerprint()
                                            == message.getHeldFingerprint()
                                            ? LostTalesChatMembersPacket.unchanged(
                                                    message.getChannel(),
                                                    message.getConversationKey(),
                                                    full.getFingerprint())
                                            : full,
                                    serverPlayer);
                            ChatMemberWatches.watch(serverPlayer.getUniqueID(),
                                    message, full.getFingerprint(),
                                    System.currentTimeMillis());
                        }
                    });
            return null;
        }
    }
}
