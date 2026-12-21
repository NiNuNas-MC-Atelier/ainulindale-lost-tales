package com.ninuna.losttales.fellowship.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// Membership belongs to the character, not the account, and an account has at most one character in
// a fellowship. Every change goes through the fellowship service.
public final class Fellowship {

    public static final int CURRENT_DATA_VERSION = 2;
    // The limit for storage, the wire and every snapshot. LOTR's size setting decides when a
    // fellowship is full, never above this.
    public static final int MAX_MEMBERS = 50;
    public static final int MIN_MEMBER_LIMIT = 2;
    public static final int MAX_NAME_LENGTH = 32;
    public static final int MAX_FELLOWSHIPS_PER_IDENTITY = 8;

    private static final Comparator<FellowshipMember> MEMBER_ORDER = new Comparator<FellowshipMember>() {
        @Override
        public int compare(FellowshipMember left, FellowshipMember right) {
            if (left.getJoinedAt() < right.getJoinedAt()) {
                return -1;
            }
            if (left.getJoinedAt() > right.getJoinedAt()) {
                return 1;
            }
            return left.getIdentityId().toString().compareTo(right.getIdentityId().toString());
        }
    };

    private final UUID fellowshipId;
    private final long createdAt;
    private final Map<UUID, FellowshipMember> membersByIdentityId =
            new LinkedHashMap<UUID, FellowshipMember>();
    private final Set<UUID> guides = new LinkedHashSet<UUID>();
    private final Set<FellowshipSwitch> switchesOn = EnumSet.noneOf(FellowshipSwitch.class);

    private UUID leaderIdentityId;
    private long revision;
    private String name;
    private FellowshipIcon icon;

    public static Fellowship createNew(UUID fellowshipId, String name,
                                       FellowshipMember leader, long createdAt) {
        if (leader == null) {
            throw new IllegalArgumentException("leader must not be null");
        }
        return new Fellowship(fellowshipId, leader.getIdentityId(),
                Collections.singletonList(leader), Collections.<UUID>emptyList(),
                name, null, EnumSet.allOf(FellowshipSwitch.class), createdAt, 0L);
    }

    public Fellowship(UUID fellowshipId, UUID leaderIdentityId,
                      Iterable<FellowshipMember> members, Collection<UUID> guides,
                      String name, FellowshipIcon icon,
                      Set<FellowshipSwitch> switchesOn, long createdAt,
                      long revision) {
        if (fellowshipId == null) {
            throw new IllegalArgumentException("fellowshipId must not be null");
        }
        if (!isWellFormedName(name)) {
            throw new IllegalArgumentException("fellowship name is not well formed");
        }
        this.fellowshipId = fellowshipId;
        this.name = name;
        this.icon = icon;
        this.createdAt = Math.max(0L, createdAt);
        this.revision = Math.max(0L, revision);
        if (members != null) {
            for (FellowshipMember member : members) {
                if (member == null || this.membersByIdentityId.size() >= MAX_MEMBERS) {
                    continue;
                }
                if (!this.membersByIdentityId.containsKey(member.getIdentityId())) {
                    this.membersByIdentityId.put(member.getIdentityId(), member);
                }
            }
        }
        if (this.membersByIdentityId.isEmpty()) {
            throw new IllegalArgumentException("fellowship must contain at least one member");
        }
        if (leaderIdentityId == null || !this.membersByIdentityId.containsKey(leaderIdentityId)) {
            throw new IllegalArgumentException("leader must be a fellowship member");
        }
        this.leaderIdentityId = leaderIdentityId;
        if (guides != null) {
            for (UUID guide : guides) {
                if (guide != null && !guide.equals(leaderIdentityId)
                        && this.membersByIdentityId.containsKey(guide)) {
                    this.guides.add(guide);
                }
            }
        }
        if (switchesOn != null) {
            this.switchesOn.addAll(switchesOn);
        }
    }

    public UUID getFellowshipId() {
        return this.fellowshipId;
    }

    public UUID getLeaderIdentityId() {
        return this.leaderIdentityId;
    }

    public String getName() {
        return this.name;
    }

    public FellowshipIcon getIcon() {
        return this.icon;
    }

    public FellowshipMember getLeader() {
        return this.membersByIdentityId.get(this.leaderIdentityId);
    }

    public long getCreatedAt() {
        return this.createdAt;
    }

