package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.storage.NbtTags;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldSavedData;

// Saved from snapshots on stop, since the bridge switches to empty stores before the last save.
// Dirty while the store's revision differs from the last write.
public final class DiscordMessageLinkWorldData extends WorldSavedData {

    public static final String DATA_NAME = "losttales_discord_links";

    private final List<DiscordMessageLinks.SavedLink> restored =
            new ArrayList<DiscordMessageLinks.SavedLink>();
    private final List<DiscordTopicMemory.SavedTopic> restoredTopics =
            new ArrayList<DiscordTopicMemory.SavedTopic>();
    private final List<NBTTagCompound> quarantinedEntries =
            new ArrayList<NBTTagCompound>();
    private DiscordMessageLinks attached;
    private long writtenRevision;
    private List<DiscordMessageLinks.SavedLink> held;
    private DiscordTopicMemory attachedTopics;
    private long writtenTopicRevision;
    private List<DiscordTopicMemory.SavedTopic> heldTopics;

    private boolean readOnlyForNewerVersion;
    private int unsupportedDataVersion = -1;
    private NBTTagCompound preservedNewerData;

    public DiscordMessageLinkWorldData(String name) {
        super(name);
    }

    @Override
    public synchronized void readFromNBT(NBTTagCompound compound) {
        this.restored.clear();
        this.restoredTopics.clear();
        this.quarantinedEntries.clear();
        this.attached = null;
        this.held = null;
        this.attachedTopics = null;
        this.heldTopics = null;
        this.readOnlyForNewerVersion = false;
        this.unsupportedDataVersion = -1;
        this.preservedNewerData = null;

        DiscordMessageLinkNbtCodec.ReadResult result =
                DiscordMessageLinkNbtCodec.read(compound);
        if (result.isReadOnly()) {
            this.readOnlyForNewerVersion = true;
            this.unsupportedDataVersion = result.getUnsupportedVersion();
            this.preservedNewerData = result.getOriginalDataCopy();
            return;
        }
        this.restored.addAll(result.getEntries());
        this.restoredTopics.addAll(result.getTopics());
        this.quarantinedEntries.addAll(result.getQuarantineEntriesCopy());
        if (result.wasRepaired()) {
            markDirty();
        }
    }

    @Override
    public synchronized void writeToNBT(NBTTagCompound compound) {
        if (this.readOnlyForNewerVersion) {
            if (this.preservedNewerData != null) {
                NbtTags.copyContents(this.preservedNewerData, compound);
            }
            return;
        }
        List<DiscordMessageLinks.SavedLink> links;
        if (this.held != null) {
            links = this.held;
        } else if (this.attached != null) {
            DiscordMessageLinks.Snapshot snapshot = this.attached.snapshot();
            links = snapshot.links;
            this.writtenRevision = snapshot.revision;
        } else {
            links = this.restored;
        }
        List<DiscordTopicMemory.SavedTopic> topics;
        if (this.heldTopics != null) {
            topics = this.heldTopics;
        } else if (this.attachedTopics != null) {
            DiscordTopicMemory.Snapshot snapshot = this.attachedTopics.snapshot();
            topics = snapshot.topics;
            this.writtenTopicRevision = snapshot.revision;
        } else {
            topics = this.restoredTopics;
        }
        DiscordMessageLinkNbtCodec.write(compound, links, topics, this.quarantinedEntries);
    }

    @Override
    public synchronized boolean isDirty() {
        return super.isDirty() || (this.attached != null
                && this.attached.revision() != this.writtenRevision)
                || (this.attachedTopics != null
                        && this.attachedTopics.revision() != this.writtenTopicRevision);
    }

    synchronized List<DiscordMessageLinks.SavedLink> restoredLinks() {
        return Collections.unmodifiableList(
                new ArrayList<DiscordMessageLinks.SavedLink>(this.restored));
    }

    synchronized List<DiscordTopicMemory.SavedTopic> restoredTopics() {
        return Collections.unmodifiableList(
                new ArrayList<DiscordTopicMemory.SavedTopic>(this.restoredTopics));
    }

    synchronized void attach(DiscordMessageLinks live, boolean changed) {
        if (this.readOnlyForNewerVersion) {
            throw new IllegalStateException(
                    "Discord message links in this save are read-only (version "
                            + this.unsupportedDataVersion + ")");
        }
        if (live == null) {
            return;
        }
        this.attached = live;
        this.held = null;
        this.restored.clear();
        this.writtenRevision = live.revision();
        if (changed) {
            markDirty();
        }
    }

    synchronized void attachTopics(DiscordTopicMemory live) {
        if (this.readOnlyForNewerVersion) {
            throw new IllegalStateException(
                    "Discord topics in this save are read-only (version "
                            + this.unsupportedDataVersion + ")");
        }
        if (live == null) {
            return;
        }
        this.attachedTopics = live;
        this.heldTopics = null;
        this.restoredTopics.clear();
        this.writtenTopicRevision = live.revision();
    }

    synchronized void detach() {
        boolean changed = false;
        if (this.attached != null) {
            DiscordMessageLinks.Snapshot snapshot = this.attached.snapshot();
            changed = snapshot.revision != this.writtenRevision;
            this.held = snapshot.links;
            this.attached = null;
        }
        if (this.attachedTopics != null) {
            DiscordTopicMemory.Snapshot snapshot = this.attachedTopics.snapshot();
            changed |= snapshot.revision != this.writtenTopicRevision;
            this.heldTopics = snapshot.topics;
            this.attachedTopics = null;
        }
        if (changed) {
            markDirty();
        }
    }

    public synchronized boolean isReadOnlyForNewerVersion() {
        return this.readOnlyForNewerVersion;
    }

    public synchronized int getUnsupportedDataVersion() {
        return this.unsupportedDataVersion;
    }

    public synchronized int getQuarantinedEntryCount() {
        return this.quarantinedEntries.size();
    }
}
