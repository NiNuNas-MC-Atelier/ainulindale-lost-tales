package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatAccountRole;
import com.ninuna.losttales.chat.ChatMentionCandidate;
import com.ninuna.losttales.character.sync.CharacterAppearance;
import com.ninuna.losttales.client.character.ClientCharacterAppearanceCache;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.gui.style.LostTalesColors;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiPlayerInfo;

final class ChatMentionColors {
    static final int PLAYER_RGB = LostTalesColors.rgb(LostTalesColors.SEAFOAM);

    private ChatMentionColors() {}

    static int colorOf(String name) {
        if (!LostTalesConfig.enableChatPings || name == null
                || name.length() == 0) {
            return -1;
        }
        ChatAccountRole role = roleFor(name);
        if (role != null) {
            return role.getColor();
        }
        return accountFor(name) == null ? -1 : PLAYER_RGB;
    }

    static int rowColorOf(ChatMentionCandidate candidate) {
        return candidate != null && candidate.isRole()
                ? candidate.getRoleColor()
                : LostTalesColors.rgb(LostTalesColors.IVORY);
    }

    // The roster comes first because it's what the server says now. A remembered line may be hours
    // old.
    static int rolesFor(String account) {
        if (account == null || account.trim().length() == 0) {
            return 0;
        }
        int listed = ClientChatChannelState.rosterAccountRolesOf(account);
        if (listed != 0) {
            return listed;
        }
        int known = ClientChatAccountRoles.rolesOf(account);
        if (known != 0) {
            return known;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft != null && minecraft.thePlayer != null
                && account.trim().equalsIgnoreCase(
                        minecraft.thePlayer.getCommandSenderName())) {
            return ClientChatChannelState.getAccountRoleMask();
        }
        return 0;
    }

    static int rolesFor(String account, UUID characterId) {
        if (characterId == null) {
            return rolesFor(account);
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft != null && minecraft.thePlayer != null
                && account != null
                && account.trim().equalsIgnoreCase(
                        minecraft.thePlayer.getCommandSenderName())) {
            return ClientChatChannelState.ownCharacterRoles(characterId);
        }
        int worn = ClientChatChannelState.rosterRolesOf(account, characterId);
        return worn != 0 ? worn : rolesFor(account);
    }

    static String characterNameOf(UUID characterId) {
        if (characterId == null) {
            return null;
        }
        for (CharacterAppearance appearance
                : ClientCharacterAppearanceCache.snapshot().values()) {
            if (appearance != null && appearance.hasCharacter()
                    && characterId.equals(appearance.getCharacterId())) {
                return normalized(appearance.getCharacterName());
            }
        }
        return null;
    }

    static ChatAccountRole roleFor(String name) {
        if (name == null || name.length() == 0) {
            return null;
        }
        for (ChatAccountRole role : ChatAccountRole.mentionable()) {
            if (role.answersTo(name)) {
                return role;
            }
        }
        return null;
    }

    static String characterNameFor(String account) {
        return ClientCharacterAppearanceCache.characterNameFor(account);
    }

    private static String normalized(String name) {
        String trimmed = name == null ? "" : name.trim();
        return trimmed.length() == 0 ? null : trimmed;
    }

    static String accountFor(String name) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.thePlayer == null
                || name == null || name.length() == 0) {
            return null;
        }
        String wanted = name.toLowerCase(Locale.ROOT);
        if (minecraft.thePlayer.sendQueue != null
                && minecraft.thePlayer.sendQueue.playerInfoList != null) {
            for (Object value
                    : minecraft.thePlayer.sendQueue.playerInfoList) {
                if (value instanceof GuiPlayerInfo
                        && ((GuiPlayerInfo)value).name != null
                        && ((GuiPlayerInfo)value).name
                                .toLowerCase(Locale.ROOT).equals(wanted)) {
                    return ((GuiPlayerInfo)value).name;
                }
            }
        }
        for (CharacterAppearance appearance
                : ClientCharacterAppearanceCache.snapshot().values()) {
            if (appearance != null && appearance.hasCharacter()
                    && appearance.getCharacterName()
                            .toLowerCase(Locale.ROOT).equals(wanted)
                    && appearance.getAccountName().length() > 0) {
                return appearance.getAccountName();
            }
        }
        return null;
    }
}
