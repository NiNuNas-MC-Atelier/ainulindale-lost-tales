package com.ninuna.losttales.storage;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;

public final class NbtQuarantine {
    public static final int CURRENT_DATA_VERSION = 1;
    // A save that would hold more is kept as it is, read-only.
    public static final int MAX_ENTRIES = 4096;

    private static final String TAG_QUARANTINE = "Quarantine";
    private static final String TAG_DATA_VERSION = "DataVersion";
    private static final String TAG_ENTRIES = "Entries";
    private static final String TAG_REASON = "Reason";
    private static final String TAG_ORIGINAL_DATA = "OriginalData";

    private NbtQuarantine() {}

    public static void write(NBTTagCompound root,
                             Collection<NBTTagCompound> entries) {
        NBTTagCompound quarantine = new NBTTagCompound();
        quarantine.setInteger(TAG_DATA_VERSION, CURRENT_DATA_VERSION);
        NBTTagList list = new NBTTagList();
        if (entries != null) {
            for (NBTTagCompound entry : entries) {
                if (entry != null) {
                    list.appendTag(entry.copy());
                }
            }
        }
        quarantine.setTag(TAG_ENTRIES, list);
        root.setTag(TAG_QUARANTINE, quarantine);
    }

    public static Read read(NBTTagCompound root) {
        if (root == null
                || !root.hasKey(TAG_QUARANTINE, Constants.NBT.TAG_COMPOUND)) {
            return Read.unsupported(-1);
        }
        NBTTagCompound quarantine = root.getCompoundTag(TAG_QUARANTINE);
        if (!quarantine.hasKey(TAG_DATA_VERSION, Constants.NBT.TAG_INT)) {
            return Read.unsupported(-1);
        }
        int version = quarantine.getInteger(TAG_DATA_VERSION);
        if (version != CURRENT_DATA_VERSION) {
            return Read.unsupported(version);
        }
        if (!quarantine.hasKey(TAG_ENTRIES, Constants.NBT.TAG_LIST)
                || !NbtTags.hasCompoundListWithinLimit(quarantine, TAG_ENTRIES,
                        Integer.MAX_VALUE)) {
            return Read.unsupported(-1);
        }
        List<NBTTagCompound> entries = new ArrayList<NBTTagCompound>();
        NBTTagList list = quarantine.getTagList(TAG_ENTRIES,
                Constants.NBT.TAG_COMPOUND);
        for (int index = 0; index < list.tagCount(); index++) {
            entries.add((NBTTagCompound) list.getCompoundTagAt(index).copy());
        }
        return new Read(true, -1, entries);
    }

    public static NBTTagCompound entry(String reason, String indexKey,
                                       int index, NBTTagCompound original) {
        NBTTagCompound entry = new NBTTagCompound();
        entry.setString(TAG_REASON, reason == null ? "unknown" : reason);
        entry.setInteger(indexKey, index);
        if (original != null) {
            entry.setTag(TAG_ORIGINAL_DATA, original.copy());
        }
        return entry;
    }

    public static final class Read {
        private final boolean supported;
        private final int unsupportedVersion;
        private final List<NBTTagCompound> entries;

        private Read(boolean supported, int unsupportedVersion,
                     List<NBTTagCompound> entries) {
            this.supported = supported;
            this.unsupportedVersion = unsupportedVersion;
            this.entries = Collections.unmodifiableList(entries);
        }

        private static Read unsupported(int version) {
            return new Read(false, version,
                    Collections.<NBTTagCompound>emptyList());
        }

        public boolean isSupported() {
            return this.supported;
        }

        public int getUnsupportedVersion() {
            return this.unsupportedVersion;
        }

        public List<NBTTagCompound> getEntries() {
            return this.entries;
        }

    }
}
