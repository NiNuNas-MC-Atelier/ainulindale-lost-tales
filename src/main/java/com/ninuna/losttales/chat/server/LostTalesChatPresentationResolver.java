package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.chat.ChatEpithet;
import com.ninuna.losttales.chat.ChatFormattingCodes;
import com.ninuna.losttales.compat.discord.DiscordPostName;
import com.ninuna.losttales.compat.lotr.LotrCharacterAdapter;
import com.ninuna.losttales.compat.lotr.LotrFactionColors;
import com.ninuna.losttales.gui.style.LostTalesColors;
import net.minecraft.entity.player.EntityPlayerMP;

final class LostTalesChatPresentationResolver {

    private LostTalesChatPresentationResolver() {}

    static Presentation resolve(EntityPlayerMP player,
                                RoleplayCharacter character) {
        String title = titleOf(player, character);
        int factionColor = LostTalesColors.rgb(
                LostTalesColors.HUD_LABEL);
        String factionId = "";
        if (character != null) {
            factionColor = LotrFactionColors.forFactionId(
                    character.getFactionId(), factionColor);
            factionId = character.getFactionId() == null ? ""
                    : character.getFactionId();
        }
        return new Presentation(title, factionColor, factionColor,
                factionId);
    }

    private static String titleOf(EntityPlayerMP player,
                                  RoleplayCharacter character) {
        if (character != null && !character.getCharacterId().equals(
                ChatIdentitySelection.playedId(player))) {
            return character.getLotrTitle();
        }
        String live = LotrCharacterAdapter.getInstance().getTitleKey(player);
        return live == null ? "" : live;
    }

    static final class Presentation {
        final String title;
        final int titleColor;
        final int nameColor;
        final String factionId;

        private Presentation(String title, int titleColor, int nameColor,
                             String factionId) {
            this.title = title == null ? "" : title;
            this.titleColor = titleColor & 0xFFFFFF;
            this.nameColor = nameColor & 0xFFFFFF;
            this.factionId = factionId == null ? "" : factionId;
        }

        DiscordPostName discordName(String name) {
            String factionId = LotrCharacterAdapter.normalizeFactionId(this.factionId);
            String faction = factionId.length() == 0 ? ""
                    : ChatFormattingCodes.stripSectionCodes(LotrCharacterAdapter
                            .getInstance().getFactionDisplayName(factionId)).trim();
            return DiscordPostName.titled(name, factionId, faction,
                    ChatEpithet.titleName(this.title));
        }
    }
}
