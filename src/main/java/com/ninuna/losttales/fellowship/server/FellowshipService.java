package com.ninuna.losttales.fellowship.server;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.character.identity.PlayableIdentity;
import com.ninuna.losttales.character.identity.PlayableIdentityResolver;
import com.ninuna.losttales.character.identity.RoleplayCharacterIdentityHook;
import com.ninuna.losttales.character.lore.ownership.LoreCharacterOwnershipRecord;
import com.ninuna.losttales.character.lore.ownership.LoreCharacterOwnershipStorage;
import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.character.storage.CharacterIndex;
import com.ninuna.losttales.character.storage.CharacterStorage;
import com.ninuna.losttales.character.storage.CharacterWorldData;
import com.ninuna.losttales.character.validation.CharacterErrorId;
import com.ninuna.losttales.chat.profanity.ChatProfanityCatalog;
import com.ninuna.losttales.compat.lotr.LotrFellowshipRules;
import com.ninuna.losttales.fellowship.model.Fellowship;
import com.ninuna.losttales.fellowship.model.FellowshipColor;
import com.ninuna.losttales.fellowship.model.FellowshipMark;
import com.ninuna.losttales.fellowship.model.FellowshipMarkKind;
import com.ninuna.losttales.fellowship.model.FellowshipIcon;
import com.ninuna.losttales.fellowship.model.FellowshipMember;
import com.ninuna.losttales.fellowship.model.FellowshipSwitch;
import com.ninuna.losttales.fellowship.storage.FellowshipMarkStorage;
import com.ninuna.losttales.fellowship.storage.FellowshipMarkWorldData;
import com.ninuna.losttales.fellowship.storage.FellowshipInvitationWorldData;
import com.ninuna.losttales.fellowship.storage.FellowshipStorage;
import com.ninuna.losttales.fellowship.storage.FellowshipWorldData;
import com.ninuna.losttales.permission.LostTalesCapability;
import com.ninuna.losttales.permission.LostTalesPermissions;
import com.ninuna.losttales.util.LostTalesServerPlayers;
import cpw.mods.fml.common.FMLLog;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.common.DimensionManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// The one place fellowships change, on the server thread. Every changing method is synchronized, so
// requests in the same tick stay one step each. A change names the revision it was made against,
// and a fellowship changed since refuses it.
public final class FellowshipService {

    private static final int UUID_GENERATION_ATTEMPTS = 8;
    private static final FellowshipService INSTANCE = new FellowshipService();

    private final FellowshipInvitationCoordinator invitationCoordinator =
            new FellowshipInvitationCoordinator(this);

    private FellowshipService() {}

    public static FellowshipService getInstance() {
        return INSTANCE;
    }

