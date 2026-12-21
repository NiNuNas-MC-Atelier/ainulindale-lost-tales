package com.ninuna.losttales.network.packet;

import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.chat.ChatMessageValidator;
import com.ninuna.losttales.chat.ChatTypedText;
import com.ninuna.losttales.chat.server.LostTalesChatService;
import com.ninuna.losttales.network.server.LostTalesRequestRateLimiter;
import com.ninuna.losttales.network.server.LostTalesServerPacketDispatcher;
import com.ninuna.losttales.network.server.LostTalesServerTaskQueue;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;

// Names only the message id. The channel and who saw it come from the server's own record,
// otherwise a player could edit a line they never wrote.
public final class LostTalesChatEditPacket implements IMessage {
    private static final int MAX_PACKET_BYTES =
            64 + ChatMessageValidator.MAX_UTF8_BYTES
                    + 5 + ChatTypedText.MAX_UTF8_BYTES;

    private long messageId = ChatMessageIds.NONE;
    private String message = "";
    private String typed = "";
    private boolean malformed;

    public LostTalesChatEditPacket() {}

    public LostTalesChatEditPacket(long messageId, String message) {
        this(messageId, message, "");
    }

    public LostTalesChatEditPacket(long messageId, String message, String typed) {
        this.messageId = messageId;
        this.message = message == null ? "" : message;
        this.typed = ChatTypedText.kept(typed, this.message);
        validate();
    }

    @Override
    public void fromBytes(ByteBuf buffer) {
        this.malformed = false;
        try {
            if (buffer == null || buffer.readableBytes() > MAX_PACKET_BYTES) {
                throw new LostTalesPacketCodec.DecodeException(
                        "invalid chat edit packet size");
            }
            this.messageId = buffer.readLong();
            this.message = LostTalesPacketCodec.readUtf8String(
                    buffer, ChatMessageValidator.MAX_UTF8_BYTES);
            this.typed = LostTalesPacketCodec.readUtf8String(
                    buffer, ChatTypedText.MAX_UTF8_BYTES);
            LostTalesPacketCodec.requireFinished(buffer);
            validate();
        } catch (RuntimeException exception) {
            this.malformed = true;
            this.messageId = ChatMessageIds.NONE;
            this.message = "";
            this.typed = "";
            LostTalesPacketCodec.discardRemaining(buffer);
        }
    }

    @Override
    public void toBytes(ByteBuf buffer) {
        validate();
        buffer.writeLong(this.messageId);
        LostTalesPacketCodec.writeUtf8String(buffer, this.message,
                ChatMessageValidator.MAX_UTF8_BYTES);
        LostTalesPacketCodec.writeUtf8String(buffer, this.typed,
                ChatTypedText.MAX_UTF8_BYTES);
    }

    private void validate() {
        if (!ChatMessageIds.isServerId(this.messageId)
                || !ChatMessageValidator.isValid(this.message)
                || !ChatTypedText.isValid(this.typed)) {
            throw new IllegalArgumentException("invalid chat edit");
        }
    }

    public long getMessageId() { return this.messageId; }
    public String getMessage() { return this.message; }
    public String getTyped() { return this.typed; }
    public boolean isMalformed() { return this.malformed; }

    public static final class Handler implements IMessageHandler<
            LostTalesChatEditPacket, IMessage> {
        @Override
        public IMessage onMessage(final LostTalesChatEditPacket message,
                                  MessageContext context) {
            EntityPlayerMP player =
                    LostTalesServerPacketDispatcher.getPlayer(context);
            if (player == null || message == null) {
                return null;
            }
            LostTalesServerPacketDispatcher.submit(player,
                    LostTalesRequestRateLimiter.RequestType.CHAT_REVISION,
                    message.isMalformed(), "LostTalesChatEditPacket",
                    new LostTalesServerTaskQueue.PlayerTask() {
                        @Override
                        public void run(EntityPlayerMP serverPlayer) {
                            LostTalesChatService.edit(serverPlayer,
                                    message.getMessageId(),
                                    message.getMessage(), message.getTyped());
                        }
                    });
            return null;
        }
    }
}
