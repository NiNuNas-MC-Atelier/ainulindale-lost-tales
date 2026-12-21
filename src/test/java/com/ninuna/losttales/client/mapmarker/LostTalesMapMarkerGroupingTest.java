package com.ninuna.losttales.client.mapmarker;

import com.ninuna.losttales.gui.hud.compass.marker.LostTalesCompassMarkerIcon;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

import static com.ninuna.losttales.client.mapmarker
        .LostTalesMapMarkerGrouping.GroupingCategory.LOCATION;
import static com.ninuna.losttales.client.mapmarker
        .LostTalesMapMarkerGrouping.GroupingCategory.FELLOWSHIP;
import static com.ninuna.losttales.client.mapmarker
        .LostTalesMapMarkerGrouping.GroupingCategory.QUEST;
import static com.ninuna.losttales.client.mapmarker
        .LostTalesMapMarkerGrouping.GroupingCategory.UNKNOWN;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public final class LostTalesMapMarkerGroupingTest {
    private static final float ICON_HALF_EXTENT = 6.5F;

    @Test
    public void overlapRatioUsesTheSmallerVisibleArea() {
        assertEquals(1.0F, LostTalesMapMarkerGrouping.overlapRatio(
                0, 0, 10, 10, 0, 0, 10, 10), 0.0001F);
        assertEquals(1.0F, LostTalesMapMarkerGrouping.overlapRatio(
                0, 0, 20, 10, 10, 0, 20, 10), 0.0001F);
        assertEquals(0.5F, LostTalesMapMarkerGrouping.overlapRatio(
                0, 0, 20, 10, 15, 0, 25, 10), 0.0001F);
        assertEquals(0.0F, LostTalesMapMarkerGrouping.overlapRatio(
                0, 0, 10, 10, 10, 0, 20, 10), 0.0001F);
        assertEquals(0.0F, LostTalesMapMarkerGrouping.overlapRatio(
                0, 0, 10, 10, 40, 40, 50, 50), 0.0001F);
    }

    @Test
    public void markersJoinWhenOneCoversAQuarterOfTheOther() {
        assertEquals(1, group(fresh(),
                icon("losttales:a", "A", 10, 0.0F, 0.0F),
                icon("losttales:b", "B", 5, 10.0F, 0.0F))
                .getGroups().size());
        assertEquals(2, group(fresh(),
                icon("losttales:a", "A", 10, 0.0F, 0.0F),
                icon("losttales:b", "B", 5, 11.0F, 0.0F))
                .getGroups().size());
    }

    @Test
    public void hysteresisKeepsMarkersTogetherBelowTheJoinThreshold() {
        Map<String, String> grouped = group(fresh(),
                icon("losttales:a", "A", 10, 0.0F, 0.0F),
                icon("losttales:b", "B", 5, 10.0F, 0.0F))
                .getMembership();

        assertEquals(1, group(grouped,
                icon("losttales:a", "A", 10, 0.0F, 0.0F),
                icon("losttales:b", "B", 5, 10.7F, 0.0F))
                .getGroups().size());
        assertEquals(2, group(grouped,
                icon("losttales:a", "A", 10, 0.0F, 0.0F),
                icon("losttales:b", "B", 5, 11.0F, 0.0F))
                .getGroups().size());
    }

    @Test
    public void aReleasedMemberNeverRejoinsTheGroupItJustLeft() {
        Map<String, String> grouped = group(fresh(),
                icon("losttales:a", "A", 10, 0.0F, 0.0F),
                icon("losttales:b", "B", 5, 10.0F, 0.0F))
                .getMembership();
        LostTalesMapMarkerGrouping.Result released = group(grouped,
                icon("losttales:a", "A", 10, 0.0F, 0.0F),
                icon("losttales:b", "B", 5, 11.0F, 0.0F));

        assertEquals(2, released.getGroups().size());
        assertEquals(0, released.getMembership().size());
    }

    @Test
    public void aMarkerMovesStraightFromOneGroupToAnother() {
        Map<String, String> previous = new HashMap<String, String>();
        previous.put("losttales:a", "losttales:a");
        previous.put("losttales:b", "losttales:a");

        // B is drawn on top of A but really sits on C, so zooming in hands it to C.
        LostTalesMapMarkerGrouping.Result result = group(previous,
                icon("losttales:a", "A", 30, 0.0F, 0.0F),
                icon("losttales:b", "B", 20, 100.0F, 0.0F),
                icon("losttales:c", "C", 10, 100.0F, 0.0F));

        assertEquals(2, result.getGroups().size());
        assertEquals("losttales:b",
                result.getMembership().get("losttales:b"));
        assertEquals("losttales:b",
                result.getMembership().get("losttales:c"));
        assertNull(result.getMembership().get("losttales:a"));
    }

    @Test
    public void groupingFollowsMarkerPositionsNotTheDrawnFan() {
        // The fan is cosmetic. A companion must not extend a stack's reach.
        LostTalesMapMarkerGrouping.Result withCompanion = group(fresh(),
                icon("losttales:a", "A", 30, 0.0F, 0.0F),
                icon("losttales:b", "B", 20, 2.0F, 0.0F),
                icon("losttales:d", "D", 10, -12.0F, 0.0F));

        assertEquals(2, withCompanion.getGroups().size());
        assertEquals(2, withCompanion.getGroups().get(0).size());

        assertEquals(1, group(fresh(),
                icon("losttales:a", "A", 30, 0.0F, 0.0F),
                icon("losttales:b", "B", 20, 4.0F, -2.0F))
                .getGroups().size());
    }

    @Test
    public void neighboursInALineDoNotCollapseOntoOneEnd() {
        // A touches B and B touches C, but A and C are far apart. C must not be pulled to A through
        // B.
        LostTalesMapMarkerGrouping.Result result = group(fresh(),
                icon("losttales:a", "A", 30, 0.0F, 0.0F),
                icon("losttales:b", "B", 20, 10.0F, 0.0F),
                icon("losttales:c", "C", 10, 20.0F, 0.0F));

        assertEquals(describe(result), 2, result.getGroups().size());
        assertEquals(2, result.getGroups().get(0).size());
        assertEquals(1, result.getGroups().get(1).size());
    }

    @Test
    public void aMarkerLeavesWhenItLosesTheMarkerThatAdmittedIt() {
        LostTalesMapMarkerGrouping.Result result = group(
                stackedAs("losttales:a", "losttales:b", "losttales:c"),
                icon("losttales:a", "A", 30, 0.0F, 0.0F),
                icon("losttales:b", "B", 20, 10.0F, 0.0F),
                icon("losttales:c", "C", 10, 20.0F, 0.0F));

        assertEquals(describe(result), 2, result.getGroups().size());
        assertEquals("losttales:a",
                result.getMembership().get("losttales:b"));
        assertNull(result.getMembership().get("losttales:c"));
    }

    @Test
    public void aMarkerHeldByAMemberLeavesOnlyWhenItLosesThatMember() {
        LostTalesMapMarkerGrouping.Result held = group(
                chainedFrom("losttales:a", "losttales:b", "losttales:c"),
                icon("losttales:a", "A", 30, 0.0F, 0.0F),
                icon("losttales:b", "B", 20, 10.0F, 0.0F),
                icon("losttales:c", "C", 10, 20.0F, 0.0F));
        assertEquals(describe(held), 1, held.getGroups().size());
        assertEquals(3, held.getGroups().get(0).size());

        LostTalesMapMarkerGrouping.Result parted = group(
                chainedFrom("losttales:a", "losttales:b", "losttales:c"),
                icon("losttales:a", "A", 30, 0.0F, 0.0F),
                icon("losttales:b", "B", 20, 12.0F, 0.0F),
                icon("losttales:c", "C", 10, 22.0F, 0.0F));

        assertEquals(describe(parted), 2, parted.getGroups().size());
        assertEquals("B took C with it", "losttales:b",
                parted.getMembership().get("losttales:c"));
        assertNull(parted.getMembership().get("losttales:a"));
    }

    @Test
    public void aMarkerBetweenTwoGroupsJoinsTheOneItSitsOn() {
        // M barely touches A and is almost on top of B, so it goes to B even though A is more
        // relevant.
        LostTalesMapMarkerGrouping.Result result = group(fresh(),
                icon("losttales:a", "A", 30, 0.0F, 0.0F),
                icon("losttales:b", "B", 20, 12.0F, 0.0F),
                icon("losttales:m", "M", 1, 10.0F, 0.0F));

        assertEquals(2, result.getGroups().size());
        assertEquals("losttales:b",
                result.getMembership().get("losttales:m"));
    }

    @Test
    public void everyMemberOfAGroupIsReleasedTogether() {
        // Both are the same distance from the leader, so they let go on the same frame.
        Map<String, String> grouped = group(fresh(),
                icon("losttales:a", "A", 30, 0.0F, 0.0F),
                icon("losttales:b", "B", 20, 10.0F, 0.0F),
                icon("losttales:c", "C", 10, -10.0F, 0.0F))
                .getMembership();
        assertEquals(3, grouped.size());

        LostTalesMapMarkerGrouping.Result released = group(grouped,
                icon("losttales:a", "A", 30, 0.0F, 0.0F),
                icon("losttales:b", "B", 20, 11.0F, 0.0F),
                icon("losttales:c", "C", 10, -11.0F, 0.0F));

        assertEquals(3, released.getGroups().size());
        assertEquals(0, released.getMembership().size());
    }

    @Test
    public void aMarkerBeyondTheChainStaysOnItsOwn() {
        LostTalesMapMarkerGrouping.Result result = group(fresh(),
                icon("losttales:a", "A", 10, 0.0F, 0.0F),
                icon("losttales:b", "B", 5, 5.0F, 0.0F),
                icon("losttales:c", "C", 0, 20.0F, 0.0F));

        assertEquals(2, result.getGroups().size());
        assertEquals(2, result.getGroups().get(0).size());
        assertEquals(1, result.getGroups().get(1).size());
    }



    @Test
    public void condensedCountOnlyCoversMembersTheFanCannotDraw() {
        LostTalesMapMarkerGrouping.Result stack = group(fresh(),
                icon("losttales:a", "A", 50, 0.0F, 0.0F),
                icon("losttales:b", "B", 40, 0.0F, 0.0F),
                icon("losttales:c", "C", 30, 0.0F, 0.0F),
                icon("losttales:d", "D", 20, 0.0F, 0.0F),
                icon("losttales:e", "E", 10, 0.0F, 0.0F));
        LostTalesMapMarkerGrouping.Result fanOnly = group(fresh(),
                icon("losttales:a", "A", 50, 0.0F, 0.0F),
                icon("losttales:b", "B", 40, 0.0F, 0.0F),
                icon("losttales:c", "C", 30, 0.0F, 0.0F));

        assertEquals(5, stack.getGroups().get(0).size());
        assertEquals(2, stack.getGroups().get(0)
                .getCondensedMemberCount());
        assertEquals(0, fanOnly.getGroups().get(0)
                .getCondensedMemberCount());
    }

    @Test
    public void zoomingBackInUndoesExactlyWhatZoomingOutDid() {
        // One zoom step halves the distances and the next restores them, so out then in must land
        // on the same arrangement.
        LostTalesMapMarkerGrouping.Result apart = group(fresh(),
                icon("losttales:a", "A", 10, 0.0F, 0.0F),
                icon("losttales:b", "B", 5, 11.0F, 0.0F));
        LostTalesMapMarkerGrouping.Result together = group(
                apart.getMembership(),
                icon("losttales:a", "A", 10, 0.0F, 0.0F),
                icon("losttales:b", "B", 5, 10.0F, 0.0F));
        LostTalesMapMarkerGrouping.Result apartAgain = group(
                together.getMembership(),
                icon("losttales:a", "A", 10, 0.0F, 0.0F),
                icon("losttales:b", "B", 5, 11.0F, 0.0F));

        assertEquals(2, apart.getGroups().size());
        assertEquals(1, together.getGroups().size());
        assertEquals(describe(apart), describe(apartAgain));
    }

    @Test
    public void everyGroupSettlesInTheSameFrame() {
        Map<String, String> grouped = group(fresh(),
                icon("losttales:a", "A", 40, 0.0F, 0.0F),
                icon("losttales:b", "B", 30, 10.0F, 0.0F),
                icon("losttales:c", "C", 20, 100.0F, 0.0F),
                icon("losttales:d", "D", 10, 110.0F, 0.0F))
                .getMembership();
        assertEquals(4, grouped.size());

        LostTalesMapMarkerGrouping.Result separated = group(grouped,
                icon("losttales:a", "A", 40, 0.0F, 0.0F),
                icon("losttales:b", "B", 30, 11.0F, 0.0F),
                icon("losttales:c", "C", 20, 100.0F, 0.0F),
                icon("losttales:d", "D", 10, 111.0F, 0.0F));

        assertEquals(4, separated.getGroups().size());
        assertEquals(0, separated.getMembership().size());
    }

    @Test
    public void zoomingInPartitionsALargeStackIntoChildStacks() {
        Map<String, String> previous = new HashMap<String, String>();
        previous.put("losttales:a", "losttales:a");
        previous.put("losttales:b", "losttales:a");
        previous.put("losttales:c", "losttales:a");
        previous.put("losttales:d", "losttales:a");

        LostTalesMapMarkerGrouping.Result result = group(previous,
                icon("losttales:a", "A", 40, 0.0F, 0.0F),
                icon("losttales:b", "B", 30, 7.0F, 0.0F),
                icon("losttales:c", "C", 20, 40.0F, 0.0F),
                icon("losttales:d", "D", 10, 47.0F, 0.0F));

        assertEquals(2, result.getGroups().size());
        assertEquals(2, result.getGroups().get(0).size());
        assertEquals(2, result.getGroups().get(1).size());
        assertEquals("losttales:a",
                result.getMembership().get("losttales:b"));
        assertEquals("losttales:c",
                result.getMembership().get("losttales:d"));
    }

    @Test
    public void overlapUsesHigherRelevanceRepresentative() {
        LostTalesMapMarkerGrouping.Result result = group(fresh(),
                icon("losttales:low", "Low", 1, 0.0F, 0.0F),
                icon("losttales:high", "High", 10, 3.0F, 0.0F));

        assertEquals(1, result.getGroups().size());
        assertEquals(1, result.getGroups().get(0)
                .getRepresentativeIndex());
    }

    @Test
    public void equalRelevanceUsesNameThenStableId() {
        LostTalesMapMarkerGrouping.Result result = group(fresh(),
                icon("losttales:z", "Bree", 0, 0.0F, 0.0F),
                icon("losttales:b", "Aldburg", 0, 0.0F, 0.0F),
                icon("losttales:a", "Aldburg", 0, 0.0F, 0.0F));

        assertEquals(2, result.getGroups().get(0)
                .getRepresentativeIndex());
    }

    @Test
    public void mergedStacksChooseCompanionsByGlobalRelevance() {
        Map<String, String> previous = new HashMap<String, String>();
        previous.put("losttales:highest", "losttales:highest");
        previous.put("losttales:low", "losttales:highest");
        previous.put("losttales:second", "losttales:second");
        previous.put("losttales:third", "losttales:second");

        LostTalesMapMarkerGrouping.Result result =
                LostTalesMapMarkerGrouping.group(Arrays.asList(
                        icon("losttales:highest", "Highest", 30, 0.0F, 0.0F),
                        icon("losttales:low", "Low", 1, 2.0F, 0.0F),
                        icon("losttales:second", "Second", 20, 1.0F, 0.0F),
                        icon("losttales:third", "Third", 10, 3.0F, 0.0F)),
                        previous);
        LostTalesMapMarkerGrouping.Group group = result.getGroups().get(0);

        assertEquals(1, result.getGroups().size());
        assertEquals(-1, group.getCompanionSide(2));
        assertEquals(1, group.getCompanionSide(3));
        assertEquals(0, group.getCompanionSide(1));
    }

    @Test
    public void groupCompanionsUseTheNextTwoMostRelevantMarkers() {
        LostTalesMapMarkerGrouping.Result result = group(fresh(),
                icon("losttales:low", "Low", 1, 0.0F, 0.0F),
                icon("losttales:highest", "Highest", 30, 0.0F, 0.0F),
                icon("losttales:second", "Second", 20, 0.0F, 0.0F),
                icon("losttales:third", "Third", 10, 0.0F, 0.0F));
        LostTalesMapMarkerGrouping.Group group = result.getGroups().get(0);

        assertEquals(1, group.getRepresentativeIndex());
        assertEquals(-1, group.getCompanionSide(2));
        assertEquals(1, group.getCompanionSide(3));
        assertEquals(0, group.getCompanionSide(0));
    }

    @Test
    public void closeZoomCanForceEveryMarkerToRemainVisible() {
        LostTalesMapMarkerGrouping.Result result =
                LostTalesMapMarkerGrouping.ungroup(Arrays.asList(
                        icon("losttales:a", "A", 10, 0.0F, 0.0F),
                        icon("losttales:b", "B", 5, 0.0F, 0.0F)));

        assertEquals(2, result.getGroups().size());
        assertEquals(0, result.getMembership().size());
    }

    @Test
    public void renderOrderLeavesRelevanceAndAlphabeticalWinnerOnTop() {
        List<LostTalesMapMarkerGrouping.Entry> entries = Arrays.asList(
                icon("losttales:low", "Low", 0, 0.0F, 0.0F),
                icon("losttales:b", "Bree", 10, 400.0F, 0.0F),
                icon("losttales:a", "Aldburg", 10, 800.0F, 0.0F));
        LostTalesMapMarkerGrouping.Result result =
                LostTalesMapMarkerGrouping.ungroup(entries);

        assertEquals(Arrays.asList(
                        Integer.valueOf(0),
                        Integer.valueOf(1),
                        Integer.valueOf(2)),
                LostTalesMapMarkerGrouping.groupsBottomToTop(
                        entries, result.getGroups()));
    }

    @Test
    public void aStackIsRankedByItsMostRelevantMember() {
        List<LostTalesMapMarkerGrouping.Entry> entries = Arrays.asList(
                icon("losttales:x", "X", 50, 0.0F, 0.0F),
                icon("losttales:y", "Y", 40, 9.0F, 0.0F),
                icon("losttales:z", "Z", 30, 11.0F, 0.0F),
                icon("losttales:a", "A", 35, 400.0F, 0.0F));
        List<String> ids = Arrays.asList(
                "losttales:x", "losttales:y", "losttales:z", "losttales:a");
        LostTalesMapMarkerGrouping.Result result =
                LostTalesMapMarkerGrouping.group(entries, fresh());

        assertEquals(describe(result), "losttales:z",
                result.getMembership().get("losttales:y"));

        List<Integer> order = LostTalesMapMarkerGrouping.groupsBottomToTop(
                entries, result.getGroups());
        assertEquals("the stack must not sink below A", "losttales:a",
                leaderIdOf(ids, result, order.get(0)));
        assertEquals("losttales:z",
                leaderIdOf(ids, result, order.get(1)));
        assertEquals("losttales:x",
                leaderIdOf(ids, result, order.get(2)));
    }

    @Test
    public void everyMarkerBelongsToExactlyOneRenderEntry() {
        List<LostTalesMapMarkerGrouping.Entry> entries = Arrays.asList(
                icon("losttales:a", "A", 40, 0.0F, 0.0F),
                icon("losttales:b", "B", 30, 4.0F, 0.0F),
                icon("losttales:c", "C", 20, 400.0F, 0.0F),
                icon("losttales:d", "D", 10, 800.0F, 0.0F));
        LostTalesMapMarkerGrouping.Result result =
                LostTalesMapMarkerGrouping.group(entries, fresh());
        List<Integer> order = LostTalesMapMarkerGrouping.groupsBottomToTop(
                entries, result.getGroups());

        assertEquals(result.getGroups().size(), order.size());
        List<Integer> drawn = new ArrayList<Integer>();
        for (Integer entry : order) {
            drawn.addAll(result.getGroups().get(entry.intValue())
                    .getMemberIndices());
        }
        assertEquals(entries.size(), drawn.size());
        assertTrue(drawn.containsAll(Arrays.asList(
                Integer.valueOf(0), Integer.valueOf(1),
                Integer.valueOf(2), Integer.valueOf(3))));
    }

    private static String leaderIdOf(List<String> ids,
            LostTalesMapMarkerGrouping.Result result, Integer orderIndex) {
        return ids.get(result.getGroups()
                .get(orderIndex.intValue()).getRepresentativeIndex());
    }

    @Test
    public void fanOffsetsPlaceCompanionsAroundTheRepresentative() {
        LostTalesCompassMarkerIcon pin =
                LostTalesCompassMarkerIcon.UNDISCOVERED;
        float spread = LostTalesLotrMapMarkerIconOverlay.fanOffsetX(
                pin, 13.0F, 1.0F);

        assertEquals(-spread, LostTalesLotrMapMarkerIconOverlay.fanOffsetX(
                pin, 13.0F, -1.0F), 0.0001F);
        assertTrue("companions must clear the leading icon",
                spread > LostTalesLotrMapMarkerIconOverlay.artHalfWidth(
                        pin, 13.0F));
        float rise = LostTalesLotrMapMarkerIconOverlay.fanOffsetY(
                pin, 13.0F, 1.0F);
        assertEquals(rise, LostTalesLotrMapMarkerIconOverlay.fanOffsetY(
                pin, 13.0F, -1.0F), 0.0001F);
        assertTrue("companions sit above the leader", rise < 0.0F);
        assertEquals(0.0F, LostTalesLotrMapMarkerIconOverlay.fanOffsetY(
                pin, 13.0F, 0.0F), 0.0F);
    }

    @Test
    public void fanSpacingGrowsWithTheIconAndWithScale() {
        float pinSpread = LostTalesLotrMapMarkerIconOverlay.fanOffsetX(
                LostTalesCompassMarkerIcon.UNDISCOVERED, 13.0F, 1.0F);
        float shackSpread = LostTalesLotrMapMarkerIconOverlay.fanOffsetX(
                LostTalesCompassMarkerIcon.SHACK, 13.0F, 1.0F);
        float pinHovered = LostTalesLotrMapMarkerIconOverlay.fanOffsetX(
                LostTalesCompassMarkerIcon.UNDISCOVERED, 16.0F, 1.0F);

        assertTrue("wider artwork needs a wider fan",
                shackSpread > pinSpread);
        assertTrue("an enlarged fan spreads further",
                pinHovered > pinSpread);
    }

    @Test
    public void leaveThresholdStaysUnderTheJoinThreshold() {
        assertFalse(LostTalesMapMarkerGrouping.LEAVE_OVERLAP_RATIO
                >= LostTalesMapMarkerGrouping.JOIN_OVERLAP_RATIO);
    }

    @Test
    public void visibilitySynchronizesGroupTravelWithFade() {
        assertPoint(20.0F, 40.0F, transition(
                20.0F, 40.0F, 100.0F, 40.0F, 0.0F));
        assertPoint(100.0F, 40.0F, transition(
                20.0F, 40.0F, 100.0F, 40.0F, 1.0F));
        assertPoint(20.0F, 40.0F, transition(
                20.0F, 40.0F, 100.0F, 40.0F, -1.0F));
        assertPoint(100.0F, 40.0F, transition(
                20.0F, 40.0F, 100.0F, 40.0F, 2.0F));

        float[] middle = transition(
                20.0F, 40.0F, 100.0F, 40.0F, 0.5F);
        assertEquals(60.0F, middle[0], 0.0001F);
        assertEquals(40.0F
                        + LostTalesMapMarkerGrouping
                                .TRANSITION_ARC_MAX_PIXELS,
                middle[1], 0.0001F);
    }

    @Test
    public void travelBowsToOneSideWithoutMovingItsEndpoints() {
        float[] middle = transition(
                0.0F, 0.0F, 10.0F, 0.0F, 0.5F);
        assertEquals(5.0F, middle[0], 0.0001F);
        assertEquals(10.0F * LostTalesMapMarkerGrouping
                        .TRANSITION_ARC_RATIO,
                middle[1], 0.0001F);

        assertTrue(Math.abs(transition(
                0.0F, 0.0F, 10.0F, 0.0F, 0.1F)[1])
                < Math.abs(middle[1]));
        assertEquals(0.0F,
                transition(0.0F, 0.0F, 10.0F, 0.0F, 1.0F)[1], 0.0001F);

        assertPoint(7.0F, 7.0F,
                transition(7.0F, 7.0F, 7.0F, 7.0F, 0.5F));
    }

    @Test
    public void aJoiningMarkerNeverCrossesPastItsOwnSlot() {
        float anchorX = 100.0F;
        float markerX = 160.0F;
        float slotOffsetX = -8.0F;
        float previous = Float.MAX_VALUE;

        for (int step = 10; step >= 0; step--) {
            float[] point = companion(anchorX, markerX,
                    slotOffsetX, step / 10.0F);

            assertTrue("the marker overshot the slot it is heading for",
                    point[0] >= anchorX + slotOffsetX - 0.0001F);
            assertTrue("the marker doubled back on its way in",
                    point[0] <= previous + 0.0001F);
            previous = point[0];
        }
    }

    @Test
    public void amergedStackTravelsToItsNewLeaderRatherThanJumping() {
        LostTalesLotrMapMarkerIconOverlay.MarkerAnimationState state =
                settledCompanion(-1.0F);
        float[] offset = new float[2];

        LostTalesLotrMapMarkerIconOverlay.stepStackHandover(
                state, "losttales:old", -8.0F, 0.0F, 1.0F, offset);
        assertEquals(-8.0F, offset[0], 0.0001F);

        LostTalesLotrMapMarkerIconOverlay.stepStackHandover(
                state, "losttales:new", -68.0F, 0.0F, 0.25F, offset);
        assertTrue("the marker jumped to the new stack",
                offset[0] > -68.0F + 0.0001F);
        assertTrue("the marker did not set off at all",
                offset[0] < -8.0F - 0.0001F);

        float previous = offset[0];
        for (int frame = 0; frame < 4; frame++) {
            LostTalesLotrMapMarkerIconOverlay.stepStackHandover(
                    state, "losttales:new", -68.0F, 0.0F, 0.25F, offset);
            assertTrue("the travel went backwards",
                    offset[0] <= previous + 0.0001F);
            previous = offset[0];
        }
        assertEquals("the marker never arrived at its new stack",
                -68.0F, offset[0], 0.0001F);
        assertEquals(1.0F, state.handoverProgress, 0.0001F);
    }

    @Test
    public void followingTheSameStackNeedsNoHandover() {
        LostTalesLotrMapMarkerIconOverlay.MarkerAnimationState state =
                settledCompanion(1.0F);
        float[] offset = new float[2];

        LostTalesLotrMapMarkerIconOverlay.stepStackHandover(
                state, "losttales:leader", 8.0F, -3.0F, 1.0F, offset);
        LostTalesLotrMapMarkerIconOverlay.stepStackHandover(
                state, "losttales:leader", 12.0F, -4.0F, 0.1F, offset);

        assertEquals(12.0F, offset[0], 0.0001F);
        assertEquals(-4.0F, offset[1], 0.0001F);
    }

    @Test
    public void theFanSlotOnlyOpensAsTheMarkerReachesTheStack() {
        float anchorX = 100.0F;
        float markerX = 160.0F;
        float slotOffsetX = -8.0F;

        float[] early = companion(anchorX, markerX, slotOffsetX, 0.9F);
        assertTrue(early[0] > anchorX + slotOffsetX * 0.2F);

        assertEquals(anchorX + slotOffsetX,
                companion(anchorX, markerX, slotOffsetX, 0.0F)[0],
                0.0001F);
        assertEquals(markerX,
                companion(anchorX, markerX, slotOffsetX, 1.0F)[0],
                0.0001F);
    }

    @Test
    public void aSlotExchangeMovesBothMarkersAtOnce() {
        LostTalesLotrMapMarkerIconOverlay.MarkerAnimationState incoming =
                LostTalesLotrMapMarkerIconOverlay.MarkerAnimationState
                        .settled(false, 0.0F);
        LostTalesLotrMapMarkerIconOverlay.MarkerAnimationState displaced =
                settledCompanion(-1.0F);

        for (int frame = 0; frame < 3; frame++) {
            LostTalesLotrMapMarkerIconOverlay.stepMarkerAnimation(
                    incoming, false, -1.0F, 0.25F);
            LostTalesLotrMapMarkerIconOverlay.stepMarkerAnimation(
                    displaced, false, 0.0F, 0.25F);
        }

        assertTrue("the marker taking the slot never left the stack",
                incoming.companionSlot < -0.0001F);
        assertTrue("the displaced marker never went back to the stack",
                displaced.companionSlot > incoming.companionSlot);
        assertEquals(0.0F, incoming.visibility, 0.0001F);
        assertEquals(0.0F, displaced.visibility, 0.0001F);
    }

    private static float[] companion(
            float anchorX, float markerX, float slotOffsetX,
            float visibility) {
        float[] point = new float[2];
        LostTalesLotrMapMarkerIconOverlay.companionPoint(
                anchorX, 100.0F, markerX, 100.0F,
                slotOffsetX, 0.0F, visibility, point);
        return point;
    }

    private static float[] transition(
            float anchorX, float anchorY, float markerX, float markerY,
            float visibility) {
        float[] point = new float[2];
        LostTalesMapMarkerGrouping.transitionPoint(
                anchorX, anchorY, markerX, markerY, visibility, point);
        return point;
    }

    private static void assertPoint(
            float expectedX, float expectedY, float[] actual) {
        assertEquals(expectedX, actual[0], 0.0001F);
        assertEquals(expectedY, actual[1], 0.0001F);
    }

    @Test
    public void fanCompanionsRestBehindTheMarkerLeadingTheStack() {
        assertEquals(0.5F,
                LostTalesLotrMapMarkerIconOverlay.groupedIconAlpha(
                        0.0F, 1.0F), 0.0001F);
        assertEquals(0.9F,
                LostTalesLotrMapMarkerIconOverlay.groupedIconScale(
                        0.0F, 1.0F), 0.0001F);
        assertEquals(0.0F,
                LostTalesLotrMapMarkerIconOverlay.groupedIconAlpha(
                        0.0F, 0.0F), 0.0001F);
        assertEquals(1.0F,
                LostTalesLotrMapMarkerIconOverlay.groupedIconAlpha(
                        1.0F, 1.0F), 0.0001F);
        assertEquals(1.0F,
                LostTalesLotrMapMarkerIconOverlay.groupedIconScale(
                        1.0F, 1.0F), 0.0001F);
    }

    @Test
    public void aStackNeverShedsAndReabsorbsTheSameMember() {
        Map<String, String> membership = new HashMap<String, String>();
        membership.put("losttales:a", "losttales:a");
        membership.put("losttales:b", "losttales:a");
        membership.put("losttales:c", "losttales:a");

        List<LostTalesMapMarkerGrouping.Entry> entries = Arrays.asList(
                icon("losttales:a", "A", 30, 0.0F, 0.0F),
                icon("losttales:b", "B", 20, 3.0F, 0.0F),
                icon("losttales:c", "C", 10, -11.0F, 0.0F));

        String settled = null;
        for (int frame = 0; frame < 6; frame++) {
            LostTalesMapMarkerGrouping.Result result =
                    LostTalesMapMarkerGrouping.group(entries, membership);
            membership = new HashMap<String, String>(
                    result.getMembership());
            String description = describe(result);
            if (settled != null) {
                assertEquals("grouping flipped on frame " + frame,
                        settled, description);
            }
            settled = description;
        }
    }

    @Test
    public void aMemberThatTrulyLeavesTheFanStaysOut() {
        Map<String, String> membership = new HashMap<String, String>();
        membership.put("losttales:a", "losttales:a");
        membership.put("losttales:b", "losttales:a");
        membership.put("losttales:c", "losttales:a");

        List<LostTalesMapMarkerGrouping.Entry> entries = Arrays.asList(
                icon("losttales:a", "A", 30, 0.0F, 0.0F),
                icon("losttales:b", "B", 20, 3.0F, 0.0F),
                icon("losttales:c", "C", 10, -16.0F, 0.0F));

        String settled = null;
        for (int frame = 0; frame < 6; frame++) {
            LostTalesMapMarkerGrouping.Result result =
                    LostTalesMapMarkerGrouping.group(entries, membership);
            membership = new HashMap<String, String>(
                    result.getMembership());
            if (settled != null) {
                assertEquals("grouping flipped on frame " + frame,
                        settled, describe(result));
            }
            settled = describe(result);
            assertEquals(2, result.getGroups().size());
            assertNull(result.getMembership().get("losttales:c"));
        }
    }

    @Test
    public void bothFanSidesCountAsFullMembership() {
        assertEquals(1.0F, LostTalesLotrMapMarkerIconOverlay
                .fanStrengthTarget(-1.0F), 0.0F);
        assertEquals(1.0F, LostTalesLotrMapMarkerIconOverlay
                .fanStrengthTarget(1.0F), 0.0F);
        assertEquals(0.0F, LostTalesLotrMapMarkerIconOverlay
                .fanStrengthTarget(0.0F), 0.0F);
    }

    @Test
    public void swappingFanSidesDoesNotBlinkTheCompanionOut() {
        // Losing a member re-sorts the rest, so an offset slides from +1 to -1. Opacity and size
        // read membership, so they must not move meanwhile.
        float slot = 1.0F;
        float strength = 1.0F;
        float targetStrength = LostTalesLotrMapMarkerIconOverlay
                .fanStrengthTarget(-1.0F);
        boolean passedThroughTheMiddle = false;
        for (int frame = 0; frame < 20; frame++) {
            slot = LostTalesLotrMapMarkerIconOverlay.approach(
                    slot, -1.0F, 0.2F);
            strength = LostTalesLotrMapMarkerIconOverlay.approach(
                    strength, targetStrength, 0.2F);
            if (Math.abs(slot) < 0.0001F) {
                passedThroughTheMiddle = true;
            }
            assertEquals("opacity moved mid-swap", 0.5F,
                    LostTalesLotrMapMarkerIconOverlay.groupedIconAlpha(
                            0.0F, strength), 0.0001F);
            assertEquals("size moved mid-swap", 0.9F,
                    LostTalesLotrMapMarkerIconOverlay.groupedIconScale(
                            0.0F, strength), 0.0001F);
        }
        assertTrue("the companion should cross the middle",
                passedThroughTheMiddle);
        assertEquals(-1.0F, slot, 0.0001F);
    }

    @Test
    public void leavingAFanNeverDimsOrShrinksOnTheWayOut() {
        float previousAlpha = -1.0F;
        float previousScale = -1.0F;
        for (int step = 0; step <= 20; step++) {
            float visibility = step / 20.0F;
            float alpha = LostTalesLotrMapMarkerIconOverlay
                    .groupedIconAlpha(visibility, 1.0F);
            float scale = LostTalesLotrMapMarkerIconOverlay
                    .groupedIconScale(visibility, 1.0F);
            assertTrue("opacity dipped at " + visibility,
                    alpha >= previousAlpha);
            assertTrue("size dipped at " + visibility,
                    scale >= previousScale);
            previousAlpha = alpha;
            previousScale = scale;
        }
    }



    @Test
    public void incompatibleCategoriesNeverShareAGroup() {
        for (LostTalesMapMarkerGrouping.GroupingCategory first
                : LostTalesMapMarkerGrouping.GroupingCategory.values()) {
            for (LostTalesMapMarkerGrouping.GroupingCategory second
                    : LostTalesMapMarkerGrouping.GroupingCategory
                            .values()) {
                int expected = first == second
                        && first.canGroupWith(first) ? 1 : 2;
                assertEquals(first + " with " + second, expected,
                        group(fresh(),
                                icon("losttales:a", "A", 10, first,
                                        0.0F, 0.0F),
                                icon("losttales:b", "B", 5, second,
                                        0.0F, 0.0F))
                                .getGroups().size());
            }
        }
    }

    @Test
    public void deliberatelyPlacedMarkersStayIndividuallyReadable() {
        assertFalse(selfGrouping(
                LostTalesMapMarkerGrouping.GroupingCategory.PERSONAL_WAYPOINT));
        assertFalse(selfGrouping(
                LostTalesMapMarkerGrouping.GroupingCategory.SHARED_WAYPOINT));
        assertFalse(selfGrouping(
                LostTalesMapMarkerGrouping.GroupingCategory.QUEST));
        assertTrue(selfGrouping(
                LostTalesMapMarkerGrouping.GroupingCategory.PLAYER_WAYSTONE));
    }


    @Test
    public void anIncompatibleMarkerDoesNotSplitTheStackAroundIt() {
        // The quest marker sits on both. It must not join them or keep them apart.
        LostTalesMapMarkerGrouping.Result result = group(fresh(),
                icon("losttales:q", "Q", 30, QUEST, 0.0F, 0.0F),
                icon("losttales:a", "A", 20, LOCATION, 0.0F, 0.0F),
                icon("losttales:b", "B", 10, LOCATION, 3.0F, 0.0F));

        assertEquals(describe(result), 2, result.getGroups().size());
        assertEquals("losttales:a",
                result.getMembership().get("losttales:b"));
        assertNull(result.getMembership().get("losttales:q"));
    }

    @Test
    public void legendCategoriesMapOntoGroupingCategories() {
        assertEquals(LOCATION,
                LostTalesMapMarkerGrouping.GroupingCategory
                        .forLegendCategory(
                                LostTalesMapLegendRegistry.LOCATIONS));
        assertEquals(QUEST,
                LostTalesMapMarkerGrouping.GroupingCategory
                        .forLegendCategory(
                                LostTalesMapLegendRegistry.QUESTS));
        assertEquals(FELLOWSHIP,
                LostTalesMapMarkerGrouping.GroupingCategory
                        .forLegendCategory(
                                LostTalesMapLegendRegistry.FELLOWSHIP));
        assertEquals(UNKNOWN,
                LostTalesMapMarkerGrouping.GroupingCategory
                        .forLegendCategory(null));
        assertEquals(UNKNOWN,
                LostTalesMapMarkerGrouping.GroupingCategory
                        .forLegendCategory("not_a_legend_category"));
        assertFalse(QUEST.canGroupWith(QUEST));
        assertFalse(UNKNOWN.canGroupWith(UNKNOWN));
        assertTrue(LOCATION.canGroupWith(LOCATION));
    }

    @Test
    public void zoomingOutNeverBreaksAStackApart() {
        // C leads B and D on opposite sides. Zooming out only brings things closer, so it stays one
        // stack led by C.
        Map<String, String> grouped = group(fresh(),
                icon("losttales:c", "C", 50, 0.0F, 0.0F),
                icon("losttales:b", "B", 40, 7.0F, 0.0F),
                icon("losttales:d", "D", 20, -7.0F, 0.0F))
                .getMembership();
        assertEquals(3, grouped.size());

        LostTalesMapMarkerGrouping.Result zoomedOut = group(grouped,
                icon("losttales:c", "C", 50, 0.0F, 0.0F),
                icon("losttales:b", "B", 40, 6.3F, 0.0F),
                icon("losttales:d", "D", 20, -6.3F, 0.0F));

        assertEquals(describe(zoomedOut), 1, zoomedOut.getGroups().size());
        assertEquals("the stack changed leader", "losttales:c",
                zoomedOut.getMembership().get("losttales:c"));
        assertEquals("losttales:c",
                zoomedOut.getMembership().get("losttales:b"));
        assertEquals("D was stranded in a new group", "losttales:c",
                zoomedOut.getMembership().get("losttales:d"));
    }

    @Test
    public void twoStacksMergeAsWholeStacks() {
        Map<String, String> grouped = group(fresh(),
                icon("losttales:a", "A", 50, 0.0F, 0.0F),
                icon("losttales:a2", "A2", 45, 7.0F, 0.0F),
                icon("losttales:e", "E", 40, 40.0F, 0.0F),
                icon("losttales:e2", "E2", 35, 47.0F, 0.0F))
                .getMembership();
        assertEquals(4, grouped.size());

        LostTalesMapMarkerGrouping.Result merged = group(grouped,
                icon("losttales:a", "A", 50, 0.0F, 0.0F),
                icon("losttales:a2", "A2", 45, 5.0F, 0.0F),
                icon("losttales:e", "E", 40, 9.0F, 0.0F),
                icon("losttales:e2", "E2", 35, 14.0F, 0.0F));

        assertEquals(describe(merged), 1, merged.getGroups().size());
        assertEquals(4, merged.getGroups().get(0).size());
    }

    @Test
    public void aMergedStackDoesNotShedTheMemberItJustAbsorbed() {
        Map<String, String> merged = chainedFrom("losttales:a",
                "losttales:a2", "losttales:e", "losttales:e2");

        LostTalesMapMarkerGrouping.Result settled = group(merged,
                icon("losttales:a", "A", 50, 0.0F, 0.0F),
                icon("losttales:a2", "A2", 45, 5.0F, 0.0F),
                icon("losttales:e", "E", 40, 9.0F, 0.0F),
                icon("losttales:e2", "E2", 35, 14.0F, 0.0F));

        assertEquals(describe(settled), 1, settled.getGroups().size());
        assertEquals(4, settled.getGroups().get(0).size());
    }

    @Test
    public void aStretchedStackSplitsIntoThePartsStillTouching() {
        Map<String, String> merged = stackedAs("losttales:a",
                "losttales:a2", "losttales:e", "losttales:e2");

        LostTalesMapMarkerGrouping.Result split = group(merged,
                icon("losttales:a", "A", 50, 0.0F, 0.0F),
                icon("losttales:a2", "A2", 45, 8.0F, 0.0F),
                icon("losttales:e", "E", 40, 22.0F, 0.0F),
                icon("losttales:e2", "E2", 35, 30.0F, 0.0F));

        assertEquals(describe(split), 2, split.getGroups().size());
        assertEquals("losttales:a",
                split.getMembership().get("losttales:a2"));
        assertEquals("losttales:e",
                split.getMembership().get("losttales:e2"));
    }

    @Test
    public void zoomingBackInComesApartWhereZoomingOutCameTogether() {
        List<Float> spacings = new ArrayList<Float>();
        for (float spacing = 24.0F; spacing > 1.5F; spacing *= 0.9F) {
            spacings.add(Float.valueOf(spacing));
        }

        Map<String, String> links = fresh();
        List<Integer> merging = new ArrayList<Integer>();
        for (Float spacing : spacings) {
            LostTalesMapMarkerGrouping.Result result =
                    lineOfMarkers(links, spacing.floatValue());
            links = result.getLinks();
            merging.add(Integer.valueOf(result.getGroups().size()));
        }
        List<Integer> parting = new ArrayList<Integer>();
        for (int index = spacings.size() - 1; index >= 0; index--) {
            LostTalesMapMarkerGrouping.Result result = lineOfMarkers(
                    links, spacings.get(index).floatValue());
            links = result.getLinks();
            parting.add(Integer.valueOf(result.getGroups().size()));
        }
        Collections.reverse(parting);

        assertEquals("the line never merged", Integer.valueOf(12),
                merging.get(0));
        assertTrue("the line never came together",
                merging.get(merging.size() - 1).intValue() < 12);
        assertEquals("the line did not come apart again",
                Integer.valueOf(12), parting.get(0));
        for (int index = 0; index < merging.size(); index++) {
            int allowed = merging.get(
                    Math.min(index + 1, merging.size() - 1)).intValue();
            assertTrue("held on too long at spacing "
                            + spacings.get(index) + ": merged into "
                            + merging.get(index) + " stacks, parted into "
                            + parting.get(index),
                    parting.get(index).intValue() >= allowed);
        }
    }

    private static LostTalesMapMarkerGrouping.Result lineOfMarkers(
            Map<String, String> links, float spacing) {
        List<LostTalesMapMarkerGrouping.Entry> entries =
                new ArrayList<LostTalesMapMarkerGrouping.Entry>();
        for (int index = 0; index < 12; index++) {
            entries.add(icon("losttales:m" + index, "M" + index,
                    12 - index, index * spacing, 0.0F));
        }
        return LostTalesMapMarkerGrouping.group(entries, links);
    }

    @Test
    public void aStackNeverSprawlsAcrossTheMapAsItAbsorbsOthers() {
        // The worst measured case is about 2.2 icon widths, so this leaves headroom.
        float widthLimit = ICON_HALF_EXTENT * 2.0F * 4.0F;
        Map<String, String> membership = fresh();
        int fewestStacks = Integer.MAX_VALUE;
        for (float spacing = 30.0F; spacing > 1.0F; spacing *= 0.93F) {
            List<LostTalesMapMarkerGrouping.Entry> entries =
                    new ArrayList<LostTalesMapMarkerGrouping.Entry>();
            for (int index = 0; index < 30; index++) {
                entries.add(icon("losttales:m" + index, "M" + index,
                        30 - index, index * spacing, 0.0F));
            }
            LostTalesMapMarkerGrouping.Result result =
                    LostTalesMapMarkerGrouping.group(entries, membership);
            membership = result.getMembership();
            fewestStacks = Math.min(
                    fewestStacks, result.getGroups().size());
            for (LostTalesMapMarkerGrouping.Group group
                    : result.getGroups()) {
                float lowest = Float.MAX_VALUE;
                float highest = -Float.MAX_VALUE;
                for (Integer member : group.getMemberIndices()) {
                    float x = member.intValue() * spacing;
                    lowest = Math.min(lowest, x);
                    highest = Math.max(highest, x);
                }
                assertTrue("a stack of " + group.size()
                                + " spanned " + (highest - lowest)
                                + " pixels at spacing " + spacing,
                        highest - lowest <= widthLimit);
            }
        }
        assertTrue("the line never actually merged",
                fewestStacks < 30);
    }

    @Test
    public void aStackNeverLosesAMemberWhileZoomingAllTheWayOut() {
        List<LostTalesMapMarkerGrouping.Entry> field = crowdedField();
        Map<String, String> membership = LostTalesMapMarkerGrouping.group(
                field, fresh()).getMembership();
        int largestStack = 0;
        for (float scale = 0.95F; scale > 0.05F; scale -= 0.05F) {
            Map<String, String> previous = membership;
            LostTalesMapMarkerGrouping.Result result =
                    LostTalesMapMarkerGrouping.group(
                            crowdedField(scale), previous);
            membership = result.getMembership();
            for (LostTalesMapMarkerGrouping.Group group
                    : result.getGroups()) {
                largestStack = Math.max(largestStack, group.size());
            }
            for (Map.Entry<String, String> was : previous.entrySet()) {
                String other = findAnotherMemberOf(previous, was.getKey());
                if (other == null) {
                    continue;
                }
                assertEquals("scale " + scale + ": " + was.getKey()
                                + " and " + other + " were split apart",
                        membership.get(was.getKey()),
                        membership.get(other));
            }
        }
        assertTrue("the sweep never actually formed a stack",
                largestStack > 1);
    }

    private static String findAnotherMemberOf(
            Map<String, String> membership, String markerId) {
        String stack = membership.get(markerId);
        for (Map.Entry<String, String> entry : membership.entrySet()) {
            if (!entry.getKey().equals(markerId)
                    && entry.getValue().equals(stack)) {
                return entry.getKey();
            }
        }
        return null;
    }

    @Test
    public void mixedMarkersGroupIdenticallyWhateverOrderTheyArriveIn() {
        // The answer must be marker ids, never list positions.
        List<LostTalesMapMarkerGrouping.Entry> entries = crowdedField();
        Map<String, String> expected = LostTalesMapMarkerGrouping.group(
                entries, fresh()).getMembership();
        assertTrue("the field should actually produce stacks",
                expected.size() > 0);

        for (int rotation = 1; rotation < entries.size(); rotation++) {
            List<LostTalesMapMarkerGrouping.Entry> rotated =
                    new ArrayList<LostTalesMapMarkerGrouping.Entry>(
                            entries.subList(rotation, entries.size()));
            rotated.addAll(entries.subList(0, rotation));
            assertEquals("rotation " + rotation, expected,
                    LostTalesMapMarkerGrouping.group(rotated, fresh())
                            .getMembership());
        }
        List<LostTalesMapMarkerGrouping.Entry> reversed =
                new ArrayList<LostTalesMapMarkerGrouping.Entry>(entries);
        Collections.reverse(reversed);
        assertEquals(expected, LostTalesMapMarkerGrouping.group(
                reversed, fresh()).getMembership());
    }

    @Test
    public void aLargeFieldStillProducesOneEntryPerMarker() {
        List<LostTalesMapMarkerGrouping.Entry> entries =
                new ArrayList<LostTalesMapMarkerGrouping.Entry>();
        for (int index = 0; index < 400; index++) {
            entries.add(icon("losttales:m" + index, "M" + index,
                    400 - index,
                    index % 20 * 9.0F, index / 20 * 9.0F));
        }
        LostTalesMapMarkerGrouping.Result result =
                LostTalesMapMarkerGrouping.group(entries, fresh());

        int members = 0;
        for (LostTalesMapMarkerGrouping.Group group : result.getGroups()) {
            members += group.size();
        }
        assertEquals("every marker belongs to exactly one stack",
                entries.size(), members);
        assertEquals(result.getGroups().size(),
                LostTalesMapMarkerGrouping.groupsBottomToTop(
                        entries, result.getGroups()).size());
    }

    private static List<LostTalesMapMarkerGrouping.Entry> crowdedField() {
        return crowdedField(1.0F);
    }

    private static List<LostTalesMapMarkerGrouping.Entry> crowdedField(
            float s) {
        return Arrays.asList(
                icon("losttales:town", "Town", 50, LOCATION, 0.0F, 0.0F),
                icon("losttales:camp", "Camp", 45, LOCATION, 5.0F * s,
                        2.0F * s),
                icon("losttales:cave", "Cave", 40, LOCATION, 9.0F * s, 0.0F),
                icon("losttales:fort", "Fort", 35, LOCATION, 14.0F * s,
                        3.0F * s),
                icon("losttales:quest", "Quest", 60, QUEST, 4.0F * s,
                        1.0F * s),
                icon("losttales:gohere", "Go Here", 30, FELLOWSHIP,
                        6.0F * s, 1.0F * s),
                icon("losttales:fellowship2", "Rally", 25, FELLOWSHIP, 8.0F * s,
                        2.0F * s),
                icon("losttales:far", "Far", 20, LOCATION, 90.0F * s,
                        90.0F * s));
    }

    @Test
    public void markersOnlyMergeOnceTheyActuallyOverlap() {
        assertEquals(2, group(fresh(),
                icon("losttales:a", "A", 10, 0.0F, 0.0F),
                icon("losttales:b", "B", 5, 11.0F, 0.0F))
                .getGroups().size());
        // 16% closer, as one wheel step of look-ahead would place them. Still not enough to merge.
        assertEquals(2, group(fresh(),
                icon("losttales:a", "A", 10, 0.0F, 0.0F),
                icon("losttales:b", "B", 5, 13.0F, 0.0F))
                .getGroups().size());
    }

    @Test
    public void oneZoomStepSplitsEveryAffectedGroupTogether() {
        Map<String, String> grouped = group(fresh(),
                icon("losttales:a", "A", 40, 0.0F, 0.0F),
                icon("losttales:b", "B", 30, 10.0F, 0.0F),
                icon("losttales:c", "C", 20, 200.0F, 0.0F),
                icon("losttales:d", "D", 10, 210.0F, 0.0F))
                .getMembership();
        assertEquals(4, grouped.size());

        LostTalesMapMarkerGrouping.Result settled = group(grouped,
                icon("losttales:a", "A", 40, 0.0F, 0.0F),
                icon("losttales:b", "B", 30, 12.0F, 0.0F),
                icon("losttales:c", "C", 20, 200.0F, 0.0F),
                icon("losttales:d", "D", 10, 212.0F, 0.0F));

        assertEquals(describe(settled), 4, settled.getGroups().size());
        assertEquals(0, settled.getMembership().size());
    }

    @Test
    public void aNeighbourTakesAMemberOnlyByTakingTheWholeStack() {
        LostTalesMapMarkerGrouping.Result result = group(
                stackedAs("losttales:b", "losttales:m"),
                icon("losttales:a", "A", 30, 0.0F, 0.0F),
                icon("losttales:b", "B", 20, 16.0F, 0.0F),
                icon("losttales:m", "M", 1, 7.0F, 0.0F));

        assertEquals("B and M were separated",
                result.getMembership().get("losttales:b"),
                result.getMembership().get("losttales:m"));
        assertEquals(describe(result), 2, result.getGroups().size());
        assertNull(result.getMembership().get("losttales:a"));
    }

    @Test
    public void aWideStackReachesNoFurtherThanTheMarkerLeadingIt() {
        LostTalesMapMarkerGrouping.Result result = group(
                chainedFrom("losttales:a", "losttales:a2", "losttales:a3"),
                icon("losttales:a", "A", 50, 0.0F, 0.0F),
                icon("losttales:a2", "A2", 45, 9.0F, 0.0F),
                icon("losttales:a3", "A3", 40, 18.0F, 0.0F),
                icon("losttales:far", "Far", 35, 26.0F, 0.0F));

        assertEquals(describe(result), 2, result.getGroups().size());
        assertNull("a distant marker joined across the stack's members",
                result.getMembership().get("losttales:far"));
    }

    @Test
    public void aMemberLeavesOnceItsOwnGroupReleasesIt() {
        Map<String, String> previous = new HashMap<String, String>();
        previous.put("losttales:b", "losttales:b");
        previous.put("losttales:m", "losttales:b");

        LostTalesMapMarkerGrouping.Result result = group(previous,
                icon("losttales:a", "A", 30, 0.0F, 0.0F),
                icon("losttales:b", "B", 20, 40.0F, 0.0F),
                icon("losttales:m", "M", 1, 3.0F, 0.0F));

        assertEquals(describe(result), "losttales:a",
                result.getMembership().get("losttales:m"));
    }

    @Test
    public void membershipDoesNotOscillateAcrossRepeatedFrames() {
        // Each result is fed back in as history, and it must settle on one answer.
        Map<String, String> membership = fresh();
        String settled = null;
        for (int frame = 0; frame < 12; frame++) {
            LostTalesMapMarkerGrouping.Result result = group(membership,
                    icon("losttales:a", "A", 30, 0.0F, 0.0F),
                    icon("losttales:b", "B", 20, 13.0F, 0.0F),
                    icon("losttales:m", "M", 1, 6.5F, 0.0F));
            membership = result.getMembership();
            String current = describe(result);
            if (frame >= 2) {
                assertEquals("membership oscillated at frame " + frame,
                        settled, current);
            }
            settled = current;
        }
    }

    @Test
    public void aReleasedCompanionLeavesFromWhereItWasDrawn() {
        // A fan member's exit starts from where it was drawn, not from its membership, or it drops
        // back onto the leader first.
        LostTalesLotrMapMarkerIconOverlay.MarkerAnimationState state =
                settledCompanion(-1.0F);
        state.recordRendered(-8.0F, -3.0F);

        LostTalesLotrMapMarkerIconOverlay.stepMarkerAnimation(
                state, true, 0.0F, 0.25F);

        assertTrue(state.leavingStack);
        assertEquals(-8.0F, state.exitOffsetX, 0.0001F);
        assertEquals(-3.0F, state.exitOffsetY, 0.0001F);
        assertEquals(-1.0F, state.companionSlot, 0.0001F);
        assertEquals(1.0F, state.fanStrength, 0.0001F);
    }

    @Test
    public void aReleasedCompanionTravelsStraightToItsOwnPosition() {
        LostTalesLotrMapMarkerIconOverlay.MarkerAnimationState state =
                settledCompanion(1.0F);
        state.recordRendered(9.0F, -4.0F);

        float previousDistance = Float.MAX_VALUE;
        for (int frame = 0; frame < 12; frame++) {
            LostTalesLotrMapMarkerIconOverlay.stepMarkerAnimation(
                    state, true, 0.0F, 0.25F);
            float travelled = 1.0F - state.visibility;
            float[] point = transition(100.0F + 9.0F, 100.0F,
                    100.0F, 100.0F, state.visibility);
            assertTrue("the marker overshot its own position",
                    point[0] >= 100.0F - 0.0001F
                            && point[0] <= 109.0F + 0.0001F);
            float distance = Math.abs(point[0] - 100.0F);
            assertTrue("the marker moved away from its destination",
                    distance <= previousDistance + 0.0001F);
            previousDistance = distance;
            if (travelled <= 0.0F) {
                break;
            }
        }
        assertEquals(1.0F, state.visibility, 0.0001F);
        assertFalse("the hold must be released once it arrives",
                state.leavingStack);
    }

    @Test
    public void anInterruptedTransitionResumesFromTheCurrentState() {
        // The second exit must start from where it actually is.
        LostTalesLotrMapMarkerIconOverlay.MarkerAnimationState state =
                settledCompanion(-1.0F);
        state.recordRendered(-8.0F, 0.0F);
        LostTalesLotrMapMarkerIconOverlay.stepMarkerAnimation(
                state, true, 0.0F, 0.5F);
        assertEquals(0.5F, state.visibility, 0.0001F);

        LostTalesLotrMapMarkerIconOverlay.stepMarkerAnimation(
                state, false, -1.0F, 0.25F);
        assertFalse(state.leavingStack);
        state.recordRendered(-6.0F, 0.0F);

        LostTalesLotrMapMarkerIconOverlay.stepMarkerAnimation(
                state, true, 0.0F, 0.25F);
        assertTrue(state.leavingStack);
        assertEquals("the exit restarted from the old fan position",
                -6.0F, state.exitOffsetX, 0.0001F);
    }

    @Test
    public void theSummaryLabelOnlyCountsWhatTheFanCannotDraw() {
        assertEquals(0, stackOf(2).getCondensedMemberCount());
        assertEquals(0, stackOf(3).getCondensedMemberCount());
        assertEquals(1, stackOf(4).getCondensedMemberCount());
        assertEquals(17, stackOf(20).getCondensedMemberCount());
    }

    @Test
    public void theSummaryLabelHoldsWhileTheMarkersItCountsAreHidden() {
        assertEquals(1.0F, LostTalesLotrMapMarkerIconOverlay
                .condensedLabelFade(0.0F), 0.0001F);
        assertEquals(0.5F, LostTalesLotrMapMarkerIconOverlay
                .condensedLabelFade(0.5F), 0.0001F);
        assertEquals(0.0F, LostTalesLotrMapMarkerIconOverlay
                .condensedLabelFade(1.0F), 0.0001F);
        assertEquals(0.0F, LostTalesLotrMapMarkerIconOverlay
                .condensedLabelFade(9.0F), 0.0001F);
    }

    private static LostTalesMapMarkerGrouping.Group stackOf(int size) {
        List<LostTalesMapMarkerGrouping.Entry> entries =
                new ArrayList<LostTalesMapMarkerGrouping.Entry>();
        for (int index = 0; index < size; index++) {
            entries.add(icon("losttales:m" + index, "M" + index,
                    size - index, 0.0F, 0.0F));
        }
        LostTalesMapMarkerGrouping.Result result =
                LostTalesMapMarkerGrouping.group(entries, fresh());
        assertEquals(1, result.getGroups().size());
        assertEquals(size, result.getGroups().get(0).size());
        return result.getGroups().get(0);
    }

    @Test
    public void aMarkerStandingAloneIsDrawnAtFullOpacity() {
        // A marker outside a stack must not keep a companion's dimming or offset.
        LostTalesLotrMapMarkerIconOverlay.MarkerAnimationState state =
                settledCompanion(-1.0F);
        state.recordRendered(-8.0F, 0.0F);

        for (int frame = 0; frame < 12; frame++) {
            LostTalesLotrMapMarkerIconOverlay.stepMarkerAnimation(
                    state, true, 0.0F, 0.25F);
        }

        assertEquals(1.0F, state.visibility, 0.0001F);
        assertEquals(0.0F, state.fanStrength, 0.0001F);
        assertEquals(0.0F, state.companionSlot, 0.0001F);
        assertFalse(state.leavingStack);
        assertEquals("a lone marker was still dimmed", 1.0F,
                LostTalesLotrMapMarkerIconOverlay.groupedIconAlpha(
                        state.visibility, state.fanStrength),
                0.0001F);
        assertEquals("a lone marker was still shrunk", 1.0F,
                LostTalesLotrMapMarkerIconOverlay.groupedIconScale(
                        state.visibility, state.fanStrength),
                0.0001F);
    }

    @Test
    public void aMarkerThatNeverJoinedAStackIsNeverDimmed() {
        LostTalesLotrMapMarkerIconOverlay.MarkerAnimationState state =
                LostTalesLotrMapMarkerIconOverlay.MarkerAnimationState
                        .settled(true, 0.0F);
        for (int frame = 0; frame < 6; frame++) {
            LostTalesLotrMapMarkerIconOverlay.stepMarkerAnimation(
                    state, true, 0.0F, 0.25F);
            assertEquals(1.0F,
                    LostTalesLotrMapMarkerIconOverlay.groupedIconAlpha(
                            state.visibility, state.fanStrength),
                    0.0001F);
        }
    }

    @Test
    public void aMemberThatWasNeverDrawnLeavesFromItsOwnPosition() {
        LostTalesLotrMapMarkerIconOverlay.MarkerAnimationState state =
                LostTalesLotrMapMarkerIconOverlay.MarkerAnimationState
                        .settled(false, 0.0F);

        LostTalesLotrMapMarkerIconOverlay.stepMarkerAnimation(
                state, true, 0.0F, 0.25F);

        assertEquals(0.0F, state.exitOffsetX, 0.0001F);
        assertEquals(0.0F, state.exitOffsetY, 0.0001F);
    }

    private static LostTalesLotrMapMarkerIconOverlay.MarkerAnimationState
            settledCompanion(float side) {
        LostTalesLotrMapMarkerIconOverlay.MarkerAnimationState state =
                LostTalesLotrMapMarkerIconOverlay.MarkerAnimationState
                        .settled(false, side);
        for (int frame = 0; frame < 20; frame++) {
            LostTalesLotrMapMarkerIconOverlay.stepMarkerAnimation(
                    state, false, side, 0.25F);
        }
        assertEquals(0.0F, state.visibility, 0.0001F);
        assertEquals(side, state.companionSlot, 0.0001F);
        assertEquals(1.0F, state.fanStrength, 0.0001F);
        return state;
    }

    private static Map<String, String> fresh() {
        return Collections.emptyMap();
    }

    private static Map<String, String> stackedAs(
            String leaderId, String... memberIds) {
        Map<String, String> links = new HashMap<String, String>();
        links.put(leaderId, leaderId);
        for (String memberId : memberIds) {
            links.put(memberId, leaderId);
        }
        return links;
    }

    private static Map<String, String> chainedFrom(
            String leaderId, String... memberIds) {
        Map<String, String> links = new HashMap<String, String>();
        links.put(leaderId, leaderId);
        String previous = leaderId;
        for (String memberId : memberIds) {
            links.put(memberId, previous);
            previous = memberId;
        }
        return links;
    }

    private static LostTalesMapMarkerGrouping.Result group(
            Map<String, String> previousMembership,
            LostTalesMapMarkerGrouping.Entry... entries) {
        return LostTalesMapMarkerGrouping.group(
                Arrays.asList(entries), previousMembership);
    }

    private static LostTalesMapMarkerGrouping.Entry icon(
            String id, String name, int relevanceRank,
            float centerX, float centerY) {
        return icon(id, name, relevanceRank,
                LostTalesMapMarkerGrouping.GroupingCategory.LOCATION,
                centerX, centerY);
    }

    private static LostTalesMapMarkerGrouping.Entry icon(
            String id, String name, int relevanceRank,
            LostTalesMapMarkerGrouping.GroupingCategory category,
            float centerX, float centerY) {
        return new LostTalesMapMarkerGrouping.Entry(
                id, name, relevanceRank, category,
                LostTalesMapMarkerRenderedGeometry.artLeft(
                        centerX, ICON_HALF_EXTENT),
                LostTalesMapMarkerRenderedGeometry.artTop(
                        centerY, ICON_HALF_EXTENT),
                LostTalesMapMarkerRenderedGeometry.artRight(
                        centerX, ICON_HALF_EXTENT),
                LostTalesMapMarkerRenderedGeometry.artBottom(
                        centerY, ICON_HALF_EXTENT));
    }

    private static boolean selfGrouping(
            LostTalesMapMarkerGrouping.GroupingCategory category) {
        return category.canGroupWith(category);
    }

    private static String describe(
            LostTalesMapMarkerGrouping.Result result) {
        List<String> groups = new ArrayList<String>();
        for (LostTalesMapMarkerGrouping.Group group : result.getGroups()) {
            groups.add(group.getRepresentativeIndex()
                    + "=" + group.getMemberIndices());
        }
        return groups.toString();
    }
}