    public long getRevision() {
        return this.revision;
    }

    public int getMemberCount() {
        return this.membersByIdentityId.size();
    }

    public Set<UUID> getGuides() {
        return Collections.unmodifiableSet(new LinkedHashSet<UUID>(this.guides));
    }

    public boolean isLeader(UUID identityId) {
        return identityId != null && identityId.equals(this.leaderIdentityId);
    }

    public boolean isGuide(UUID identityId) {
        return identityId != null && this.guides.contains(identityId);
    }

    public boolean canManage(UUID identityId) {
        return isLeader(identityId) || isGuide(identityId);
    }

    public boolean isOn(FellowshipSwitch fellowshipSwitch) {
        return fellowshipSwitch != null && this.switchesOn.contains(fellowshipSwitch);
    }

    public Set<FellowshipSwitch> getSwitchesOn() {
        return this.switchesOn.isEmpty() ? EnumSet.noneOf(FellowshipSwitch.class)
                : EnumSet.copyOf(this.switchesOn);
    }

    public boolean isFull(int memberLimit) {
        return getMemberCount() >= clampMemberLimit(memberLimit);
    }

    public static int clampMemberLimit(int memberLimit) {
        return Math.max(MIN_MEMBER_LIMIT, Math.min(MAX_MEMBERS, memberLimit));
    }

    public static boolean isWellFormedName(String name) {
        if (name == null || name.length() == 0 || !name.equals(name.trim())
                || name.codePointCount(0, name.length()) > MAX_NAME_LENGTH) {
            return false;
        }
        for (int index = 0; index < name.length(); ) {
            int codePoint = name.codePointAt(index);
            int type = Character.getType(codePoint);
            if (codePoint == 0xA7 || Character.isISOControl(codePoint)
                    || type == Character.FORMAT
                    || type == Character.SURROGATE
                    || type == Character.LINE_SEPARATOR
                    || type == Character.PARAGRAPH_SEPARATOR
                    || type == Character.UNASSIGNED) {
                return false;
            }
            index += Character.charCount(codePoint);
        }
        return true;
    }

    public boolean containsMember(UUID identityId) {
        return identityId != null && this.membersByIdentityId.containsKey(identityId);
    }

    public FellowshipMember getMember(UUID identityId) {
        return identityId == null ? null : this.membersByIdentityId.get(identityId);
    }

    public boolean hasMemberOwnedBy(UUID ownerId) {
        return memberOwnedBy(ownerId) != null;
    }

    public FellowshipMember memberOwnedBy(UUID ownerId) {
        if (ownerId == null) {
            return null;
        }
        for (FellowshipMember member : this.membersByIdentityId.values()) {
            if (ownerId.equals(member.getOwnerId())) {
                return member;
            }
        }
        return null;
    }

    public boolean hasHeldMemberBesides(UUID identityId) {
        for (FellowshipMember member : this.membersByIdentityId.values()) {
            if (!member.isUnheld() && !member.getIdentityId().equals(identityId)) {
                return true;
            }
        }
        return false;
    }

    public static Map<UUID, Long> joinings(Iterable<Fellowship> fellowships,
                                           UUID identityId) {
        Map<UUID, Long> joined = new LinkedHashMap<UUID, Long>();
        if (fellowships == null || identityId == null) {
            return joined;
        }
        for (Fellowship fellowship : fellowships) {
            FellowshipMember member = fellowship == null ? null
                    : fellowship.getMember(identityId);
            if (member != null) {
                joined.put(fellowship.getFellowshipId(),
                        Long.valueOf(member.getJoinedAt()));
            }
        }
        return joined;
    }

    public List<FellowshipMember> getMembers() {
        ArrayList<FellowshipMember> members = new ArrayList<FellowshipMember>(this.membersByIdentityId.values());
        Collections.sort(members, MEMBER_ORDER);
        return Collections.unmodifiableList(members);
    }

    public FellowshipColor nextColor() {
        Map<FellowshipColor, Integer> worn =
                new EnumMap<FellowshipColor, Integer>(FellowshipColor.class);
        for (FellowshipMember member : this.membersByIdentityId.values()) {
            Integer count = worn.get(member.getColor());
            worn.put(member.getColor(), Integer.valueOf(count == null ? 1 : count.intValue() + 1));
        }
        FellowshipColor fewest = FellowshipColor.values()[0];
        int least = Integer.MAX_VALUE;
        for (FellowshipColor color : FellowshipColor.values()) {
            Integer count = worn.get(color);
            int each = count == null ? 0 : count.intValue();
            if (each < least) {
                least = each;
                fewest = color;
            }
        }
        return fewest;
    }

