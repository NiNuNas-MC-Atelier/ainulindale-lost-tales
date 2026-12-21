package com.ninuna.losttales.character.server;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.character.model.CharacterRoster;
import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.character.storage.CharacterStorage;
import com.ninuna.losttales.character.storage.CharacterWorldData;
import com.ninuna.losttales.chat.server.LostTalesChatService;
import com.ninuna.losttales.compat.lotr.LotrCharacterAdapter;
import cpw.mods.fml.common.FMLLog;
import net.minecraft.entity.player.EntityPlayerMP;

public final class CharacterLotrRecord {

    private CharacterLotrRecord() {}

    public static boolean refresh(EntityPlayerMP player) {
        if (player == null || player.worldObj == null
                || player.worldObj.isRemote) {
            return false;
        }
        try {
            CharacterWorldData data = CharacterStorage.get(player.worldObj);
            if (data.isReadOnlyForNewerVersion()) {
                return false;
            }
            CharacterRoster roster = data.getRoster(player.getUniqueID());
            return roster != null && refresh(player, data, roster,
                    roster.getActiveCharacter());
        } catch (RuntimeException exception) {
            FMLLog.warning("[%s] Could not save the LOTR pledge and title of %s's character: %s",
                    LostTalesMetaData.MOD_ID, player.getUniqueID(),
                    exception.toString());
            return false;
        }
    }

    // Never throws, so a switch can call it after committing.
    public static boolean refresh(EntityPlayerMP player, CharacterWorldData data,
                                  CharacterRoster roster,
                                  RoleplayCharacter character) {
        if (character == null || data == null || roster == null
                || data.isReadOnlyForNewerVersion()) {
            return false;
        }
        try {
            LotrCharacterAdapter lotr = LotrCharacterAdapter.getInstance();
            String pledged = lotr.getPledgedFactionId(player);
            String title = lotr.getTitleKey(player);
            boolean changed = pledged != null && character.setPledgedFactionId(
                    pledged, System.currentTimeMillis());
            changed |= title != null && character.setLotrTitle(title);
            if (!changed) {
                return false;
            }
            data.saveRoster(roster);
            return true;
        } catch (RuntimeException exception) {
            FMLLog.warning("[%s] Could not save the LOTR pledge and title of character %s: %s",
                    LostTalesMetaData.MOD_ID, character.getCharacterId(),
                    exception.toString());
            return false;
        }
    }

    public static void refreshAndSync(EntityPlayerMP player) {
        if (!refresh(player)) {
            return;
        }
        try {
            CharacterRoster roster = CharacterStorage.get(player.worldObj)
                    .getRoster(player.getUniqueID());
            if (roster != null) {
                CharacterSyncManager.sendRoster(player,
                        CharacterSyncManager.UNSOLICITED_REQUEST_ID, roster);
                CharacterAppearanceSyncManager.broadcastPlayer(player, roster);
                LostTalesChatService.sendAccess(player);
            }
        } catch (RuntimeException exception) {
            FMLLog.warning("[%s] Could not send a changed LOTR record of %s's character: %s",
                    LostTalesMetaData.MOD_ID, player.getUniqueID(),
                    exception.toString());
        }
    }
}
