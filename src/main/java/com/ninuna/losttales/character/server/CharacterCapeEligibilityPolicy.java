package com.ninuna.losttales.character.server;

import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.character.validation.CharacterValidationResult;
import net.minecraft.entity.player.EntityPlayerMP;

public interface CharacterCapeEligibilityPolicy {

    CharacterValidationResult validate(EntityPlayerMP player,
                                       RoleplayCharacter character,
                                       String cosmeticCapeId);
}
