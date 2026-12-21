package com.ninuna.losttales.client.mapmarker;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Join and leave thresholds differ, so a marker on the edge doesn't flicker. Stacks merge whole and
// only zooming in splits one. The fan plays no part in the decision.
final class LostTalesMapMarkerGrouping {
    static final float JOIN_OVERLAP_RATIO = 0.25F;
    static final float LEAVE_OVERLAP_RATIO = 0.22F;
    static final float COMPANION_SCALE = 0.9F;
    static final int MAX_FAN_MEMBERS = 3;
    static final float TRANSITION_ARC_RATIO = 0.14F;
    static final float TRANSITION_ARC_MAX_PIXELS = 4.0F;

    private LostTalesMapMarkerGrouping() {}

    enum GroupingCategory {
        LOCATION("locations", true),
        PLAYER_WAYSTONE("player_waystones", true),
        FELLOWSHIP("fellowship", true),
        PERSONAL_WAYPOINT("personal_waypoints", false),
        SHARED_WAYPOINT("shared_waypoints", false),
        QUEST("quests", false),
        UNKNOWN("", false);

        private final String legendCategoryId;
        private final boolean groupingEligible;

        GroupingCategory(String legendCategoryId,
                         boolean groupingEligible) {
            this.legendCategoryId = legendCategoryId;
            this.groupingEligible = groupingEligible;
        }

        static GroupingCategory forLegendCategory(String categoryId) {
            String normalized = categoryId == null
                    ? "" : categoryId.trim();
            if (normalized.length() != 0) {
                for (GroupingCategory category : values()) {
                    if (category.legendCategoryId.equals(normalized)) {
                        return category;
                    }
                }
            }
            return UNKNOWN;
        }

        boolean canGroupWith(GroupingCategory other) {
            return other != null && this.groupingEligible
                    && other.groupingEligible && this == other;
        }
    }

    static Result group(List<Entry> entries,
                        Map<String, String> previousLinks) {
        if (entries == null || entries.isEmpty()) {
            return Result.empty();
        }
        List<Integer> ordered = sortedIndices(entries);
        Map<String, Integer> indexById = indexById(entries);
        Map<String, String> previousLeaders = leadersOf(previousLinks);
        int[] linkOf = surviveLinks(
                entries, ordered, indexById, previousLinks);
        List<Integer> roots = mergeRoots(
                entries, rootsOf(ordered, linkOf), linkOf, previousLeaders);
        return buildResult(entries, ordered, roots, linkOf);
    }

    private static Map<String, Integer> indexById(List<Entry> entries) {
        Map<String, Integer> indexById = new LinkedHashMap<String, Integer>(
                Math.max(4, entries.size() * 2));
        for (int index = 0; index < entries.size(); index++) {
            indexById.put(entries.get(index).id, Integer.valueOf(index));
        }
        return indexById;
    }

    private static int[] surviveLinks(
            List<Entry> entries, List<Integer> ordered,
            Map<String, Integer> indexById,
            Map<String, String> previousLinks) {
        int[] linkOf = new int[entries.size()];
        Arrays.fill(linkOf, -1);
        if (previousLinks == null || previousLinks.isEmpty()) {
            return linkOf;
        }
        for (Integer candidateValue : ordered) {
            int index = candidateValue.intValue();
            Entry candidate = entries.get(index);
            String anchorId = previousLinks.get(candidate.id);
            if (anchorId == null || anchorId.equals(candidate.id)) {
                continue;
            }
            Integer anchorIndex = indexById.get(anchorId);
            if (anchorIndex == null) {
                continue;
            }
            Entry anchor = entries.get(anchorIndex.intValue());
            if (candidate.canGroupWith(anchor)
                    && overlap(anchor, candidate)
                            >= LEAVE_OVERLAP_RATIO) {
                linkOf[index] = anchorIndex.intValue();
            }
        }
        return linkOf;
    }

    private static List<Integer> rootsOf(
            List<Integer> ordered, int[] linkOf) {
        List<Integer> roots = new ArrayList<Integer>();
        for (Integer candidateValue : ordered) {
            if (linkOf[candidateValue.intValue()] < 0) {
                roots.add(candidateValue);
            }
        }
        return roots;
    }

