package com.ninuna.losttales.mapmarker;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

// Parts come in order. The first part of a newer snapshot starts it and drops an unfinished one.
// The whole snapshot comes out only with its last part, so markers change all at once. Cleared when
// the client leaves.
public final class LostTalesMapMarkerSnapshotAssembly {
    private boolean seen;
    private int sequence;
    private int total;
    private int received;
    private List<LostTalesMapMarkerDefinition> collected;

    public synchronized List<LostTalesMapMarkerDefinition> accept(
            int partSequence, int index, int partTotal,
            Collection<LostTalesMapMarkerDefinition> markers) {
        if (this.seen && isOlder(partSequence, this.sequence)) {
            return null;
        }
        if (index < 0 || partTotal < 1 || index >= partTotal) {
            drop(partSequence);
            return null;
        }
        if (index == 0) {
            if (this.seen && partSequence == this.sequence) {
                drop(partSequence);
                return null;
            }
            this.seen = true;
            this.sequence = partSequence;
            this.total = partTotal;
            this.received = 0;
            this.collected = new ArrayList<LostTalesMapMarkerDefinition>();
        } else if (this.collected == null || partSequence != this.sequence
                || partTotal != this.total || index != this.received) {
            drop(partSequence);
            return null;
        }
        if (markers != null) {
            this.collected.addAll(markers);
        }
        this.received++;
        if (this.received < this.total) {
            return null;
        }
        List<LostTalesMapMarkerDefinition> whole =
                Collections.unmodifiableList(this.collected);
        this.collected = null;
        return whole;
    }

    public synchronized boolean isCollecting() {
        return this.collected != null;
    }

    public synchronized void clear() {
        this.seen = false;
        this.sequence = 0;
        this.total = 0;
        this.received = 0;
        this.collected = null;
    }

    private void drop(int partSequence) {
        this.collected = null;
        this.seen = true;
        this.sequence = partSequence;
    }

    private static boolean isOlder(int candidate, int reference) {
        return candidate - reference < 0;
    }
}
