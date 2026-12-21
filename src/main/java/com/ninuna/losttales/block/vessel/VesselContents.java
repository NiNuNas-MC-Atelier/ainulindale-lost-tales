package com.ninuna.losttales.block.vessel;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;

public final class VesselContents {
    public static final String TAG = "losttales_vessel";
    public static final String ITEMS = "Items";
    public static final int MAX_SCANNED = 64;
    public static final int MAX_COUNT = 64;

    public interface Items {
        int stackLimit(int itemId, int damage);

        boolean isVessel(int itemId);
    }

    private VesselContents() {}

    public static boolean holdsItems(NBTTagCompound stackTag) {
        if (stackTag == null || !stackTag.hasKey(TAG, Constants.NBT.TAG_COMPOUND)) {
            return false;
        }
        NBTTagCompound contents = stackTag.getCompoundTag(TAG);
        return contents.hasKey(ITEMS, Constants.NBT.TAG_LIST)
                && contents.getTagList(ITEMS, Constants.NBT.TAG_COMPOUND).tagCount() > 0;
    }

    public static NBTTagList read(NBTTagCompound stackTag, int slots, Items items) {
        NBTTagList kept = new NBTTagList();
        if (!holdsItems(stackTag) || slots <= 0 || items == null) {
            return kept;
        }
        NBTTagList list = stackTag.getCompoundTag(TAG).getTagList(ITEMS, Constants.NBT.TAG_COMPOUND);
        Set<Integer> taken = new HashSet<Integer>();
        int scanned = Math.min(list.tagCount(), MAX_SCANNED);
        for (int index = 0; index < scanned && taken.size() < slots; index++) {
            NBTTagCompound entry = entry(list.getCompoundTagAt(index), slots, items);
            if (entry != null && taken.add(Integer.valueOf(entry.getByte("Slot") & 255))) {
                kept.appendTag(entry);
            }
        }
        return kept;
    }

    public static NBTTagCompound write(NBTTagCompound stackTag, NBTTagList items) {
        NBTTagCompound tag = stackTag == null ? new NBTTagCompound() : stackTag;
        if (items == null || items.tagCount() == 0) {
            tag.removeTag(TAG);
            return tag;
        }
        NBTTagCompound contents = new NBTTagCompound();
        contents.setTag(ITEMS, items.copy());
        tag.setTag(TAG, contents);
        return tag;
    }

    private static NBTTagCompound entry(NBTTagCompound raw, int slots, Items items) {
        if (raw == null || !raw.hasKey("Slot", Constants.NBT.TAG_ANY_NUMERIC)
                || !raw.hasKey("id", Constants.NBT.TAG_ANY_NUMERIC)
                || !raw.hasKey("Count", Constants.NBT.TAG_ANY_NUMERIC)) {
            return null;
        }
        int slot = raw.getByte("Slot") & 255;
        int id = raw.getShort("id");
        int count = raw.getByte("Count");
        int damage = raw.hasKey("Damage", Constants.NBT.TAG_ANY_NUMERIC) ? raw.getShort("Damage") : 0;
        if (slot >= slots || id <= 0 || count < 1 || damage < 0) {
            return null;
        }
        int limit = Math.min(MAX_COUNT, items.stackLimit(id, damage));
        if (limit <= 0) {
            return null;
        }
        NBTTagCompound tag = null;
        if (raw.hasKey("tag")) {
            if (!raw.hasKey("tag", Constants.NBT.TAG_COMPOUND)) {
                return null;
            }
            tag = raw.getCompoundTag("tag");
            if (!VesselRules.mayHold(items.isVessel(id), holdsItems(tag))) {
                return null;
            }
        }
        NBTTagCompound entry = new NBTTagCompound();
        entry.setByte("Slot", (byte) slot);
        entry.setShort("id", (short) id);
        entry.setByte("Count", (byte) Math.min(count, limit));
        entry.setShort("Damage", (short) damage);
        if (tag != null) {
            entry.setTag("tag", tag.copy());
        }
        return entry;
    }
}