    private static List<Integer> mergeRoots(
            List<Entry> entries, List<Integer> roots, int[] linkOf,
            Map<String, String> previousLeaders) {
        boolean[] isSettled = new boolean[entries.size()];
        List<Integer> settled = new ArrayList<Integer>(roots.size());
        for (Integer rootValue : roots) {
            Entry root = entries.get(rootValue.intValue());
            boolean covered = false;
            for (Integer settledValue : settled) {
                Entry other = entries.get(settledValue.intValue());
                if (root.canGroupWith(other)
                        && overlap(other, root) >= threshold(
                        other.id, root.id, previousLeaders)) {
                    covered = true;
                    break;
                }
            }
            if (!covered) {
                isSettled[rootValue.intValue()] = true;
                settled.add(rootValue);
            }
        }
        for (Integer rootValue : roots) {
            int index = rootValue.intValue();
            if (isSettled[index]) {
                continue;
            }
            Entry root = entries.get(index);
            int chosen = -1;
            float chosenOverlap = 0.0F;
            for (Integer settledValue : settled) {
                Entry other = entries.get(settledValue.intValue());
                if (!root.canGroupWith(other)) {
                    continue;
                }
                float covered = overlap(other, root);
                if (covered > chosenOverlap && covered >= threshold(
                        other.id, root.id, previousLeaders)) {
                    chosenOverlap = covered;
                    chosen = settledValue.intValue();
                }
            }
            // Shouldn't happen. Leading itself is the safe answer, since a marker must never stop
            // being drawn.
            if (chosen < 0) {
                isSettled[index] = true;
                settled.add(rootValue);
            } else {
                linkOf[index] = chosen;
            }
        }
        return settled;
    }

    private static Map<String, String> leadersOf(
            Map<String, String> links) {
        if (links == null || links.isEmpty()) {
            return Collections.emptyMap();
        }
        LinkedHashMap<String, String> leaders =
                new LinkedHashMap<String, String>(links.size() * 2);
        for (Map.Entry<String, String> link : links.entrySet()) {
            String leader = link.getKey();
            for (int steps = 0; steps < links.size(); steps++) {
                String next = links.get(leader);
                if (next == null || next.equals(leader)) {
                    break;
                }
                leader = next;
            }
            leaders.put(link.getKey(), leader);
        }
        return leaders;
    }

    private static int rootIndex(int[] linkOf, int index) {
        int root = index;
        for (int steps = 0; steps < linkOf.length; steps++) {
            if (linkOf[root] < 0) {
                return root;
            }
            root = linkOf[root];
        }
        return index;
    }

    private static float threshold(
            String leaderId, String candidateId,
            Map<String, String> previousMembership) {
        if (previousMembership == null || previousMembership.isEmpty()) {
            return JOIN_OVERLAP_RATIO;
        }
        String candidateGroup = previousMembership.get(candidateId);
        if (candidateGroup == null) {
            return JOIN_OVERLAP_RATIO;
        }
        return candidateGroup.equals(leaderId)
                || candidateGroup.equals(previousMembership.get(leaderId))
                ? LEAVE_OVERLAP_RATIO : JOIN_OVERLAP_RATIO;
    }

    private static float overlap(Entry first, Entry second) {
        return overlapRatio(
                first.left, first.top, first.right, first.bottom,
                second.left, second.top, second.right, second.bottom);
    }

    private static Result buildResult(
            List<Entry> entries, List<Integer> ordered,
            List<Integer> roots, int[] linkOf) {
        int[] groupOfRoot = new int[entries.size()];
        Arrays.fill(groupOfRoot, -1);
        List<List<Integer>> groupMembers =
                new ArrayList<List<Integer>>(roots.size());
        for (Integer rootValue : roots) {
            groupOfRoot[rootValue.intValue()] = groupMembers.size();
            List<Integer> members = new ArrayList<Integer>();
            members.add(rootValue);
            groupMembers.add(members);
        }
        for (Integer candidateValue : ordered) {
            int index = candidateValue.intValue();
            int root = rootIndex(linkOf, index);
            if (root == index) {
                continue;
            }
            groupMembers.get(groupOfRoot[root]).add(candidateValue);
        }

        List<Group> groups = new ArrayList<Group>(groupMembers.size());
        LinkedHashMap<String, String> links =
                new LinkedHashMap<String, String>();
        LinkedHashMap<String, String> membership =
                new LinkedHashMap<String, String>();
        for (List<Integer> members : groupMembers) {
            int representative = members.get(0).intValue();
            groups.add(new Group(representative, members));
            if (members.size() <= 1) {
                continue;
            }
            String representativeId = entries.get(representative).id;
            for (Integer member : members) {
                int index = member.intValue();
                int anchor = linkOf[index] < 0 ? index : linkOf[index];
                links.put(entries.get(index).id,
                        entries.get(anchor).id);
                membership.put(entries.get(index).id, representativeId);
            }
        }
        return new Result(groups, links, membership);
    }

