package com.ninuna.losttales.client.mapmarker;

import com.ninuna.losttales.client.mapmarker.LostTalesLotrMapMarkerIconOverlay
        .FastTravelCandidate;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

// The order is fixed when the popup opens, otherwise the arrow keys would make no sense. Ties are
// sorted by key, so the order is the same everywhere.
@SideOnly(Side.CLIENT)
final class LostTalesMapFastTravelCycle {
    private final List<FastTravelCandidate> candidates;
    private int index;

    private LostTalesMapFastTravelCycle(
            List<FastTravelCandidate> candidates, int index) {
        this.candidates = candidates;
        this.index = index;
    }

    static LostTalesMapFastTravelCycle around(
            List<FastTravelCandidate> candidates,
            double anchorX, double anchorZ, String anchorKey) {
        ArrayList<FastTravelCandidate> ordered =
                new ArrayList<FastTravelCandidate>();
        if (candidates != null) {
            for (FastTravelCandidate candidate : candidates) {
                if (candidate != null) {
                    ordered.add(candidate);
                }
            }
        }
        Collections.sort(ordered, new ByDistance(anchorX, anchorZ));
        return new LostTalesMapFastTravelCycle(
                Collections.unmodifiableList(ordered),
                indexOfKey(ordered, anchorKey));
    }

    private static int indexOfKey(
            List<FastTravelCandidate> ordered, String key) {
        if (key == null) {
            return -1;
        }
        for (int position = 0; position < ordered.size(); position++) {
            if (key.equals(ordered.get(position).getKey())) {
                return position;
            }
        }
        return -1;
    }

    boolean hasAlternatives() {
        return this.candidates.size() > 1;
    }

    FastTravelCandidate step(int direction) {
        int count = this.candidates.size();
        if (count == 0 || direction == 0) {
            return null;
        }
        int forward = direction > 0 ? 1 : -1;
        int from = this.index < 0
                ? (forward > 0 ? -1 : 0) : this.index;
        for (int taken = 1; taken <= count; taken++) {
            int position = Math.floorMod(from + forward * taken, count);
            if (position == this.index) {
                break;
            }
            FastTravelCandidate candidate = this.candidates.get(position);
            if (candidate.isStillEligible()) {
                this.index = position;
                return candidate;
            }
        }
        return null;
    }

    private static final class ByDistance
            implements Comparator<FastTravelCandidate> {
        private final double anchorX;
        private final double anchorZ;

        private ByDistance(double anchorX, double anchorZ) {
            this.anchorX = anchorX;
            this.anchorZ = anchorZ;
        }

        @Override
        public int compare(
                FastTravelCandidate first, FastTravelCandidate second) {
            int byDistance = Double.compare(
                    distanceSq(first), distanceSq(second));
            return byDistance != 0
                    ? byDistance
                    : first.getKey().compareTo(second.getKey());
        }

        private double distanceSq(FastTravelCandidate candidate) {
            double deltaX = candidate.getWorldX() - this.anchorX;
            double deltaZ = candidate.getWorldZ() - this.anchorZ;
            return deltaX * deltaX + deltaZ * deltaZ;
        }
    }
}