    public boolean isColorAvailable(FellowshipColor color, UUID exceptIdentityId) {
        if (color == null) {
            return false;
        }
        Set<FellowshipColor> wornByOthers = EnumSet.noneOf(FellowshipColor.class);
        for (FellowshipMember member : this.membersByIdentityId.values()) {
            if (exceptIdentityId == null || !exceptIdentityId.equals(member.getIdentityId())) {
                wornByOthers.add(member.getColor());
            }
        }
        return !wornByOthers.contains(color)
                || wornByOthers.size() >= FellowshipColor.values().length;
    }

    public boolean addMember(FellowshipMember member) {
        if (member == null || this.membersByIdentityId.containsKey(member.getIdentityId())
                || this.membersByIdentityId.size() >= MAX_MEMBERS) {
            return false;
        }
        this.membersByIdentityId.put(member.getIdentityId(), member);
        incrementRevision();
        return true;
    }

    public FellowshipMember removeMember(UUID identityId) {
        if (identityId == null || identityId.equals(this.leaderIdentityId)
                || !this.membersByIdentityId.containsKey(identityId)) {
            return null;
        }
        FellowshipMember removed = this.membersByIdentityId.remove(identityId);
        this.guides.remove(identityId);
        incrementRevision();
        return removed;
    }

    public boolean transferLeadership(UUID targetIdentityId) {
        if (targetIdentityId == null
                || targetIdentityId.equals(this.leaderIdentityId)
                || !this.membersByIdentityId.containsKey(targetIdentityId)) {
            return false;
        }
        this.leaderIdentityId = targetIdentityId;
        this.guides.remove(targetIdentityId);
        incrementRevision();
        return true;
    }

    public boolean setGuide(UUID identityId, boolean guide) {
        if (identityId == null || isLeader(identityId)
                || !this.membersByIdentityId.containsKey(identityId)) {
            return false;
        }
        boolean changed = guide ? this.guides.add(identityId)
                : this.guides.remove(identityId);
        if (changed) {
            incrementRevision();
        }
        return changed;
    }

    public boolean rename(String newName) {
        if (!isWellFormedName(newName)) {
            throw new IllegalArgumentException("fellowship name is not well formed");
        }
        if (newName.equals(this.name)) {
            return false;
        }
        this.name = newName;
        incrementRevision();
        return true;
    }

    public boolean setIcon(FellowshipIcon newIcon) {
        if (newIcon == null ? this.icon == null : newIcon.equals(this.icon)) {
            return false;
        }
        this.icon = newIcon;
        incrementRevision();
        return true;
    }

    public boolean setSwitch(FellowshipSwitch fellowshipSwitch, boolean on) {
        if (fellowshipSwitch == null) {
            return false;
        }
        boolean changed = on ? this.switchesOn.add(fellowshipSwitch)
                : this.switchesOn.remove(fellowshipSwitch);
        if (changed) {
            incrementRevision();
        }
        return changed;
    }

    public boolean changeMemberColor(UUID identityId, FellowshipColor color) {
        FellowshipMember member = getMember(identityId);
        if (member == null || color == null || member.getColor() == color
                || !isColorAvailable(color, identityId)) {
            return false;
        }
        this.membersByIdentityId.put(identityId, member.withColor(color));
        incrementRevision();
        return true;
    }

    public boolean refreshMemberIdentity(UUID identityId, UUID ownerId, String characterName) {
        FellowshipMember member = getMember(identityId);
        if (member == null || ownerId == null) {
            return false;
        }
        String safeName = characterName == null ? "" : characterName.trim();
        if (ownerId.equals(member.getOwnerId()) && safeName.equals(member.getCharacterName())) {
            return false;
        }
        this.membersByIdentityId.put(identityId, member.withIdentity(ownerId, safeName));
        incrementRevision();
        return true;
    }

    public boolean hasValidLeader() {
        return this.leaderIdentityId != null
                && this.membersByIdentityId.containsKey(this.leaderIdentityId);
    }

    private void incrementRevision() {
        if (this.revision < Long.MAX_VALUE) {
            this.revision++;
        }
    }
}