    private static List<Integer> sortedIndices(final List<Entry> entries) {
        List<Integer> ordered = new ArrayList<Integer>(entries.size());
        for (int index = 0; index < entries.size(); index++) {
            ordered.add(Integer.valueOf(index));
        }
        sortByRelevance(entries, ordered);
        return ordered;
    }

    private static void sortByRelevance(
            final List<Entry> entries, List<Integer> indices) {
        Collections.sort(indices, new Comparator<Integer>() {
            @Override
            public int compare(Integer left, Integer right) {
                return LostTalesMapMarkerGrouping.compare(
                        entries.get(left.intValue()),
                        entries.get(right.intValue()));
            }
        });
    }

    static Result ungroup(List<Entry> entries) {
        if (entries == null || entries.isEmpty()) {
            return Result.empty();
        }
        ArrayList<Group> groups = new ArrayList<Group>(entries.size());
        for (int index = 0; index < entries.size(); index++) {
            groups.add(new Group(index,
                    Collections.singletonList(Integer.valueOf(index))));
        }
        return new Result(groups,
                Collections.<String, String>emptyMap(),
                Collections.<String, String>emptyMap());
    }

    // A stack is ranked by its most relevant member, not its leader.
    static List<Integer> groupsBottomToTop(
            final List<Entry> entries, final List<Group> groups) {
        if (entries == null || entries.isEmpty()
                || groups == null || groups.isEmpty()) {
            return Collections.emptyList();
        }
        final int[] rankedBy = new int[groups.size()];
        for (int index = 0; index < groups.size(); index++) {
            rankedBy[index] = mostRelevantMember(
                    entries, groups.get(index));
        }
        ArrayList<Integer> ordered =
                new ArrayList<Integer>(groups.size());
        for (int index = 0; index < groups.size(); index++) {
            ordered.add(Integer.valueOf(index));
        }
        Collections.sort(ordered, new Comparator<Integer>() {
            @Override
            public int compare(Integer left, Integer right) {
                return -LostTalesMapMarkerGrouping.compare(
                        entries.get(rankedBy[left.intValue()]),
                        entries.get(rankedBy[right.intValue()]));
            }
        });
        return ordered;
    }

    private static int mostRelevantMember(
            List<Entry> entries, Group group) {
        int best = group.getRepresentativeIndex();
        for (Integer memberValue : group.getMemberIndices()) {
            int member = memberValue.intValue();
            if (compare(entries.get(member), entries.get(best)) < 0) {
                best = member;
            }
        }
        return best;
    }

    static Entry scaledAbout(
            Entry entry, float centerX, float centerY, float factor) {
        float halfWidth = (entry.right - entry.left) * 0.5F;
        float halfHeight = (entry.bottom - entry.top) * 0.5F;
        float scaledCenterX = centerX
                + ((entry.left + entry.right) * 0.5F - centerX) * factor;
        float scaledCenterY = centerY
                + ((entry.top + entry.bottom) * 0.5F - centerY) * factor;
        return new Entry(entry.id, entry.displayName,
                entry.relevanceRank, entry.category,
                scaledCenterX - halfWidth, scaledCenterY - halfHeight,
                scaledCenterX + halfWidth, scaledCenterY + halfHeight);
    }

    // Solved from both ends every frame, not accumulated, so a reversed transition just carries on.
    static void transitionPoint(
            float anchorX, float anchorY,
            float markerX, float markerY,
            float visibility, float[] result) {
        float eased = Math.max(0.0F, Math.min(1.0F, visibility));
        float deltaX = markerX - anchorX;
        float deltaY = markerY - anchorY;
        float x = anchorX + deltaX * eased;
        float y = anchorY + deltaY * eased;
        float length = (float)Math.sqrt(
                deltaX * deltaX + deltaY * deltaY);
        if (length > 0.0F) {
            float bow = Math.min(length * TRANSITION_ARC_RATIO,
                    TRANSITION_ARC_MAX_PIXELS)
                    * 4.0F * eased * (1.0F - eased);
            x += -deltaY / length * bow;
            y += deltaX / length * bow;
        }
        result[0] = x;
        result[1] = y;
    }

