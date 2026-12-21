package com.ninuna.losttales.character.server;

import com.ninuna.losttales.character.model.CharacterRoster;
import com.ninuna.losttales.character.state.CharacterPlayerStateAccount;
import com.ninuna.losttales.character.state.CharacterPlayerStateRecord;
import com.ninuna.losttales.character.state.CharacterPlayerStateStorage;
import com.ninuna.losttales.character.state.CharacterPlayerStateWorldData;
import com.ninuna.losttales.character.state.CharacterStateValidationException;
import com.ninuna.losttales.character.state.component.VanillaInventoryStateComponent;
import com.ninuna.losttales.character.storage.CharacterStorage;
import com.ninuna.losttales.character.sync.CharacterGear;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.character.CharacterGearPacket;
import com.ninuna.losttales.util.LostTalesLog;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

import java.util.UUID;

public final class CharacterGearViews {

    private CharacterGearViews() {}

    public static void send(EntityPlayerMP owner, UUID characterId) {
        if (owner == null || characterId == null) {
            return;
        }
        CharacterGearPacket answer;
        try {
            answer = CharacterGearPacket.of(characterId,
                    savedGear(owner, characterId));
        } catch (IllegalArgumentException unsendable) {
            answer = CharacterGearPacket.of(characterId, CharacterGear.NONE);
        }
        LostTalesNetworkHandler.CHANNEL.sendTo(answer, owner);
    }

    static CharacterGear savedGear(EntityPlayerMP owner, UUID characterId) {
        World world = owner.worldObj;
        UUID ownerId = owner.getUniqueID();
        if (world == null || world.isRemote || ownerId == null) {
            return CharacterGear.NONE;
        }
        CharacterRoster roster = CharacterStorage.get(world).getRoster(ownerId);
        if (!isOwnAndAside(roster, characterId)) {
            return CharacterGear.NONE;
        }
        CharacterPlayerStateWorldData states =
                CharacterPlayerStateStorage.find(world, ownerId);
        if (states == null || states.isReadOnlyForNewerVersion()
                || states.isOwnerBlocked(ownerId)) {
            return CharacterGear.NONE;
        }
        CharacterPlayerStateAccount account = states.getAccount(ownerId);
        CharacterPlayerStateRecord record = account == null ? null
                : account.getRecord(characterId);
        if (record == null || record.getCurrent() == null) {
            return CharacterGear.NONE;
        }
        return gearOf(characterId, record.getCurrent()
                .getComponent(VanillaInventoryStateComponent.ID));
    }

    static boolean isOwnAndAside(CharacterRoster roster, UUID characterId) {
        return roster != null && characterId != null
                && roster.getCharacter(characterId) != null
                && !characterId.equals(roster.getActiveCharacterId());
    }

    static CharacterGear gearOf(UUID characterId, NBTTagCompound inventory) {
        if (inventory == null) {
            return CharacterGear.NONE;
        }
        try {
            return CharacterGear.of(VanillaInventoryStateComponent.wornOf(inventory));
        } catch (CharacterStateValidationException unreadable) {
            LostTalesLog.warning("Could not read the saved inventory of character %s for the"
                    + " stage: %s", characterId,
                    unreadable.getMessage());
            return CharacterGear.NONE;
        }
    }
}
