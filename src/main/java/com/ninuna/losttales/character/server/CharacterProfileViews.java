package com.ninuna.losttales.character.server;

import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.character.storage.CharacterStorage;
import com.ninuna.losttales.character.storage.CharacterWorldData;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.character.CharacterProfilePacket;
import net.minecraft.entity.player.EntityPlayerMP;

import java.util.UUID;

public final class CharacterProfileViews {

    private CharacterProfileViews() {}

    public static void send(EntityPlayerMP viewer, UUID characterId) {
        if (viewer == null || characterId == null) {
            return;
        }
        RoleplayCharacter character = readable(viewer, characterId);
        LostTalesNetworkHandler.CHANNEL.sendTo(character == null
                ? CharacterProfilePacket.unavailable(characterId)
                : CharacterProfilePacket.of(characterId, character.getProfile()),
                viewer);
    }

    static RoleplayCharacter readable(EntityPlayerMP viewer, UUID characterId) {
        CharacterWorldData data = viewer.worldObj == null ? null
                : CharacterStorage.get(viewer.worldObj);
        return data == null ? null : data.findCharacter(characterId);
    }
}