    static float overlapRatio(
            float firstLeft, float firstTop,
            float firstRight, float firstBottom,
            float secondLeft, float secondTop,
            float secondRight, float secondBottom) {
        float width = Math.min(firstRight, secondRight)
                - Math.max(firstLeft, secondLeft);
        float height = Math.min(firstBottom, secondBottom)
                - Math.max(firstTop, secondTop);
        if (width <= 0.0F || height <= 0.0F) {
            return 0.0F;
        }
        float firstArea = (firstRight - firstLeft)
                * (firstBottom - firstTop);
        float secondArea = (secondRight - secondLeft)
                * (secondBottom - secondTop);
        float smaller = Math.min(firstArea, secondArea);
        return smaller <= 0.0F ? 0.0F : width * height / smaller;
    }

    static int compare(Entry left, Entry right) {
        if (left.relevanceRank != right.relevanceRank) {
            return left.relevanceRank > right.relevanceRank ? -1 : 1;
        }
        int name = left.displayName.compareToIgnoreCase(right.displayName);
        if (name != 0) {
            return name;
        }
        name = left.displayName.compareTo(right.displayName);
        if (name != 0) {
            return name;
        }
        return left.id.compareTo(right.id);
    }

    static final class Entry {
        private final String id;
        private final String displayName;
        private final int relevanceRank;
        private final GroupingCategory category;
        private final float left;
        private final float top;
        private final float right;
        private final float bottom;

        Entry(String id, String displayName, int relevanceRank,
              GroupingCategory category,
              float left, float top, float right, float bottom) {
            this.id = normalize(id);
            String normalizedName = normalize(displayName);
            this.displayName = normalizedName.length() == 0
                    ? this.id : normalizedName;
            this.relevanceRank = relevanceRank;
            this.category = category == null
                    ? GroupingCategory.UNKNOWN : category;
            this.left = Math.min(left, right);
            this.top = Math.min(top, bottom);
            this.right = Math.max(left, right);
            this.bottom = Math.max(top, bottom);
        }

        GroupingCategory getGroupingCategory() {
            return this.category;
        }

        float getLeft() {
            return this.left;
        }

        float getTop() {
            return this.top;
        }

        boolean canGroupWith(Entry other) {
            return other != null
                    && this.category.canGroupWith(other.category);
        }

        private static String normalize(String value) {
            return value == null ? "" : value.trim();
        }
    }

    static final class Group {
        private final int representativeIndex;
        private final List<Integer> memberIndices;

        private Group(int representativeIndex, List<Integer> memberIndices) {
            this.representativeIndex = representativeIndex;
            this.memberIndices = Collections.unmodifiableList(
                    new ArrayList<Integer>(memberIndices));
        }

        int getRepresentativeIndex() { return this.representativeIndex; }
        List<Integer> getMemberIndices() { return this.memberIndices; }
        int size() { return this.memberIndices.size(); }

        int getCondensedMemberCount() {
            return Math.max(0, this.memberIndices.size() - MAX_FAN_MEMBERS);
        }

        int getCompanionSide(int candidateIndex) {
            if (this.memberIndices.size() > 1
                    && this.memberIndices.get(1).intValue()
                            == candidateIndex) {
                return -1;
            }
            if (this.memberIndices.size() > 2
                    && this.memberIndices.get(2).intValue()
                            == candidateIndex) {
                return 1;
            }
            return 0;
        }
    }

    static final class Result {
        private static final Result EMPTY = new Result(
                Collections.<Group>emptyList(),
                Collections.<String, String>emptyMap(),
                Collections.<String, String>emptyMap());
        private final List<Group> groups;
        private final Map<String, String> links;
        private final Map<String, String> membership;

        private Result(List<Group> groups, Map<String, String> links,
                       Map<String, String> membership) {
            this.groups = Collections.unmodifiableList(
                    new ArrayList<Group>(groups));
            this.links = Collections.unmodifiableMap(
                    new LinkedHashMap<String, String>(links));
            this.membership = Collections.unmodifiableMap(
                    new LinkedHashMap<String, String>(membership));
        }

        static Result empty() { return EMPTY; }
        List<Group> getGroups() { return this.groups; }

        Map<String, String> getLinks() { return this.links; }

        Map<String, String> getMembership() { return this.membership; }
    }
}
