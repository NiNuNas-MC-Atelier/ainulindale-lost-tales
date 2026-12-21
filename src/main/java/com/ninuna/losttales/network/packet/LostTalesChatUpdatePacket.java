package com.ninuna.losttales.network.packet;

import com.ninuna.losttales.LostTalesMod;
import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.chat.ChatMessageValidator;
import com.ninuna.losttales.chat.ChatTypedText;
import com.ninuna.losttales.chat.ChatNamedPlayer;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import java.util.Collections;
import java.util.List;

public final class LostTalesChatUpdatePacket implements IMessage {
    private static final int MAX_PACKET_BYTES =
            64 + ChatMessageValidator.MAX_UTF8_BYTES
                    + 4 + LostTalesChatMessagePacket.MAX_BODY_BYTES
                    + LostTalesChatNamedPlayerCodec.MAX_BYTES
                    + LostTalesChatRoleMentionCodec.MAX_BYTES
                    + 5 + ChatTypedText.MAX_UTF8_BYTES;

    private long messageId = ChatMessageIds.NONE;
    private boolean removed;
    private String message = "";
    private String bodyJson = "";
    private List<ChatNamedPlayer> namedPlayers = Collections.emptyList();
    private List<String> mentionedRoles = Collections.emptyList();
    private String typed = "";
    private boolean malformed;

    public LostTalesChatUpdatePacket() {}

    public static LostTalesChatUpdatePacket edited(long messageId,
                                                   String message,
                                                   String bodyJson,
                                                   List<ChatNamedPlayer> named,
                                                   List<String> roleIds) {
        return new LostTalesChatUpdatePacket(messageId, false, message, bodyJson,
                named, roleIds);
    }

    public static LostTalesChatUpdatePacket removed(long messageId) {
        return new LostTalesChatUpdatePacket(messageId, true, "", "", null, null);
    }

    private LostTalesChatUpdatePacket(long messageId, boolean removed,
                                      String message, String bodyJson,
                                      List<ChatNamedPlayer> named,
                                      List<String> roleIds) {
        this.messageId = messageId;
        this.removed = removed;
        this.message = message == null ? "" : message;
        this.bodyJson = bodyJson == null ? "" : bodyJson;
        this.namedPlayers = named == null ? Collections.<ChatNamedPlayer>emptyList()
                : Collections.unmodifiableList(named);
        this.mentionedRoles = roleIds == null ? Collections.<String>emptyList()
                : Collections.unmodifiableList(roleIds);
        validate();
    }

    @Override
    public void fromBytes(ByteBuf buffer) {
        this.malformed = false;
        try {
            if (buffer == null || buffer.readableBytes() > MAX_PACKET_BYTES) {
                throw new LostTalesPacketCodec.DecodeException(
                        "invalid chat update packet size");
            }
            this.messageId = buffer.readLong();
            this.removed = buffer.readBoolean();
            this.message = LostTalesPacketCodec.readUtf8String(
                    buffer, ChatMessageValidator.MAX_UTF8_BYTES);
            this.bodyJson = LostTalesPacketCodec.readUtf8String(
                    buffer, LostTalesChatMessagePacket.MAX_BODY_BYTES);
            this.namedPlayers = LostTalesChatNamedPlayerCodec.read(buffer);
            this.mentionedRoles = LostTalesChatRoleMentionCodec.read(buffer);
            this.typed = LostTalesPacketCodec.readUtf8String(buffer,
                    ChatTypedText.MAX_UTF8_BYTES);
            LostTalesPacketCodec.requireFinished(buffer);
            validate();
        } catch (RuntimeException exception) {
            this.malformed = true;
            this.messageId = ChatMessageIds.NONE;
            this.removed = false;
            this.message = "";
            this.bodyJson = "";
            this.namedPlayers = Collections.emptyList();
            this.mentionedRoles = Collections.emptyList();
            this.typed = "";
            LostTalesPacketCodec.discardRemaining(buffer);
        }
    }

    @Override
    public void toBytes(ByteBuf buffer) {
        validate();
        buffer.writeLong(this.messageId);
        buffer.writeBoolean(this.removed);
        LostTalesPacketCodec.writeUtf8String(buffer, this.message,
                ChatMessageValidator.MAX_UTF8_BYTES);
        LostTalesPacketCodec.writeUtf8String(buffer, this.bodyJson,
                LostTalesChatMessagePacket.MAX_BODY_BYTES);
        LostTalesChatNamedPlayerCodec.write(buffer, this.namedPlayers);
        LostTalesChatRoleMentionCodec.write(buffer, this.mentionedRoles);
        LostTalesPacketCodec.writeUtf8String(buffer, this.typed,
                ChatTypedText.MAX_UTF8_BYTES);
    }

    private void validate() {
        if (!ChatMessageIds.isServerId(this.messageId)
                || (this.removed ? this.message.length() > 0
                        || this.bodyJson.length() > 0
                        || !this.namedPlayers.isEmpty()
                        || !this.mentionedRoles.isEmpty()
                        || this.typed.length() > 0
                        : !ChatMessageValidator.isValid(this.message))
                || !ChatTypedText.isValid(this.typed)
                || !LostTalesChatRoleMentionCodec.isValid(this.mentionedRoles)
                || !LostTalesPacketCodec.isUtf8WithinLimit(this.bodyJson,
                        LostTalesChatMessagePacket.MAX_BODY_BYTES)
                || this.namedPlayers.size() > ChatNamedPlayer.MAX_PER_LINE) {
            throw new IllegalArgumentException("invalid chat update");
        }
    }

    public long getMessageId() { return this.messageId; }
    public boolean isRemoved() { return this.removed; }
    public String getMessage() { return this.message; }
    public String getBodyJson() { return this.bodyJson; }
    public List<ChatNamedPlayer> getNamedPlayers() { return this.namedPlayers; }
    public List<String> getMentionedRoles() { return this.mentionedRoles; }

    public LostTalesChatUpdatePacket withTyped(String typed) {
        if (this.removed) {
            return this;
        }
        LostTalesChatUpdatePacket copy = new LostTalesChatUpdatePacket(this.messageId,
                false, this.message, this.bodyJson, this.namedPlayers,
                this.mentionedRoles);
        copy.typed = ChatTypedText.kept(typed, this.message);
        return copy;
    }

    public String getTyped() { return this.typed; }
    public boolean isMalformed() { return this.malformed; }

    public static final class Handler implements IMessageHandler<
            LostTalesChatUpdatePacket, IMessage> {
        @Override
        public IMessage onMessage(final LostTalesChatUpdatePacket message,
                                  MessageContext context) {
            if (message == null || message.isMalformed()) {
                return null;
            }
            LostTalesMod.proxy.scheduleClientTask(new Runnable() {
                @Override
                public void run() {
                    LostTalesMod.proxy.handleChatUpdate(message);
                }
            });
            return null;
        }
    }
}
