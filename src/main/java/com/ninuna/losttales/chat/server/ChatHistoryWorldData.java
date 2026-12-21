package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.chat.ChatConsoleEvent;
import com.ninuna.losttales.storage.NbtTags;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldSavedData;

// Writes from snapshots on stop, since the live stores are cleared before the last save.
public final class ChatHistoryWorldData extends WorldSavedData {

    public static final String DATA_NAME = "losttales_chat_history";

    private final List<ChatHistory.Entry> restored =
            new ArrayList<ChatHistory.Entry>();
    private final List<ChatConsoleEvent> restoredEvents =
            new ArrayList<ChatConsoleEvent>();
    private final List<NBTTagCompound> quarantinedEntries =
            new ArrayList<NBTTagCompound>();
    private final Map<Long, ChatReactions> restoredReactions =
            new HashMap<Long, ChatReactions>();
    private List<ChatHistory.Entry> held;
    private List<ChatConsoleEvent> heldEvents;
    private Map<Long, ChatReactions> heldReactions;

    private boolean readOnlyForNewerVersion;
    private int unsupportedDataVersion = -1;
    private NBTTagCompound preservedNewerData;

    public ChatHistoryWorldData(String name) {
        super(name);
    }

    @Override
    public synchronized void readFromNBT(NBTTagCompound compound) {
        this.restored.clear();
        this.restoredEvents.clear();
        this.restoredReactions.clear();
        this.quarantinedEntries.clear();
        this.held = null;
        this.heldEvents = null;
        this.heldReactions = null;
        this.readOnlyForNewerVersion = false;
        this.unsupportedDataVersion = -1;
        this.preservedNewerData = null;

        ChatHistoryNbtCodec.ReadResult result = ChatHistoryNbtCodec.read(compound);
        if (result.isReadOnly()) {
            this.readOnlyForNewerVersion = true;
            this.unsupportedDataVersion = result.getUnsupportedVersion();
            this.preservedNewerData = result.getOriginalDataCopy();
            return;
        }
        this.restored.addAll(result.getEntries());
        this.restoredEvents.addAll(result.getConsoleEvents());
        this.restoredReactions.putAll(result.getConsoleReactions());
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
        ChatHistoryNbtCodec.write(compound,
                this.held != null ? this.held : ChatHistory.snapshot(),
                this.heldEvents != null ? this.heldEvents
                        : ChatConsoleStream.snapshot(),
                this.heldReactions != null ? this.heldReactions
                        : ChatConsoleStream.reactionsSnapshot(),
                this.quarantinedEntries);
    }

    public synchronized List<ChatHistory.Entry> takeRestored() {
        List<ChatHistory.Entry> entries =
                new ArrayList<ChatHistory.Entry>(this.restored);
        this.restored.clear();
        return Collections.unmodifiableList(entries);
    }

    public synchronized List<ChatConsoleEvent> takeRestoredEvents() {
        List<ChatConsoleEvent> events =
                new ArrayList<ChatConsoleEvent>(this.restoredEvents);
        this.restoredEvents.clear();
        return Collections.unmodifiableList(events);
    }

    public synchronized Map<Long, ChatReactions> takeRestoredEventReactions() {
        Map<Long, ChatReactions> reactions =
                new HashMap<Long, ChatReactions>(this.restoredReactions);
        this.restoredReactions.clear();
        return reactions;
    }

    public synchronized void hold(List<ChatHistory.Entry> snapshot,
                                  List<ChatConsoleEvent> events,
                                  Map<Long, ChatReactions> reactions) {
        this.held = snapshot == null ? null
                : new ArrayList<ChatHistory.Entry>(snapshot);
        this.heldEvents = events == null ? null
                : new ArrayList<ChatConsoleEvent>(events);
        this.heldReactions = reactions == null ? null
                : new HashMap<Long, ChatReactions>(reactions);
        markDirty();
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
