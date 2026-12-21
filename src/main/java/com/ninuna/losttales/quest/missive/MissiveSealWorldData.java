package com.ninuna.losttales.quest.missive;

import com.ninuna.losttales.storage.NbtTags;
import java.security.SecureRandom;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldSavedData;
import net.minecraftforge.common.util.Constants;

public final class MissiveSealWorldData extends WorldSavedData {
    public static final String DATA_NAME = "losttales_missive_seal";
    static final int DATA_VERSION = 1;
    static final String TAG_VERSION = "DataVersion";
    static final String TAG_KEY = "Key";

    private byte[] key;
    private NBTTagCompound unusable;

    public MissiveSealWorldData(String name) {
        super(name);
    }

    @Override
    public synchronized void readFromNBT(NBTTagCompound compound) {
        this.key = null;
        this.unusable = null;
        byte[] read = compound.hasKey(TAG_KEY, Constants.NBT.TAG_BYTE_ARRAY)
                ? compound.getByteArray(TAG_KEY) : null;
        if (compound.getInteger(TAG_VERSION) != DATA_VERSION
                || read == null || read.length != MissiveSeal.LENGTH) {
            this.unusable = (NBTTagCompound) compound.copy();
            return;
        }
        this.key = read.clone();
    }

    @Override
    public synchronized void writeToNBT(NBTTagCompound compound) {
        if (this.unusable != null) {
            NbtTags.copyContents(this.unusable, compound);
            return;
        }
        if (this.key != null) {
            compound.setInteger(TAG_VERSION, DATA_VERSION);
            compound.setByteArray(TAG_KEY, this.key.clone());
        }
    }

    public synchronized byte[] key() {
        if (this.unusable != null) {
            return null;
        }
        if (this.key == null) {
            this.key = new byte[MissiveSeal.LENGTH];
            new SecureRandom().nextBytes(this.key);
            markDirty();
        }
        return this.key.clone();
    }

    public synchronized boolean isUnusable() {
        return this.unusable != null;
    }
}
