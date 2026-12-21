package com.ninuna.losttales.config.client;

import com.ninuna.losttales.config.server.ServerConfigApplyResult;
import com.ninuna.losttales.config.server.ServerConfigEntry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ClientServerConfigCache {

    private static List<ServerConfigEntry> snapshot = Collections.emptyList();
    private static int snapshotSequence;
    private static ServerConfigApplyResult result;
    private static int resultSequence;

    private ClientServerConfigCache() {}

    public static synchronized void acceptSnapshot(List<ServerConfigEntry> entries) {
        snapshot = Collections.unmodifiableList(new ArrayList<ServerConfigEntry>(
                entries == null ? Collections.<ServerConfigEntry>emptyList() : entries));
        snapshotSequence++;
    }

    public static synchronized void acceptResult(ServerConfigApplyResult applied) {
        result = applied;
        resultSequence++;
    }

    public static synchronized List<ServerConfigEntry> getSnapshot() {
        return snapshot;
    }

    public static synchronized int getSnapshotSequence() {
        return snapshotSequence;
    }

    public static synchronized ServerConfigApplyResult getResult() {
        return result;
    }

    public static synchronized int getResultSequence() {
        return resultSequence;
    }

    public static synchronized void clear() {
        snapshot = Collections.emptyList();
        snapshotSequence = 0;
        result = null;
        resultSequence = 0;
    }
}
