package com.ninuna.losttales.mapmarker;

import com.ninuna.losttales.network.packet.LostTalesMapMarkerSnapshotPacket;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;

final class LostTalesMapMarkerSnapshotOutbox {
    interface Sender {
        boolean send(UUID playerId, LostTalesMapMarkerSnapshotPacket part);
    }

    private final LinkedHashMap<UUID, ArrayDeque<LostTalesMapMarkerSnapshotPacket>>
            waiting = new LinkedHashMap<UUID,
                    ArrayDeque<LostTalesMapMarkerSnapshotPacket>>();

    synchronized void queue(UUID playerId,
                            Collection<LostTalesMapMarkerSnapshotPacket> parts) {
        if (playerId == null) {
            return;
        }
        this.waiting.remove(playerId);
        if (parts != null && !parts.isEmpty()) {
            this.waiting.put(playerId,
                    new ArrayDeque<LostTalesMapMarkerSnapshotPacket>(parts));
        }
    }

    synchronized int send(int byteBudget, Sender sender) {
        int sent = 0;
        int bytes = 0;
        while (!this.waiting.isEmpty() && (sent == 0 || bytes < byteBudget)) {
            List<UUID> round = new ArrayList<UUID>(this.waiting.keySet());
            for (UUID playerId : round) {
                if (sent > 0 && bytes >= byteBudget) {
                    break;
                }
                ArrayDeque<LostTalesMapMarkerSnapshotPacket> parts =
                        this.waiting.remove(playerId);
                LostTalesMapMarkerSnapshotPacket part = parts.poll();
                if (part == null || !sender.send(playerId, part)) {
                    continue;
                }
                sent++;
                bytes += part.measuredBytes();
                if (!parts.isEmpty()) {
                    this.waiting.put(playerId, parts);
                }
            }
        }
        return sent;
    }

    synchronized int waitingParts(UUID playerId) {
        ArrayDeque<LostTalesMapMarkerSnapshotPacket> parts =
                this.waiting.get(playerId);
        return parts == null ? 0 : parts.size();
    }

    synchronized boolean isEmpty() {
        return this.waiting.isEmpty();
    }

    synchronized void clear() {
        this.waiting.clear();
    }
}
