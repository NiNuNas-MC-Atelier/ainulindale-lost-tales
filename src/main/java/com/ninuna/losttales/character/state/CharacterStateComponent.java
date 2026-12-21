package com.ninuna.losttales.character.state;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;

public interface CharacterStateComponent {

    String getId();

    CharacterStateApplyPhase getApplyPhase();

    NBTTagCompound capture(EntityPlayerMP player) throws CharacterStateValidationException;

    NBTTagCompound createDefault();

    void validate(NBTTagCompound state) throws CharacterStateValidationException;

    void apply(EntityPlayerMP player, NBTTagCompound state)
            throws CharacterStateValidationException;

    void synchronize(EntityPlayerMP player);
}
