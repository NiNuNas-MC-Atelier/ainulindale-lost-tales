package com.ninuna.losttales.chat;

import com.ninuna.losttales.gui.style.LostTalesColors;

public final class ChatRolePresentation {

    private ChatRolePresentation() {}

    public static boolean isInCharacter(ChatChannel channel) {
        return channel != null
                && channel.getPresentation() == ChatPresentationMode.IN_CHARACTER;
    }

    public static boolean speaksAsPlayedCharacter(ChatChannel channel) {
        return isInCharacter(channel)
                && (channel.getRecipientRule() == ChatRecipientRule.PROXIMITY
                        || channel.getAccess() == ChatChannelAccess.FELLOWSHIP_MEMBERSHIP);
    }

    public static boolean showsRoles(ChatChannel channel) {
        return channel != null
                && channel.getPresentation() == ChatPresentationMode.OUT_OF_CHARACTER;
    }

    public static int rolesShown(ChatChannel channel, int heldRoles) {
        return showsRoles(channel) ? ChatAccountRole.primary(heldRoles).bit() : 0;
    }

    public static int nameColor(ChatChannel channel, int heldRoles,
                                boolean accountLine, int factionColor) {
        if (showsRoles(channel)) {
            return ChatAccountRole.nameColor(heldRoles);
        }
        return accountLine ? unassignedColor() : factionColor & 0xFFFFFF;
    }

    public static int unassignedColor() {
        return LostTalesColors.rgb(LostTalesColors.HUD_LABEL);
    }
}
