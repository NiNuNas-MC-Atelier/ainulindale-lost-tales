package com.ninuna.losttales.character.switching;

import net.minecraft.entity.player.EntityPlayerMP;

public interface CharacterSwitchPolicy {
    CharacterSwitchPolicyResult evaluate(EntityPlayerMP player,
                                         CharacterSwitchAccountState accountState,
                                         long safeNow);

    CharacterSwitchPolicyResult evaluateDuringOwnedSwitch(
            EntityPlayerMP player,
            CharacterSwitchAccountState accountState,
            long safeNow);

    CharacterSwitchPolicyResult evaluateFirstCharacter(
            EntityPlayerMP player,
            CharacterSwitchAccountState accountState,
            long safeNow);
}
