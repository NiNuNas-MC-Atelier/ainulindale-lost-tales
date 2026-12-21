package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatChannelGates;
import com.ninuna.losttales.chat.ChatPresentationMode;
import com.ninuna.losttales.chat.ChatRecipientRule;
import com.ninuna.losttales.chat.server.ChatChannelPolicy;

public final class DiscordBridgePolicy {

    private DiscordBridgePolicy() {}

    public static boolean relaysOutbound(ChatChannel channel) {
        return isOpenToTheBridge(channel);
    }

    public static boolean acceptsInbound(ChatChannel channel) {
        return isOpenToTheBridge(channel);
    }

    public static boolean mayCross(ChatChannel channel) {
        return channel != null && channel.isBridgeable() && !isHeardNearby(channel);
    }

    public static boolean isHeardNearby(ChatChannel channel) {
        return channel != null && channel.getRecipientRule() == ChatRecipientRule.PROXIMITY;
    }

    public static boolean isOpenToTheBridge(ChatChannel channel) {
        return mayCross(channel)
                && !ChatChannelGates.current().gateOf(channel).isReadClosed();
    }

    // In-character channels only go to Discord, since a Discord member speaks out of character.
    public static DiscordBridgeDirection defaultDirection(ChatChannel channel) {
        return channel != null
                && channel.getPresentation() == ChatPresentationMode.OUT_OF_CHARACTER
                ? DiscordBridgeDirection.BIDIRECTIONAL
                : DiscordBridgeDirection.GAME_TO_DISCORD;
    }

    public static boolean isLimitedInGame(ChatChannel channel) {
        if (channel == null) {
            return false;
        }
        ChatChannelGates gates = ChatChannelGates.current();
        return ChatChannelPolicy.staffOnly(channel, gates)
                || !gates.gateOf(channel).getReadRoles().isEmpty();
    }
}
