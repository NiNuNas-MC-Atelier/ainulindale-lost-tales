package com.ninuna.losttales.client.mapmarker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class LostTalesMapGroupFocus {
    static final float ZOOM_SEARCH_STEP = 0.05F;
    // Arriving right on the threshold would let rounding regroup them.
    static final float ZOOM_TOLERANCE = 0.15F;

    private LostTalesMapGroupFocus() {
    }

    static float separatingZoomExponent(
            List<LostTalesMapMarkerGrouping.Entry> members,
            float currentZoomExp, float maxZoomExp,
            float centerX, float centerY) {
        if (members == null || members.size() <= 1
                || !(maxZoomExp > currentZoomExp)) {
            return currentZoomExp;
        }
        int steps = (int)Math.ceil(
                (maxZoomExp - currentZoomExp) / ZOOM_SEARCH_STEP);
        for (int step = 1; step <= steps; step++) {
            float zoomExp = Math.min(maxZoomExp,
                    currentZoomExp + step * ZOOM_SEARCH_STEP);
            if (isFullySeparated(members, centerX, centerY,
                    (float)Math.pow(2.0D, zoomExp - currentZoomExp))) {
                return Math.min(maxZoomExp, zoomExp + ZOOM_TOLERANCE);
            }
        }
        return maxZoomExp;
    }

    private static boolean isFullySeparated(
            List<LostTalesMapMarkerGrouping.Entry> members,
            float centerX, float centerY, float factor) {
        List<LostTalesMapMarkerGrouping.Entry> scaled =
                new ArrayList<LostTalesMapMarkerGrouping.Entry>(
                        members.size());
        for (LostTalesMapMarkerGrouping.Entry member : members) {
            scaled.add(LostTalesMapMarkerGrouping.scaledAbout(
                    member, centerX, centerY, factor));
        }
        return LostTalesMapMarkerGrouping.group(scaled,
                Collections.<String, String>emptyMap())
                .getGroups().size() == scaled.size();
    }
}
