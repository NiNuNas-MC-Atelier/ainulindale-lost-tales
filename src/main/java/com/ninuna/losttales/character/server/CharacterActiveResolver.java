package com.ninuna.losttales.character.server;

import com.ninuna.losttales.character.identity.PlayableIdentityResolver;
import com.ninuna.losttales.character.model.RoleplayCharacter;
import net.minecraft.entity.player.EntityPlayerMP;

public final class CharacterActiveResolver {

    private CharacterActiveResolver() {}

    public static RoleplayCharacter get(EntityPlayerMP player) {
        PlayableIdentityResolver.Resolution resolution =
                PlayableIdentityResolver.resolve(player);
        return resolution.isAvailable() ? resolution.getCharacter() : null;
    }
}
