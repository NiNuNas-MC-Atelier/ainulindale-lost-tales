package com.ninuna.losttales.chat.moderation;

import com.ninuna.losttales.storage.NbtTags;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldSavedData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Expired mutes are dropped when checked, so no tick scans the list.
public final class ChatMuteWorldData extends WorldSavedData {

    public static final String DATA_NAME = "losttales_chat_mutes";

    private final Map<UUID, ChatMuteEntry> mutesByAccount =
            new LinkedHashMap<UUID, ChatMuteEntry>();
    private final List<NBTTagCompound> quarantinedEntries =
            new ArrayList<NBTTagCompound>();

    private boolean readOnlyForNewerVersion;
    private int unsupportedDataVersion = -1;
    private NBTTagCompound preservedNewerData;

    public ChatMuteWorldData(String name) {
        super(name);
    }

    @Override
    public synchronized void readFromNBT(NBTTagCompound compound) {
        this.mutesByAccount.clear();
        this.quarantinedEntries.clear();
        this.readOnlyForNewerVersion = false;
        this.unsupportedDataVersion = -1;
        this.preservedNewerData = null;

        ChatMuteNbtCodec.ReadResult result = ChatMuteNbtCodec.read(compound);
        if (result.isReadOnly()) {
            this.readOnlyForNewerVersion = true;
            this.unsupportedDataVersion = result.getUnsupportedVersion();
            this.preservedNewerData = result.getOriginalDataCopy();
            return;
        }
        this.mutesByAccount.putAll(result.getMutes());
        this.quarantinedEntries.addAll(result.getQuarantineEntriesCopy());
        if (result.wasRepaired()) {
            markDirty();
        }
    }

    @Override
    public synchronized void writeToNBT(NBTTagCompound compound) {
        if (this.readOnlyForNewerVersion && this.preservedNewerData != null) {
            NbtTags.copyContents(this.preservedNewerData, compound);
            return;
        }
        ChatMuteNbtCodec.write(compound, this.mutesByAccount.values(),
                this.quarantinedEntries);
    }

    public synchronized boolean isReadOnlyForNewerVersion() {
        return this.readOnlyForNewerVersion;
    }

    public synchronized int getUnsupportedDataVersion() {
        return this.unsupportedDataVersion;
    }

    public synchronized ChatMuteEntry getActiveMute(UUID accountId,
                                                    long nowMillis) {
        if (accountId == null || this.readOnlyForNewerVersion) {
            return null;
        }
        ChatMuteEntry mute = this.mutesByAccount.get(accountId);
        if (mute == null) {
            return null;
        }
        if (mute.isExpired(nowMillis)) {
            this.mutesByAccount.remove(accountId);
            markDirty();
            return null;
        }
        return mute;
    }

    public synchronized List<ChatMuteEntry> getActiveMutes(long nowMillis) {
        if (this.readOnlyForNewerVersion) {
            return Collections.emptyList();
        }
        boolean dropped = false;
        Iterator<ChatMuteEntry> entries =
                this.mutesByAccount.values().iterator();
        while (entries.hasNext()) {
            if (entries.next().isExpired(nowMillis)) {
                entries.remove();
                dropped = true;
            }
        }
        if (dropped) {
            markDirty();
        }
        return Collections.unmodifiableList(
                new ArrayList<ChatMuteEntry>(this.mutesByAccount.values()));
    }

    public synchronized boolean mute(ChatMuteEntry entry) {
        ensureWritable();
        if (entry == null) {
            throw new IllegalArgumentException("entry must not be null");
        }
        if (!this.mutesByAccount.containsKey(entry.getAccountId())
                && this.mutesByAccount.size() >= ChatMuteNbtCodec.MAX_MUTES) {
            return false;
        }
        this.mutesByAccount.put(entry.getAccountId(), entry);
        markDirty();
        return true;
    }

    public synchronized ChatMuteEntry unmute(UUID accountId) {
        ensureWritable();
        ChatMuteEntry removed = accountId == null ? null
                : this.mutesByAccount.remove(accountId);
        if (removed != null) {
            markDirty();
        }
        return removed;
    }

    public synchronized ChatMuteEntry find(UUID accountId) {
        return accountId == null ? null : this.mutesByAccount.get(accountId);
    }

    public synchronized ChatMuteEntry findByName(String accountName) {
        String wanted = accountName == null ? "" : accountName.trim();
        if (wanted.length() == 0) {
            return null;
        }
        for (ChatMuteEntry mute : this.mutesByAccount.values()) {
            if (wanted.equalsIgnoreCase(mute.getAccountName())) {
                return mute;
            }
        }
        return null;
    }

    private void ensureWritable() {
        if (this.readOnlyForNewerVersion) {
            throw new IllegalStateException(
                    "Chat mute data is read-only because it uses unsupported version "
                            + this.unsupportedDataVersion);
        }
    }
}