    public synchronized FellowshipOperationResult createFellowship(EntityPlayerMP player,
                                                                   String requestedName) {
        ActiveIdentityContext context = resolveActiveIdentity(player);
        if (!context.isValid()) {
            return FellowshipOperationResult.failure(context.errorId, null);
        }
        FellowshipWorldData fellowshipData = getFellowshipData(player.worldObj);
        if (fellowshipData == null) {
            return FellowshipOperationResult.failure(FellowshipErrorId.INTERNAL_ERROR, null);
        }
        if (fellowshipData.isReadOnlyForNewerVersion()) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.FELLOWSHIP_STORAGE_READ_ONLY, null);
        }
        if (!ensureFellowshipIntegrity(player.worldObj, fellowshipData,
                context.characterData)) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.CHARACTER_STORAGE_READ_ONLY, null);
        }
        List<Fellowship> joined = fellowshipData.getFellowshipsForIdentity(
                context.gameplayId());
        FellowshipErrorId refusal = createRefusal(player, context.gameplayId(), joined);
        if (refusal != FellowshipErrorId.NONE) {
            return FellowshipOperationResult.failure(refusal, null);
        }
        String name = requestedName == null ? "" : requestedName.trim();
        FellowshipErrorId nameError = FellowshipNames.nameError(name, ChatProfanityCatalog.effective());
        if (nameError == FellowshipErrorId.NONE && hasFellowshipNamed(joined, name, null)) {
            nameError = FellowshipErrorId.NAME_IN_USE;
        }
        if (nameError != FellowshipErrorId.NONE) {
            return FellowshipOperationResult.failure(nameError, null);
        }

        UUID fellowshipId = createUniqueFellowshipId(fellowshipData);
        if (fellowshipId == null) {
            return FellowshipOperationResult.failure(FellowshipErrorId.INTERNAL_ERROR, null);
        }
        long now = System.currentTimeMillis();
        FellowshipMember leader = new FellowshipMember(context.gameplayId(),
                context.ownerId(), context.displayName, now, FellowshipColor.GREEN);
        Fellowship fellowship = Fellowship.createNew(fellowshipId, name, leader, now);
        try {
            fellowshipData.saveFellowship(fellowship);
            return FellowshipOperationResult.success(true, fellowship, leader);
        } catch (RuntimeException exception) {
            logFailure("create", player, exception);
            return FellowshipOperationResult.failure(FellowshipErrorId.INTERNAL_ERROR, null);
        }
    }

    public synchronized FellowshipOperationResult leaveFellowship(
            EntityPlayerMP player, UUID fellowshipId, long expectedFellowshipRevision) {
        FellowshipContext context = resolveFellowshipContext(player, fellowshipId,
                expectedFellowshipRevision);
        if (!context.isValid()) {
            return FellowshipOperationResult.failure(context.errorId, context.fellowship);
        }
        FellowshipInvitationWorldData invitationData =
                this.invitationCoordinator.getWritableData(player.worldObj);
        if (invitationData == null) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.INVITATION_STORAGE_READ_ONLY, context.fellowship);
        }
        UUID leavingIdentityId = context.gameplayId();
        Fellowship fellowship = context.fellowship;
        FellowshipMember leaving = fellowship.getMember(leavingIdentityId);
        boolean leaderLeaving = fellowship.isLeader(leavingIdentityId);
        if (leaderLeaving && fellowship.getMemberCount() > 1) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.LEADER_MUST_HAND_OVER, fellowship);
        }
        takeBackInvitationsOf(invitationData, fellowship, leavingIdentityId);
        if (fellowship.getMemberCount() == 1) {
            invitationData.removeInvitationsForFellowship(fellowship.getFellowshipId());
            context.fellowshipData.removeFellowship(fellowship.getFellowshipId());
            forgetMarks(player.worldObj, fellowship.getFellowshipId());
            return FellowshipOperationResult.disbanded(fellowship, leaving);
        }
        fellowship.removeMember(leavingIdentityId);
        context.fellowshipData.saveFellowship(fellowship);
        return FellowshipOperationResult.success(true, fellowship, leaving);
    }

    // As in LOTR. Not the leader, and not themselves, since they leave instead.
    public synchronized FellowshipOperationResult removeMember(
            EntityPlayerMP player, UUID fellowshipId, long expectedFellowshipRevision,
            UUID targetIdentityId) {
        FellowshipContext context = resolveFellowshipContext(player, fellowshipId,
                expectedFellowshipRevision);
        if (!context.isValid()) {
            return FellowshipOperationResult.failure(context.errorId, context.fellowship);
        }
        Fellowship fellowship = context.fellowship;
        if (!fellowship.canManage(context.gameplayId())) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.NOT_LEADER_OR_GUIDE, fellowship);
        }
        FellowshipMember target = fellowship.getMember(targetIdentityId);
        if (target == null) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.TARGET_NOT_MEMBER, fellowship);
        }
        if (fellowship.isLeader(targetIdentityId)) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.CANNOT_REMOVE_LEADER, fellowship);
        }
        if (targetIdentityId.equals(context.gameplayId())) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.INVALID_TARGET, fellowship);
        }
        FellowshipInvitationWorldData invitationData =
                this.invitationCoordinator.getWritableData(player.worldObj);
        if (invitationData == null) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.INVITATION_STORAGE_READ_ONLY, fellowship);
        }
        takeBackInvitationsOf(invitationData, fellowship, targetIdentityId);
        fellowship.removeMember(targetIdentityId);
        context.fellowshipData.saveFellowship(fellowship);
        return FellowshipOperationResult.success(true, fellowship, target);
    }

    public synchronized FellowshipOperationResult disbandFellowship(
            EntityPlayerMP player, UUID fellowshipId, long expectedFellowshipRevision) {
        FellowshipContext context = resolveFellowshipContext(player, fellowshipId,
                expectedFellowshipRevision);
        if (!context.isValid()) {
            return FellowshipOperationResult.failure(context.errorId, context.fellowship);
        }
        Fellowship fellowship = context.fellowship;
        if (!fellowship.isLeader(context.gameplayId())) {
            return FellowshipOperationResult.failure(FellowshipErrorId.NOT_LEADER, fellowship);
        }
        FellowshipInvitationWorldData invitationData =
                this.invitationCoordinator.getWritableData(player.worldObj);
        if (invitationData == null) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.INVITATION_STORAGE_READ_ONLY, fellowship);
        }
        invitationData.removeInvitationsForFellowship(fellowship.getFellowshipId());
        context.fellowshipData.removeFellowship(fellowship.getFellowshipId());
        forgetMarks(player.worldObj, fellowship.getFellowshipId());
        return FellowshipOperationResult.disbanded(fellowship, fellowship.getLeader());
    }

    // The old leader is no guide, so the invitations it sent are taken back.
    public synchronized FellowshipOperationResult transferLeadership(
            EntityPlayerMP player, UUID fellowshipId, long expectedFellowshipRevision,
            UUID targetIdentityId) {
        FellowshipContext context = resolveFellowshipContext(player, fellowshipId,
                expectedFellowshipRevision);
        if (!context.isValid()) {
            return FellowshipOperationResult.failure(context.errorId, context.fellowship);
        }
        Fellowship fellowship = context.fellowship;
        if (!fellowship.isLeader(context.gameplayId())) {
            return FellowshipOperationResult.failure(FellowshipErrorId.NOT_LEADER, fellowship);
        }
        FellowshipMember target = fellowship.getMember(targetIdentityId);
        if (target == null) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.TARGET_NOT_MEMBER, fellowship);
        }
        if (fellowship.isLeader(targetIdentityId)) {
            return FellowshipOperationResult.success(false, fellowship, target);
        }
        if (target.isUnheld()) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.INVALID_TARGET, fellowship);
        }
        if (countLed(context.fellowshipData.getFellowshipsForIdentity(targetIdentityId),
                targetIdentityId) >= leadLimitOf(player.worldObj, target)) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.LEAD_LIMIT_REACHED, fellowship);
        }
        FellowshipInvitationWorldData invitationData =
                this.invitationCoordinator.getWritableData(player.worldObj);
        if (invitationData == null) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.INVITATION_STORAGE_READ_ONLY, fellowship);
        }
        if (!handOver(fellowship, invitationData, context.gameplayId(), targetIdentityId)) {
            return FellowshipOperationResult.success(false, fellowship, target);
        }
        context.fellowshipData.saveFellowship(fellowship);
        return FellowshipOperationResult.success(true, fellowship, target);
    }

    public synchronized FellowshipOperationResult setGuide(
            EntityPlayerMP player, UUID fellowshipId, long expectedFellowshipRevision,
            UUID targetIdentityId, boolean guide) {
        FellowshipContext context = resolveFellowshipContext(player, fellowshipId,
                expectedFellowshipRevision);
        if (!context.isValid()) {
            return FellowshipOperationResult.failure(context.errorId, context.fellowship);
        }
        Fellowship fellowship = context.fellowship;
        if (!fellowship.isLeader(context.gameplayId())) {
            return FellowshipOperationResult.failure(FellowshipErrorId.NOT_LEADER, fellowship);
        }
        FellowshipMember target = fellowship.getMember(targetIdentityId);
        if (target == null) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.TARGET_NOT_MEMBER, fellowship);
        }
        if (fellowship.isLeader(targetIdentityId)) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.INVALID_TARGET, fellowship);
        }
        FellowshipInvitationWorldData invitationData = null;
        if (!guide) {
            invitationData = this.invitationCoordinator.getWritableData(player.worldObj);
            if (invitationData == null) {
                return FellowshipOperationResult.failure(
                        FellowshipErrorId.INVITATION_STORAGE_READ_ONLY, fellowship);
            }
        }
        if (!changeGuide(fellowship, invitationData, targetIdentityId, guide)) {
            return FellowshipOperationResult.success(false, fellowship, target);
        }
        context.fellowshipData.saveFellowship(fellowship);
        return FellowshipOperationResult.success(true, fellowship, target);
    }

    static boolean handOver(Fellowship fellowship, FellowshipInvitationWorldData invitations,
                            UUID from, UUID to) {
        if (!fellowship.transferLeadership(to)) {
            return false;
        }
        takeBackInvitationsOf(invitations, fellowship, from);
        return true;
    }

    // A guide made a plain member takes back the invitations they sent, so invitations must be
    // writable then.
    static boolean changeGuide(Fellowship fellowship, FellowshipInvitationWorldData invitations,
                               UUID member, boolean guide) {
        if (!fellowship.setGuide(member, guide)) {
            return false;
        }
        if (!guide) {
            takeBackInvitationsOf(invitations, fellowship, member);
        }
        return true;
    }

    private static void takeBackInvitationsOf(FellowshipInvitationWorldData invitations,
                                              Fellowship fellowship, UUID member) {
        invitations.removeInvitationsSentBy(fellowship.getFellowshipId(), member);
    }

    public synchronized FellowshipOperationResult setMemberColor(
            EntityPlayerMP player, UUID fellowshipId, long expectedFellowshipRevision,
            FellowshipColor color) {
        FellowshipContext context = resolveFellowshipContext(player, fellowshipId,
                expectedFellowshipRevision);
        if (!context.isValid()) {
            return FellowshipOperationResult.failure(context.errorId, context.fellowship);
        }
        if (color == null) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.INVALID_COLOR, context.fellowship);
        }
        UUID identityId = context.gameplayId();
        Fellowship fellowship = context.fellowship;
        FellowshipMember member = fellowship.getMember(identityId);
        if (member.getColor() == color) {
            return FellowshipOperationResult.success(false, fellowship, member);
        }
        if (!fellowship.isColorAvailable(color, identityId)) {
            return FellowshipOperationResult.failure(FellowshipErrorId.COLOR_IN_USE, fellowship);
        }
        fellowship.changeMemberColor(identityId, color);
        context.fellowshipData.saveFellowship(fellowship);
        return FellowshipOperationResult.success(true, fellowship,
                fellowship.getMember(identityId));
    }

    public synchronized FellowshipOperationResult renameFellowship(
            EntityPlayerMP player, UUID fellowshipId, long expectedFellowshipRevision,
            String requestedName) {
        FellowshipContext context = resolveFellowshipContext(player, fellowshipId,
                expectedFellowshipRevision);
        if (!context.isValid()) {
            return FellowshipOperationResult.failure(context.errorId, context.fellowship);
        }
        Fellowship fellowship = context.fellowship;
        if (!fellowship.isLeader(context.gameplayId())) {
            return FellowshipOperationResult.failure(FellowshipErrorId.NOT_LEADER, fellowship);
        }
        String name = requestedName == null ? "" : requestedName.trim();
        FellowshipErrorId nameError = FellowshipNames.nameError(name, ChatProfanityCatalog.effective());
        if (nameError == FellowshipErrorId.NONE
                && isNameTakenByMember(context.fellowshipData, fellowship, name)) {
            nameError = FellowshipErrorId.NAME_IN_USE;
        }
        if (nameError != FellowshipErrorId.NONE) {
            return FellowshipOperationResult.failure(nameError, fellowship);
        }
        FellowshipMember leader = fellowship.getLeader();
        if (!fellowship.rename(name)) {
            return FellowshipOperationResult.success(false, fellowship, leader);
        }
        context.fellowshipData.saveFellowship(fellowship);
        return FellowshipOperationResult.success(true, fellowship, leader);
    }

    public synchronized FellowshipOperationResult placeMark(
            EntityPlayerMP player, UUID fellowshipId, long expectedFellowshipRevision,
            String requestedName, int dimensionId, double x, double z) {
        MarkContext context = resolveMarkContext(player, fellowshipId,
                expectedFellowshipRevision, dimensionId, x, z);
        if (context.errorId != FellowshipErrorId.NONE) {
            return FellowshipOperationResult.failure(context.errorId,
                    context.fellowship);
        }
        String name = requestedName == null ? "" : requestedName.trim();
        FellowshipErrorId nameError = FellowshipNames.markNameError(name,
                ChatProfanityCatalog.effective());
        if (nameError != FellowshipErrorId.NONE) {
            return FellowshipOperationResult.failure(nameError, context.fellowship);
        }
        if (context.marks.getMarks(fellowshipId).size()
                >= FellowshipMark.MAX_PER_FELLOWSHIP) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.TOO_MANY_MARKS, context.fellowship);
        }
        UUID markId = UUID.randomUUID();
        while (context.marks.getMark(markId) != null) {
            markId = UUID.randomUUID();
        }
        FellowshipMark placed = FellowshipMark.ofFellowship(markId, fellowshipId, name,
                context.placer, dimensionId, quantizeTrackingCoordinate(x),
                quantizeTrackingCoordinate(z), System.currentTimeMillis());
        context.marks.saveMark(placed);
        return FellowshipOperationResult.markChanged(context.fellowship,
                context.fellowship.getMember(context.placer), placed);
    }

    public synchronized FellowshipOperationResult moveMark(
            EntityPlayerMP player, UUID fellowshipId, long expectedFellowshipRevision,
            UUID markId, int dimensionId, double x, double z) {
        MarkContext context = resolveMarkContext(player, fellowshipId,
                expectedFellowshipRevision, dimensionId, x, z);
        if (context.errorId != FellowshipErrorId.NONE) {
            return FellowshipOperationResult.failure(context.errorId,
                    context.fellowship);
        }
        FellowshipMark mark = fellowshipMarkOf(context.marks, markId, fellowshipId);
        if (mark == null) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.MARK_NOT_FOUND, context.fellowship);
        }
        FellowshipMark moved = mark.movedTo(dimensionId,
                quantizeTrackingCoordinate(x), quantizeTrackingCoordinate(z),
                context.placer, System.currentTimeMillis());
        context.marks.saveMark(moved);
        return FellowshipOperationResult.markChanged(context.fellowship,
                context.fellowship.getMember(context.placer), moved);
    }

    public synchronized FellowshipOperationResult removeMark(
            EntityPlayerMP player, UUID fellowshipId, long expectedFellowshipRevision,
            UUID markId) {
        FellowshipContext context = resolveFellowshipContext(player, fellowshipId,
                expectedFellowshipRevision);
        if (!context.isValid()) {
            return FellowshipOperationResult.failure(context.errorId, context.fellowship);
        }
        Fellowship fellowship = context.fellowship;
        if (!fellowship.canManage(context.gameplayId())) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.NOT_LEADER_OR_GUIDE, fellowship);
        }
        FellowshipMarkWorldData marks = getWritableMarkData(player.worldObj);
        if (marks == null) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.MARK_STORAGE_READ_ONLY, fellowship);
        }
        FellowshipMark mark = fellowshipMarkOf(marks, markId, fellowshipId);
        if (mark == null) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.MARK_NOT_FOUND, fellowship);
        }
        marks.removeMark(markId);
        return FellowshipOperationResult.markChanged(fellowship,
                fellowship.getMember(context.gameplayId()), mark);
    }

    private MarkContext resolveMarkContext(EntityPlayerMP player, UUID fellowshipId,
                                           long expectedFellowshipRevision,
                                           int dimensionId, double x, double z) {
        FellowshipContext context = resolveFellowshipContext(player, fellowshipId,
                expectedFellowshipRevision);
        if (!context.isValid()) {
            return new MarkContext(context.errorId, context.fellowship, null, null);
        }
        Fellowship fellowship = context.fellowship;
        if (!fellowship.canManage(context.gameplayId())) {
            return new MarkContext(FellowshipErrorId.NOT_LEADER_OR_GUIDE, fellowship,
                    null, null);
        }
        if (dimensionId != player.dimension
                || !DimensionManager.isDimensionRegistered(dimensionId)
                || !FellowshipMark.isValidPosition(x, z)) {
            return new MarkContext(FellowshipErrorId.INVALID_MARKER_POSITION,
                    fellowship, null, null);
        }
        FellowshipMarkWorldData marks = getWritableMarkData(player.worldObj);
        if (marks == null) {
            return new MarkContext(FellowshipErrorId.MARK_STORAGE_READ_ONLY,
                    fellowship, null, null);
        }
        return new MarkContext(FellowshipErrorId.NONE, fellowship, marks,
                context.gameplayId());
    }

    static FellowshipMark fellowshipMarkOf(FellowshipMarkWorldData marks, UUID markId,
                                           UUID fellowshipId) {
        FellowshipMark mark = marks == null ? null : marks.getMark(markId);
        return mark != null && mark.getKind() == FellowshipMarkKind.FELLOWSHIP
                && mark.getFellowshipId().equals(fellowshipId) ? mark : null;
    }

    private static final class MarkContext {
        final FellowshipErrorId errorId;
        final Fellowship fellowship;
        final FellowshipMarkWorldData marks;
        final UUID placer;

        MarkContext(FellowshipErrorId errorId, Fellowship fellowship,
                    FellowshipMarkWorldData marks, UUID placer) {
            this.errorId = errorId;
            this.fellowship = fellowship;
            this.marks = marks;
            this.placer = placer;
        }
    }

    public synchronized List<FellowshipMark> marksSeenBy(World world,
                                                         FellowshipInvitationState state) {
        FellowshipMarkWorldData data = state == null || !state.isSuccessful()
                ? null : getMarkData(world);
        if (data == null || data.isReadOnlyForNewerVersion()) {
            return Collections.<FellowshipMark>emptyList();
        }
        List<FellowshipMark> seen = new ArrayList<FellowshipMark>();
        Fellowship travelling = null;
        for (Fellowship fellowship : state.getFellowships()) {
            seen.addAll(data.getMarks(fellowship.getFellowshipId()));
            if (fellowship.getFellowshipId().equals(state.getTravellingFellowshipId())) {
                travelling = fellowship;
            }
        }
        if (travelling == null) {
            FellowshipMark own = data.getGoHere(state.getActiveIdentityId());
            if (own != null) {
                seen.add(own);
            }
            return seen;
        }
        for (FellowshipMember member : travelling.getMembers()) {
            FellowshipMark goHere = data.getGoHere(member.getIdentityId());
            if (goHere != null) {
                seen.add(goHere);
            }
        }
        return seen;
    }

    private void forgetMarks(World world, UUID fellowshipId) {
        FellowshipMarkWorldData data = getWritableMarkData(world);
        if (data != null) {
            data.removeMarksOf(fellowshipId);
        }
    }

    // Only the item's name and damage value are kept.
    public synchronized FellowshipOperationResult setIcon(
            EntityPlayerMP player, UUID fellowshipId, long expectedFellowshipRevision) {
        FellowshipContext context = resolveFellowshipContext(player, fellowshipId,
                expectedFellowshipRevision);
        if (!context.isValid()) {
            return FellowshipOperationResult.failure(context.errorId, context.fellowship);
        }
        Fellowship fellowship = context.fellowship;
        if (!fellowship.canManage(context.gameplayId())) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.NOT_LEADER_OR_GUIDE, fellowship);
        }
        FellowshipIcon icon = iconOf(player.getHeldItem());
        FellowshipMember member = fellowship.getMember(context.gameplayId());
        if (!fellowship.setIcon(icon)) {
            return FellowshipOperationResult.success(false, fellowship, member);
        }
        context.fellowshipData.saveFellowship(fellowship);
        return FellowshipOperationResult.success(true, fellowship, member);
    }

    static FellowshipIcon iconOf(ItemStack held) {
        if (held == null || held.getItem() == null) {
            return null;
        }
        Object name = Item.itemRegistry.getNameForObject(held.getItem());
        int damage = Math.max(0, held.getItemDamage());
        return name != null && FellowshipIcon.isWellFormed(String.valueOf(name), damage)
                ? new FellowshipIcon(String.valueOf(name), damage) : null;
    }

    // Only the leader can use the map switch. The others are for the leader and guides, as in LOTR.
    public synchronized FellowshipOperationResult setSwitch(
            EntityPlayerMP player, UUID fellowshipId, long expectedFellowshipRevision,
            FellowshipSwitch fellowshipSwitch, boolean on) {
        FellowshipContext context = resolveFellowshipContext(player, fellowshipId,
                expectedFellowshipRevision);
        if (!context.isValid()) {
            return FellowshipOperationResult.failure(context.errorId, context.fellowship);
        }
        Fellowship fellowship = context.fellowship;
        if (fellowshipSwitch == null) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.MALFORMED_REQUEST, fellowship);
        }
        UUID identityId = context.gameplayId();
        if (fellowshipSwitch.isLeaderOnly() ? !fellowship.isLeader(identityId)
                : !fellowship.canManage(identityId)) {
            return FellowshipOperationResult.failure(fellowshipSwitch.isLeaderOnly()
                    ? FellowshipErrorId.NOT_LEADER
                    : FellowshipErrorId.NOT_LEADER_OR_GUIDE, fellowship);
        }
        FellowshipMember member = fellowship.getMember(identityId);
        if (!fellowship.setSwitch(fellowshipSwitch, on)) {
            return FellowshipOperationResult.success(false, fellowship, member);
        }
        context.fellowshipData.saveFellowship(fellowship);
        return FellowshipOperationResult.success(true, fellowship, member);
    }

    public synchronized FellowshipOperationResult setTravelling(
            EntityPlayerMP player, UUID fellowshipId, long expectedFellowshipRevision) {
        FellowshipContext context = resolveFellowshipContext(player, fellowshipId,
                expectedFellowshipRevision);
        if (!context.isValid()) {
            return FellowshipOperationResult.failure(context.errorId, context.fellowship);
        }
        Fellowship before = context.fellowshipData.getTravellingFellowship(
                context.gameplayId());
        FellowshipMember member = context.fellowship.getMember(context.gameplayId());
        if (before != null && before.getFellowshipId().equals(fellowshipId)) {
            context.fellowshipData.setTravelling(context.gameplayId(), fellowshipId);
            return FellowshipOperationResult.success(false, context.fellowship, member);
        }
        context.fellowshipData.setTravelling(context.gameplayId(), fellowshipId);
        return FellowshipOperationResult.success(true, context.fellowship, member);
    }

    static boolean hasFellowshipNamed(List<Fellowship> fellowships, String name,
                                      UUID except) {
        String wanted = name.toLowerCase(Locale.ROOT);
        for (Fellowship fellowship : fellowships) {
            if (!fellowship.getFellowshipId().equals(except)
                    && fellowship.getName().toLowerCase(Locale.ROOT).equals(wanted)) {
                return true;
            }
        }
        return false;
    }

    static boolean isNameTakenByMember(FellowshipWorldData data, Fellowship fellowship,
                                       String name) {
        for (FellowshipMember member : fellowship.getMembers()) {
            if (hasFellowshipNamed(data.getFellowshipsForIdentity(member.getIdentityId()),
                    name, fellowship.getFellowshipId())) {
                return true;
            }
        }
        return false;
    }

    static FellowshipErrorId createRefusal(EntityPlayerMP player, UUID identityId,
                                           List<Fellowship> joined) {
        boolean mayMake = LotrFellowshipRules.creationEnabled()
                || LostTalesPermissions.has(player, LostTalesCapability.FELLOWSHIP_ADMIN);
        return createRefusal(mayMake, joined.size(), countLed(joined, identityId),
                mayMake ? LotrFellowshipRules.leadLimit(player)
                        : LotrFellowshipRules.LEAST_LEAD_LIMIT);
    }

    static FellowshipErrorId createRefusal(boolean mayMake, int joined, int led,
                                           int leadLimit) {
        if (!mayMake) {
            return FellowshipErrorId.CREATION_DISABLED;
        }
        if (joined >= Fellowship.MAX_FELLOWSHIPS_PER_IDENTITY) {
            return FellowshipErrorId.TOO_MANY_FELLOWSHIPS;
        }
        if (led >= leadLimit) {
            return FellowshipErrorId.LEAD_LIMIT_REACHED;
        }
        return FellowshipErrorId.NONE;
    }

    private static int countLed(List<Fellowship> fellowships, UUID identityId) {
        int led = 0;
        for (Fellowship fellowship : fellowships) {
            if (fellowship.isLeader(identityId)) {
                led++;
            }
        }
        return led;
    }

    private int leadLimitOf(World world, FellowshipMember member) {
        EntityPlayerMP player = LostTalesServerPlayers.findOnline(member.getOwnerId());
        if (player != null) {
            ActiveIdentityContext active = resolveActiveIdentity(player);
            if (active.isValid() && member.getIdentityId().equals(active.gameplayId())) {
                return LotrFellowshipRules.leadLimit(player);
            }
        }
        return FellowshipLeadLimits.savedLimitOf(world, member);
    }

    private LeadLimits leadLimitsIn(final World world) {
        return new LeadLimits() {
            @Override
            public int of(FellowshipMember member) {
                return leadLimitOf(world, member);
            }
        };
    }

    // The lead goes to whoever joined first among the others who can still lead another fellowship,
    // otherwise to whoever joined first. The limit only orders the choice, so a fellowship never
    // ends because nobody may lead one more.
    static UUID successorOf(FellowshipWorldData data, Fellowship fellowship, UUID leaving,
                            LeadLimits limits) {
        UUID first = null;
        for (FellowshipMember member : fellowship.getMembers()) {
            UUID identityId = member.getIdentityId();
            if (identityId.equals(leaving) || member.isUnheld()) {
                continue;
            }
            if (first == null) {
                first = identityId;
            }
            if (countLed(data.getFellowshipsForIdentity(identityId), identityId)
                    < limits.of(member)) {
                return identityId;
            }
        }
        return first;
    }

    interface LeadLimits {
        int of(FellowshipMember member);
    }

    public static int memberLimit() {
        return LotrFellowshipRules.memberLimit();
    }

    public synchronized FellowshipOperationResult setGoHere(
            EntityPlayerMP player,
            boolean hasMarkerPosition, int markerDimensionId,
            double markerX, double markerZ) {
        ActiveIdentityContext active = resolveActiveIdentity(player);
        if (!active.isValid()) {
            return FellowshipOperationResult.failure(active.errorId, null);
        }
        UUID identityId = active.gameplayId();
        Fellowship fellowship = travellingFellowshipOf(player.worldObj, identityId);
        if (player.isDead || !player.isEntityAlive()
                || !hasMarkerPosition
                || markerDimensionId != player.dimension
                || !DimensionManager.isDimensionRegistered(markerDimensionId)
                || !FellowshipMark.isValidPosition(markerX, markerZ)) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.INVALID_MARKER_POSITION, fellowship);
        }
        FellowshipMarkWorldData marks = getWritableMarkData(player.worldObj);
        if (marks == null) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.MARK_STORAGE_READ_ONLY, fellowship);
        }
        double x = quantizeTrackingCoordinate(markerX);
        double z = quantizeTrackingCoordinate(markerZ);
        FellowshipMark previous = marks.getGoHere(identityId);
        FellowshipMember member = fellowship == null ? null : fellowship.getMember(identityId);
        if (previous != null && previous.standsAt(markerDimensionId, x, z)) {
            return FellowshipOperationResult.success(false, fellowship, member);
        }
        long now = System.currentTimeMillis();
        FellowshipMark placed;
        if (previous != null) {
            placed = previous.movedTo(markerDimensionId, x, z, identityId, now);
        } else {
            UUID markId = UUID.randomUUID();
            while (marks.getMark(markId) != null) {
                markId = UUID.randomUUID();
            }
            placed = FellowshipMark.goHere(markId, identityId, markerDimensionId, x, z, now);
        }
        marks.saveMark(placed);
        return FellowshipOperationResult.success(true, fellowship, member);
    }

    public synchronized FellowshipOperationResult removeGoHere(EntityPlayerMP player) {
        ActiveIdentityContext active = resolveActiveIdentity(player);
        if (!active.isValid()) {
            return FellowshipOperationResult.failure(active.errorId, null);
        }
        UUID identityId = active.gameplayId();
        Fellowship fellowship = travellingFellowshipOf(player.worldObj, identityId);
        FellowshipMarkWorldData marks = getWritableMarkData(player.worldObj);
        if (marks == null) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.MARK_STORAGE_READ_ONLY, fellowship);
        }
        FellowshipMember member = fellowship == null ? null : fellowship.getMember(identityId);
        FellowshipMark goHere = marks.getGoHere(identityId);
        if (goHere == null) {
            return FellowshipOperationResult.success(false, fellowship, member);
        }
        marks.removeMark(goHere.getMarkId());
        return FellowshipOperationResult.success(true, fellowship, member);
    }

    private Fellowship travellingFellowshipOf(World world, UUID identityId) {
        FellowshipWorldData fellowshipData = getFellowshipData(world);
        return fellowshipData == null || fellowshipData.isReadOnlyForNewerVersion() ? null
                : fellowshipData.getTravellingFellowship(identityId);
    }

    public synchronized FellowshipInvitationOperationResult invitePlayer(
            EntityPlayerMP player, UUID fellowshipId, long expectedFellowshipRevision,
            String targetName) {
        FellowshipContext context = resolveFellowshipContext(player, fellowshipId,
                expectedFellowshipRevision);
        if (!context.isValid()) {
            return FellowshipInvitationOperationResult.failure(
                    context.errorId, context.fellowship, null);
        }
        if (!context.fellowship.canManage(context.gameplayId())) {
            return FellowshipInvitationOperationResult.failure(
                    FellowshipErrorId.NOT_LEADER_OR_GUIDE, context.fellowship, null);
        }
        return this.invitationCoordinator.invitePlayer(player, context.active,
                context.fellowshipData, context.fellowship, targetName);
    }

    public synchronized FellowshipInvitationOperationResult acceptInvitation(
            EntityPlayerMP player, UUID invitationId) {
        ActiveIdentityContext active = resolveActiveIdentity(player);
        if (!active.isValid()) {
            return FellowshipInvitationOperationResult.failure(active.errorId, null, null);
        }
        FellowshipWorldData fellowshipData = getFellowshipData(player.worldObj);
        if (fellowshipData == null) {
            return FellowshipInvitationOperationResult.failure(
                    FellowshipErrorId.INTERNAL_ERROR, null, null);
        }
        if (fellowshipData.isReadOnlyForNewerVersion()) {
            return FellowshipInvitationOperationResult.failure(
                    FellowshipErrorId.FELLOWSHIP_STORAGE_READ_ONLY, null, null);
        }
        if (!ensureFellowshipIntegrity(player.worldObj, fellowshipData,
                active.characterData)) {
            return FellowshipInvitationOperationResult.failure(
                    FellowshipErrorId.CHARACTER_STORAGE_READ_ONLY, null, null);
        }
        return this.invitationCoordinator.acceptInvitation(player, active,
                fellowshipData, invitationId);
    }

    public synchronized FellowshipInvitationOperationResult declineInvitation(
            EntityPlayerMP player, UUID invitationId) {
        ActiveIdentityContext active = resolveActiveIdentity(player);
        if (!active.isValid()) {
            return FellowshipInvitationOperationResult.failure(active.errorId, null, null);
        }
        return this.invitationCoordinator.declineInvitation(player, active, invitationId);
    }

    public synchronized FellowshipInvitationOperationResult cancelInvitation(
            EntityPlayerMP player, UUID fellowshipId, long expectedFellowshipRevision,
            UUID invitationId) {
        FellowshipContext context = resolveFellowshipContext(player, fellowshipId,
                expectedFellowshipRevision);
        if (!context.isValid()) {
            return FellowshipInvitationOperationResult.failure(
                    context.errorId, context.fellowship, null);
        }
        if (!context.fellowship.canManage(context.gameplayId())) {
            return FellowshipInvitationOperationResult.failure(
                    FellowshipErrorId.NOT_LEADER_OR_GUIDE, context.fellowship, null);
        }
        return this.invitationCoordinator.cancelInvitation(player, context.fellowship,
                invitationId);
    }

    public synchronized FellowshipInvitationState getInvitationState(EntityPlayerMP player) {
        return getInvitationState(player, true);
    }

    synchronized FellowshipInvitationState getInvitationState(EntityPlayerMP player,
                                                              boolean prune) {
        ActiveIdentityContext active = resolveActiveIdentity(player);
        if (!active.isValid()) {
            return FellowshipInvitationState.failure(active.errorId);
        }
        FellowshipWorldData fellowshipData = getFellowshipData(player.worldObj);
        if (fellowshipData == null) {
            return FellowshipInvitationState.failure(FellowshipErrorId.INTERNAL_ERROR);
        }
        if (fellowshipData.isReadOnlyForNewerVersion()) {
            return FellowshipInvitationState.failure(
                    FellowshipErrorId.FELLOWSHIP_STORAGE_READ_ONLY);
        }
        if (!ensureFellowshipIntegrity(player.worldObj, fellowshipData,
                active.characterData)) {
            return FellowshipInvitationState.failure(
                    FellowshipErrorId.CHARACTER_STORAGE_READ_ONLY);
        }
        return this.invitationCoordinator.getInvitationState(player, active, fellowshipData,
                prune);
    }

    // Does nothing while a store can't be written.
    synchronized void pruneInvitations(World world) {
        FellowshipWorldData fellowshipData = getFellowshipData(world);
        CharacterWorldData characterData = getCharacterData(world);
        FellowshipInvitationWorldData invitationData =
                this.invitationCoordinator.getWritableData(world);
        if (fellowshipData == null || characterData == null || invitationData == null
                || fellowshipData.isReadOnlyForNewerVersion()
                || !ensureFellowshipIntegrity(world, fellowshipData, characterData)) {
            return;
        }
        this.invitationCoordinator.pruneInvalidInvitations(fellowshipData, invitationData,
                characterData, System.currentTimeMillis());
    }

    public synchronized List<Fellowship> getFellowshipsForActiveIdentity(EntityPlayerMP player) {
        ActiveIdentityContext active = resolveActiveIdentity(player);
        FellowshipWorldData data = active.isValid() ? getFellowshipData(player.worldObj) : null;
        return data == null || data.isReadOnlyForNewerVersion()
                ? new ArrayList<Fellowship>()
                : data.getFellowshipsForIdentity(active.gameplayId());
    }

    public synchronized UUID getTravellingFellowshipId(World world, UUID identityId) {
        Fellowship fellowship = world == null || world.isRemote || identityId == null
                ? null : travellingFellowshipOf(world, identityId);
        return fellowship == null ? null : fellowship.getFellowshipId();
    }

    public synchronized Fellowship getTravellingFellowshipForActiveIdentity(
            EntityPlayerMP player) {
        ActiveIdentityContext active = resolveActiveIdentity(player);
        FellowshipWorldData data = active.isValid() ? getFellowshipData(player.worldObj) : null;
        return data == null || data.isReadOnlyForNewerVersion() ? null
                : data.getTravellingFellowship(active.gameplayId());
    }

    public synchronized FellowshipOperationResult removeCharacterForDeletion(
            World world, RoleplayCharacter character) {
        return leaveAll(world, character, false);
    }

    public synchronized FellowshipOperationResult releaseFigure(
            World world, RoleplayCharacter character) {
        return leaveAll(world, character, true);
    }

    private FellowshipOperationResult leaveAll(World world, RoleplayCharacter character,
                                               boolean keepPlaces) {
        if (world == null || world.isRemote || character == null) {
            return FellowshipOperationResult.failure(FellowshipErrorId.INVALID_PLAYER, null);
        }
        FellowshipWorldData fellowshipData = getFellowshipData(world);
        CharacterWorldData characterData = getCharacterData(world);
        FellowshipInvitationWorldData invitationData =
                this.invitationCoordinator.getWritableData(world);
        FellowshipMarkWorldData marks = getWritableMarkData(world);
        if (fellowshipData == null || characterData == null) {
            return FellowshipOperationResult.failure(FellowshipErrorId.INTERNAL_ERROR, null);
        }
        if (fellowshipData.isReadOnlyForNewerVersion()) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.FELLOWSHIP_STORAGE_READ_ONLY, null);
        }
        if (invitationData == null) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.INVITATION_STORAGE_READ_ONLY, null);
        }
        if (marks == null) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.MARK_STORAGE_READ_ONLY, null);
        }
        if (!ensureFellowshipIntegrity(world, fellowshipData, characterData)) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.CHARACTER_STORAGE_READ_ONLY, null);
        }

        UUID characterId = character.getCharacterId();
        boolean changed = invitationData.removeInvitationsInvolvingIdentity(characterId) > 0;
        FellowshipMark goHere = marks.getGoHere(characterId);
        if (goHere != null) {
            marks.removeMark(goHere.getMarkId());
            changed = true;
        }
        Fellowship last = null;
        FellowshipMember removed = null;
        List<UUID> left = new ArrayList<UUID>();
        for (Fellowship fellowship : fellowshipData.getFellowshipsForIdentity(characterId)) {
            removed = fellowship.getMember(characterId);
            last = fellowship;
            changed = true;
            left.add(fellowship.getFellowshipId());
            if (!fellowship.hasHeldMemberBesides(characterId)) {
                invitationData.removeInvitationsForFellowship(fellowship.getFellowshipId());
                fellowshipData.removeFellowship(fellowship.getFellowshipId());
                marks.removeMarksOf(fellowship.getFellowshipId());
                continue;
            }
            if (fellowship.isLeader(characterId)) {
                fellowship.transferLeadership(successorOf(fellowshipData, fellowship,
                        characterId, leadLimitsIn(world)));
            }
            if (keepPlaces) {
                fellowship.refreshMemberIdentity(characterId, FellowshipMember.UNHELD,
                        removed.getCharacterName());
            } else {
                fellowship.removeMember(characterId);
            }
            fellowshipData.saveFellowship(fellowship);
        }
        for (UUID fellowshipId : left) {
            FellowshipMirrors.reconcile(world, fellowshipId);
        }
        return FellowshipOperationResult.success(changed, last, removed);
    }

    public synchronized FellowshipOperationResult takeUpFigure(
            World world, RoleplayCharacter character) {
        if (world == null || world.isRemote || character == null) {
            return FellowshipOperationResult.failure(FellowshipErrorId.INVALID_PLAYER, null);
        }
        FellowshipWorldData fellowshipData = getFellowshipData(world);
        if (fellowshipData == null) {
            return FellowshipOperationResult.failure(FellowshipErrorId.INTERNAL_ERROR, null);
        }
        if (fellowshipData.isReadOnlyForNewerVersion()) {
            return FellowshipOperationResult.failure(
                    FellowshipErrorId.FELLOWSHIP_STORAGE_READ_ONLY, null);
        }
        UUID characterId = character.getCharacterId();
        Fellowship last = null;
        List<UUID> taken = new ArrayList<UUID>();
        for (Fellowship fellowship : fellowshipData.getFellowshipsForIdentity(characterId)) {
            if (takeUp(fellowship, characterId, character.getOwnerId(), character.getName())) {
                fellowshipData.saveFellowship(fellowship);
                taken.add(fellowship.getFellowshipId());
                last = fellowship;
            }
        }
        for (UUID fellowshipId : taken) {
            FellowshipMirrors.reconcile(world, fellowshipId);
        }
        return FellowshipOperationResult.success(!taken.isEmpty(), last,
                last == null ? null : last.getMember(characterId));
    }

    static boolean takeUp(Fellowship fellowship, UUID identityId, UUID ownerId, String name) {
        FellowshipMember member = fellowship.getMember(identityId);
        if (member == null || !member.isUnheld() || ownerId == null) {
            return false;
        }
        if (fellowship.hasMemberOwnedBy(ownerId)) {
            fellowship.removeMember(identityId);
            return true;
        }
        return fellowship.refreshMemberIdentity(identityId, ownerId, name);
    }

    private static Set<UUID> loreFigures(World world) {
        try {
            Set<UUID> figures = new HashSet<UUID>();
            for (LoreCharacterOwnershipRecord record
                    : LoreCharacterOwnershipStorage.get(world).getRecords()) {
                if (record.getCharacterId() != null) {
                    figures.add(record.getCharacterId());
                }
            }
            return figures;
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    public synchronized boolean ensureIntegrity(World world) {
        FellowshipWorldData fellowshipData = getFellowshipData(world);
        CharacterWorldData characterData = getCharacterData(world);
        FellowshipInvitationWorldData invitationData =
                this.invitationCoordinator.getWritableData(world);
        FellowshipMarkWorldData marks = getWritableMarkData(world);
        if (fellowshipData == null || characterData == null
                || invitationData == null || marks == null) {
            return false;
        }
        if (!ensureFellowshipIntegrity(world, fellowshipData, characterData)) {
            return false;
        }
        this.invitationCoordinator.pruneInvalidInvitations(fellowshipData,
                invitationData, characterData, System.currentTimeMillis());
        pruneStaleMarks(fellowshipData, characterData, marks);
        return true;
    }

    public synchronized FellowshipIntegrityReport inspectIntegrity(World world) {
        FellowshipWorldData fellowshipData = getFellowshipData(world);
        CharacterWorldData characterData = getCharacterData(world);
        FellowshipInvitationWorldData invitationData =
                this.invitationCoordinator.getWritableData(world);
        FellowshipMarkWorldData marks = getWritableMarkData(world);
        if (fellowshipData == null || characterData == null
                || invitationData == null || marks == null
                || fellowshipData.isReadOnlyForNewerVersion()
                || characterData.isReadOnlyForNewerVersion()) {
            return null;
        }
        CharacterIndex index = characterData.characterIndex();
        Set<UUID> figures = loreFigures(world);
        int members = 0;
        for (Fellowship fellowship : fellowshipData.getFellowships()) {
            for (FellowshipMember member : fellowship.getMembers()) {
                if (memberRemovalReason(member, index, figures) != null) {
                    members++;
                }
            }
        }
        int invitations = this.invitationCoordinator.countInvalidInvitations(
                fellowshipData, invitationData, characterData, System.currentTimeMillis());
        int stale = 0;
        for (FellowshipMark mark : marks.getAllMarks()) {
            if (markRemovalReason(mark, fellowshipData, index) != null) {
                stale++;
            }
        }
        return new FellowshipIntegrityReport(members, invitations, stale);
    }

    public synchronized FellowshipIntegrityReport repairIntegrity(World world) {
        FellowshipWorldData fellowshipData = getFellowshipData(world);
        CharacterWorldData characterData = getCharacterData(world);
        FellowshipInvitationWorldData invitationData =
                this.invitationCoordinator.getWritableData(world);
        FellowshipMarkWorldData marks = getWritableMarkData(world);
        if (fellowshipData == null || characterData == null
                || invitationData == null || marks == null
                || fellowshipData.isReadOnlyForNewerVersion()
                || characterData.isReadOnlyForNewerVersion()) {
            return null;
        }
        int members = repairMemberReferences(fellowshipData, characterData,
                loreFigures(world), leadLimitsIn(world), new ArrayList<UUID>());
        if (members < 0) {
            return null;
        }
        fellowshipData.markCharacterReferencesValidated();
        int invitations = this.invitationCoordinator.pruneInvalidInvitations(
                fellowshipData, invitationData, characterData, System.currentTimeMillis());
        int stale = pruneStaleMarks(fellowshipData, characterData, marks);
        FellowshipMirrors.reconcileAll(world);
        return new FellowshipIntegrityReport(members, invitations, stale);
    }

    public synchronized FellowshipIntegrityReport pruneStale(World world) {
        FellowshipWorldData fellowshipData = getFellowshipData(world);
        CharacterWorldData characterData = getCharacterData(world);
        FellowshipInvitationWorldData invitationData =
                this.invitationCoordinator.getWritableData(world);
        FellowshipMarkWorldData marks = getWritableMarkData(world);
        if (fellowshipData == null || characterData == null
                || invitationData == null || marks == null
                || !ensureFellowshipIntegrity(world, fellowshipData, characterData)) {
            return null;
        }
        int invitations = this.invitationCoordinator.pruneInvalidInvitations(
                fellowshipData, invitationData, characterData, System.currentTimeMillis());
        return new FellowshipIntegrityReport(0, invitations,
                pruneStaleMarks(fellowshipData, characterData, marks));
    }

    boolean ensureFellowshipIntegrity(World world, FellowshipWorldData fellowshipData,
                                      CharacterWorldData characterData) {
        if (fellowshipData.areCharacterReferencesValidated()) {
            return true;
        }
        if (fellowshipData.isReadOnlyForNewerVersion()
                || characterData.isReadOnlyForNewerVersion()) {
            return false;
        }
        List<UUID> changed = new ArrayList<UUID>();
        if (repairMemberReferences(fellowshipData, characterData, loreFigures(world),
                leadLimitsIn(world), changed) < 0) {
            return false;
        }
        fellowshipData.markCharacterReferencesValidated();
        for (UUID fellowshipId : changed) {
            FellowshipMirrors.reconcile(world, fellowshipId);
        }
        return true;
    }

    // A quarantined leader hands the lead on first (#successorOf). With nobody to take it, the
    // fellowship ends. Returns -1 and changes nothing where the quarantine has no room, which
    // leaves the store closed.
    static int repairMemberReferences(FellowshipWorldData fellowshipData,
                                      CharacterWorldData characterData,
                                      Set<UUID> figures, LeadLimits limits,
                                      List<UUID> changed) {
        int removed = 0;
        CharacterIndex index = characterData.characterIndex();
        List<Fellowship> fellowships = new ArrayList<Fellowship>(fellowshipData.getFellowships());
        int toRemove = 0;
        for (Fellowship fellowship : fellowships) {
            for (FellowshipMember member : fellowship.getMembers()) {
                if (memberRemovalReason(member, index, figures) != null) {
                    toRemove++;
                }
            }
        }
        if (!fellowshipData.hasQuarantineRoomFor(toRemove)) {
            return -1;
        }
        for (Fellowship fellowship : fellowships) {
            boolean altered = false;
            boolean leaderGoes = false;
            for (FellowshipMember member : new ArrayList<FellowshipMember>(fellowship.getMembers())) {
                UUID identityId = member.getIdentityId();
                String removalReason = memberRemovalReason(member, index, figures);
                if (removalReason != null) {
                    fellowshipData.quarantine(removalReason,
                            fellowship.getFellowshipId(), identityId);
                    altered = true;
                    removed++;
                    if (fellowship.isLeader(identityId)) {
                        leaderGoes = true;
                    } else {
                        fellowship.removeMember(identityId);
                    }
                    continue;
                }
                RoleplayCharacter character = index.find(identityId);
                if (member.isUnheld()) {
                    if (character != null && takeUp(fellowship, identityId,
                            character.getOwnerId(), character.getName())) {
                        altered = true;
                    }
                    continue;
                }
                String name = character != null ? character.getName()
                        : RoleplayCharacterIdentityHook.resolveGameplayName(identityId);
                if (name != null && name.length() > 0
                        && fellowship.refreshMemberIdentity(identityId,
                                member.getOwnerId(), name)) {
                    altered = true;
                }
            }
            boolean leaderless = false;
            if (leaderGoes) {
                UUID leaving = fellowship.getLeaderIdentityId();
                leaderless = !fellowship.transferLeadership(successorOf(
                        fellowshipData, fellowship, leaving, limits));
                if (!leaderless) {
                    fellowship.removeMember(leaving);
                }
            }
            if (leaderless || !fellowship.hasHeldMemberBesides(null)) {
                fellowshipData.removeFellowship(fellowship.getFellowshipId());
                changed.add(fellowship.getFellowshipId());
                continue;
            }
            if (altered) {
                fellowshipData.saveFellowship(fellowship);
                changed.add(fellowship.getFellowshipId());
            }
        }
        return removed;
    }

    static String memberRemovalReason(FellowshipMember member, CharacterIndex index,
                                      Set<UUID> figures) {
        UUID identityId = member.getIdentityId();
        if (index.isAmbiguous(identityId)) {
            return "ambiguous_character_uuid";
        }
        RoleplayCharacter character = index.find(identityId);
        if (member.isUnheld()) {
            return character != null || figures == null || figures.contains(identityId)
                    ? null : "missing_character";
        }
        if (character == null) {
            return "missing_character";
        }
        if (!character.getOwnerId().equals(member.getOwnerId())) {
            return "character_owner_mismatch";
        }
        return null;
    }

    private FellowshipContext resolveFellowshipContext(EntityPlayerMP player,
                                                       UUID fellowshipId,
                                                       long expectedRevision) {
        ActiveIdentityContext active = resolveActiveIdentity(player);
        if (!active.isValid()) {
            return FellowshipContext.failure(active.errorId, null);
        }
        FellowshipWorldData fellowshipData = getFellowshipData(player.worldObj);
        if (fellowshipData == null) {
            return FellowshipContext.failure(FellowshipErrorId.INTERNAL_ERROR, null);
        }
        if (fellowshipData.isReadOnlyForNewerVersion()) {
            return FellowshipContext.failure(FellowshipErrorId.FELLOWSHIP_STORAGE_READ_ONLY, null);
        }
        if (!ensureFellowshipIntegrity(player.worldObj, fellowshipData, active.characterData)) {
            return FellowshipContext.failure(FellowshipErrorId.CHARACTER_STORAGE_READ_ONLY, null);
        }
        Fellowship fellowship = fellowshipData.getFellowship(fellowshipId);
        if (fellowship == null || !fellowship.containsMember(active.gameplayId())) {
            return FellowshipContext.failure(FellowshipErrorId.NOT_IN_FELLOWSHIP, null);
        }
        if (expectedRevision < 0L) {
            return FellowshipContext.failure(FellowshipErrorId.INVALID_REVISION, fellowship);
        }
        if (fellowship.getRevision() != expectedRevision) {
            return FellowshipContext.failure(FellowshipErrorId.STALE_FELLOWSHIP_REVISION,
                    fellowship);
        }
        return FellowshipContext.success(active, fellowshipData, fellowship);
    }

    // A member is filed by its character id, so an id held by two rosters or another owner would
    // file it under the wrong person.
    ActiveIdentityContext resolveActiveIdentity(EntityPlayerMP player) {
        PlayableIdentityResolver.Resolution resolution = PlayableIdentityResolver.resolve(player);
        if (!resolution.isAvailable()) {
            return ActiveIdentityContext.failure(fellowshipErrorOf(resolution.getError()));
        }
        CharacterWorldData data = resolution.getData();
        RoleplayCharacter character = resolution.getCharacter();
        if (character == null) {
            return ActiveIdentityContext.failure(FellowshipErrorId.CHARACTER_NOT_FOUND);
        }
        int matches = data.characterIndex().countOf(character.getCharacterId());
        if (matches == 0) {
            return ActiveIdentityContext.failure(FellowshipErrorId.CHARACTER_NOT_FOUND);
        }
        if (matches > 1) {
            return ActiveIdentityContext.failure(FellowshipErrorId.CHARACTER_ID_AMBIGUOUS);
        }
        if (!player.getUniqueID().equals(character.getOwnerId())) {
            return ActiveIdentityContext.failure(FellowshipErrorId.CHARACTER_NOT_FOUND);
        }
        return ActiveIdentityContext.success(data, resolution.getIdentity(),
                PlayableIdentityResolver.displayName(resolution, player));
    }

    private static FellowshipErrorId fellowshipErrorOf(CharacterErrorId error) {
        if (error == CharacterErrorId.INVALID_PLAYER) {
            return FellowshipErrorId.INVALID_PLAYER;
        }
        if (error == CharacterErrorId.CLIENT_SIDE_REQUEST) {
            return FellowshipErrorId.CLIENT_SIDE_REQUEST;
        }
        if (error == CharacterErrorId.STORAGE_READ_ONLY) {
            return FellowshipErrorId.CHARACTER_STORAGE_READ_ONLY;
        }
        return FellowshipErrorId.INTERNAL_ERROR;
    }

    private UUID createUniqueFellowshipId(FellowshipWorldData data) {
        for (int attempt = 0; attempt < UUID_GENERATION_ATTEMPTS; attempt++) {
            UUID fellowshipId = UUID.randomUUID();
            if (!data.containsFellowship(fellowshipId)) {
                return fellowshipId;
            }
        }
        return null;
    }

    FellowshipMarkWorldData getMarkData(World world) {
        try {
            return FellowshipMarkStorage.get(world);
        } catch (RuntimeException exception) {
            FMLLog.warning("[%s] Could not read the fellowship marks: %s",
                    LostTalesMetaData.MOD_ID, exception.toString());
            return null;
        }
    }

    private FellowshipMarkWorldData getWritableMarkData(World world) {
        FellowshipMarkWorldData data = getMarkData(world);
        return data == null || data.isReadOnlyForNewerVersion() ? null : data;
    }

    private static int pruneStaleMarks(FellowshipWorldData fellowshipData,
                                       CharacterWorldData characterData,
                                       FellowshipMarkWorldData marks) {
        CharacterIndex characters = characterData.characterIndex();
        Map<FellowshipMark, String> stale = new LinkedHashMap<FellowshipMark, String>();
        for (FellowshipMark mark : marks.getAllMarks()) {
            String reason = markRemovalReason(mark, fellowshipData, characters);
            if (reason != null) {
                stale.put(mark, reason);
            }
        }
        if (stale.isEmpty() || !marks.hasQuarantineRoomFor(stale.size())) {
            return 0;
        }
        for (Map.Entry<FellowshipMark, String> entry : stale.entrySet()) {
            marks.quarantine(entry.getValue(), entry.getKey());
            marks.removeMark(entry.getKey().getMarkId());
        }
        return stale.size();
    }

    private static String markRemovalReason(FellowshipMark mark,
                                            FellowshipWorldData fellowshipData,
                                            CharacterIndex characters) {
        if (!DimensionManager.isDimensionRegistered(mark.getDimensionId())) {
            return "unregistered_dimension";
        }
        if (mark.isGoHere()) {
            if (characters.isAmbiguous(mark.getPlacedBy())) {
                return "ambiguous_owner_character";
            }
            return characters.find(mark.getPlacedBy()) == null
                    ? "missing_owner_character" : null;
        }
        return fellowshipData.getFellowship(mark.getFellowshipId()) == null
                ? "missing_fellowship" : null;
    }

    static double quantizeTrackingCoordinate(double value) {
        return Math.floor(value * 4.0D + 0.5D) / 4.0D;
    }

    FellowshipWorldData getFellowshipData(World world) {
        try {
            return FellowshipStorage.get(world);
        } catch (RuntimeException exception) {
            FMLLog.warning("[%s] Could not read the fellowships: %s",
                    LostTalesMetaData.MOD_ID, exception.toString());
            return null;
        }
    }

    private CharacterWorldData getCharacterData(World world) {
        try {
            return CharacterStorage.get(world);
        } catch (RuntimeException exception) {
            FMLLog.warning("[%s] Could not read the characters for a fellowship change: %s",
                    LostTalesMetaData.MOD_ID, exception.toString());
            return null;
        }
    }

    void logFailure(String action, EntityPlayerMP player, RuntimeException exception) {
        FMLLog.warning("[%s] Fellowship %s failed for player %s: %s",
                LostTalesMetaData.MOD_ID, action,
                player == null ? "unknown" : player.getUniqueID(), exception.toString());
    }

    static final class ActiveIdentityContext {
        final CharacterWorldData characterData;
        final PlayableIdentity identity;
        final String displayName;
        final FellowshipErrorId errorId;

        private ActiveIdentityContext(CharacterWorldData characterData,
                                      PlayableIdentity identity, String displayName,
                                      FellowshipErrorId errorId) {
            this.characterData = characterData;
            this.identity = identity;
            this.displayName = displayName;
            this.errorId = errorId;
        }

        private static ActiveIdentityContext success(CharacterWorldData data,
                                                     PlayableIdentity identity,
                                                     String displayName) {
            return new ActiveIdentityContext(data, identity, displayName,
                    FellowshipErrorId.NONE);
        }

        private static ActiveIdentityContext failure(FellowshipErrorId errorId) {
            return new ActiveIdentityContext(null, null, "", errorId);
        }

        boolean isValid() {
            return this.errorId == FellowshipErrorId.NONE
                    && this.characterData != null && this.identity != null;
        }

        UUID gameplayId() {
            return this.identity.getGameplayId();
        }

        UUID ownerId() {
            return this.identity.getOwnerId();
        }
    }

    private static final class FellowshipContext {
        private final ActiveIdentityContext active;
        private final FellowshipWorldData fellowshipData;
        private final Fellowship fellowship;
        private final FellowshipErrorId errorId;

        private FellowshipContext(ActiveIdentityContext active,
                                  FellowshipWorldData fellowshipData,
                                  Fellowship fellowship, FellowshipErrorId errorId) {
            this.active = active;
            this.fellowshipData = fellowshipData;
            this.fellowship = fellowship;
            this.errorId = errorId;
        }

        private static FellowshipContext success(ActiveIdentityContext active,
                                                 FellowshipWorldData data,
                                                 Fellowship fellowship) {
            return new FellowshipContext(active, data, fellowship, FellowshipErrorId.NONE);
        }

        private static FellowshipContext failure(FellowshipErrorId errorId,
                                                 Fellowship fellowship) {
            return new FellowshipContext(null, null, fellowship, errorId);
        }

        private boolean isValid() {
            return this.errorId == FellowshipErrorId.NONE
                    && this.active != null && this.active.isValid()
                    && this.fellowshipData != null && this.fellowship != null;
        }

        private UUID gameplayId() {
            return this.active.gameplayId();
        }
    }
}
