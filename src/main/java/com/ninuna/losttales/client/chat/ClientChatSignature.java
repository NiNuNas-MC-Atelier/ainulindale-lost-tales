package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatRolePresentation;
import com.ninuna.losttales.character.sync.CharacterRosterSnapshot;
import com.ninuna.losttales.character.sync.CharacterSummary;
import com.ninuna.losttales.client.character.ClientCharacterRosterCache;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.client.window.WindowPage;
import com.ninuna.losttales.compat.lotr.LotrFactionColors;
import com.ninuna.losttales.chat.ChatNarrator;
import net.minecraft.client.Minecraft;

// Signs the lines only this client sees, by the same rules as the server, so they look like lines
// from the server.
final class ClientChatSignature {

    private ClientChatSignature() {}

    static Signature of(WindowPage page) {
        Minecraft minecraft = Minecraft.getMinecraft();
        String account = minecraft == null || minecraft.thePlayer == null
                ? "" : minecraft.thePlayer.getCommandSenderName();
        ClientChatIdentities.Identity identity =
                ClientChatIdentities.effectiveFor(page);
        ChatChannel channel = page instanceof ConversationPage
                ? ((ConversationPage)page).getChannel() : null;
        int roles = ChatRolePresentation.rolesShown(channel,
                statedRoleMask(identity));
        if (ClientChatIdentities.narratesOn(page)) {
            return new Signature(ChatNarrator.NAME, account,
                    ChatNarrator.color(), ChatNarrator.SKIN_ID, roles, false);
        }
        if (identity == null || identity.account
                || identity.name.length() == 0) {
            return new Signature(account, account,
                    ChatRolePresentation.nameColor(channel, roles, true, 0),
                    "", roles, true);
        }
        return new Signature(identity.name, account,
                ChatRolePresentation.nameColor(channel, roles, false,
                        factionColor(identity)),
                identity.skinId, roles, false);
    }

    private static int statedRoleMask(
            ClientChatIdentities.Identity identity) {
        if (identity == null || identity.account
                || identity.characterId == null) {
            return ClientChatChannelState.getAccountRoleMask();
        }
        return ClientChatChannelState.ownCharacterRoles(identity.characterId);
    }

    private static int factionColor(
            ClientChatIdentities.Identity identity) {
        int ivory = ChatRolePresentation.unassignedColor();
        CharacterRosterSnapshot roster =
                ClientCharacterRosterCache.getSnapshot();
        CharacterSummary summary = roster == null ? null
                : roster.getCharacter(identity.characterId);
        return summary == null ? ivory
                : LotrFactionColors.forFactionId(
                        summary.getFactionId(), ivory);
    }

    static final class Signature {
        final String identityName;
        final String accountName;
        final int nameColor;
        final String skinId;
        final int roles;
        final boolean accountLine;

        private Signature(String identityName, String accountName,
                          int nameColor, String skinId, int roles,
                          boolean accountLine) {
            this.identityName = identityName;
            this.accountName = accountName;
            this.nameColor = nameColor & 0xFFFFFF;
            this.skinId = skinId;
            this.roles = roles;
            this.accountLine = accountLine;
        }
    }
}
