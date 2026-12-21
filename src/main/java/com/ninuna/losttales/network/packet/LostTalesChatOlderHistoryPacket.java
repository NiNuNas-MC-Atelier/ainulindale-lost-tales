package com.ninuna.losttales.network.packet;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.chat.server.LostTalesChatService;
import com.ninuna.losttales.network.server.LostTalesRequestRateLimiter;
import com.ninuna.losttales.network.server.LostTalesServerPacketDispatcher;
import com.ninuna.losttales.network.server.LostTalesServerTaskQueue;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;

// Names the oldest message the client holds, so the answer only has what's before it, newest first.
// The server checks what the account can read again.
public final class LostTalesChatOlderHistoryPacket implements IMessage {
    private static final int MAX_CHANNEL_ID_BYTES = 64;
    private static final int MAX_SCOPE_VALUE_BYTES = 192;
    private static final int MAX_PACKET_BYTES =
            MAX_CHANNEL_ID_BYTES + MAX_SCOPE_VALUE_BYTES + 32;

    private String channelId = "";
    private String scopeValue = "";
    private long beforeMessageId = ChatMessageIds.NONE;
    private boolean malformed;

    public LostTalesChatOlderHistoryPacket() {}

    public LostTalesChatOlderHistoryPacket(ChatChannel channel, String scopeValue,
                                           long beforeMessageId) {
        this.channelId = channel == null ? "" : channel.getId();
        this.scopeValue = scopeValue == null ? "" : scopeValue.trim();
        this.beforeMessageId = beforeMessageId;
        validate();
    }

    @Override
    public void fromBytes(ByteBuf buffer) {
        this.malformed = false;
        try {
            if (buffer == null || buffer.readableBytes() > MAX_PACKET_BYTES) {
                throw new LostTalesPacketCodec.DecodeException(
                        "invalid chat older history packet size");
            }
            this.channelId = LostTalesPacketCodec.readUtf8String(
                    buffer, MAX_CHANNEL_ID_BYTES);
            this.scopeValue = LostTalesPacketCodec.readUtf8String(
                    buffer, MAX_SCOPE_VALUE_BYTES);
            this.beforeMessageId = buffer.readLong();
            LostTalesPacketCodec.requireFinished(buffer);
            validate();
        } catch (RuntimeException exception) {
            this.malformed = true;
            this.channelId = "";
            this.scopeValue = "";
            this.beforeMessageId = ChatMessageIds.NONE;
            LostTalesPacketCodec.discardRemaining(buffer);
        }
    }

    @Override
    public void toBytes(ByteBuf buffer) {
        validate();
        LostTalesPacketCodec.writeUtf8String(buffer, this.channelId,
                MAX_CHANNEL_ID_BYTES);
        LostTalesPacketCodec.writeUtf8String(buffer, this.scopeValue,
                MAX_SCOPE_VALUE_BYTES);
        buffer.writeLong(this.beforeMessageId);
    }

    private void validate() {
        ChatChannel channel = ChatChannel.fromId(this.channelId);
        boolean conversation = this.scopeValue.length() > 0;
        if (channel == null
                || (channel == ChatChannel.WHISPER ? !conversation
                        : channel.isScoped() != conversation)
                || !ChatMessageIds.isServerId(this.beforeMessageId)) {
            throw new IllegalArgumentException("invalid chat older history request");
        }
    }

    public ChatChannel getChannel() { return ChatChannel.fromId(this.channelId); }
    public String getScopeValue() { return this.scopeValue; }
    public long getBeforeMessageId() { return this.beforeMessageId; }
    public boolean isMalformed() { return this.malformed; }

    public static final class Handler implements IMessageHandler<
            LostTalesChatOlderHistoryPacket, IMessage> {
        @Override
        public IMessage onMessage(final LostTalesChatOlderHistoryPacket message,
                                  MessageContext context) {
            EntityPlayerMP player =
                    LostTalesServerPacketDispatcher.getPlayer(context);
            if (player == null || message == null) {
                return null;
            }
            LostTalesServerPacketDispatcher.submit(player,
                    LostTalesRequestRateLimiter.RequestType.CHAT_HISTORY,
                    message.isMalformed(), "LostTalesChatOlderHistoryPacket",
                    new LostTalesServerTaskQueue.PlayerTask() {
                        @Override
                        public void run(EntityPlayerMP serverPlayer) {
                            LostTalesChatService.sendOlderHistory(serverPlayer,
                                    message.getChannel(), message.getScopeValue(),
                                    message.getBeforeMessageId());
                        }
                    });
            return null;
        }
    }
}
