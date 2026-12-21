package com.ninuna.losttales.mapmarker;

import com.ninuna.losttales.block.tileentity.LostTalesTileEntityWaystone;
import com.ninuna.losttales.character.deletion.CharacterDeletionStorage;
import com.ninuna.losttales.character.deletion.CharacterDeletionWorldData;
import com.ninuna.losttales.character.lore.ownership.LoreCharacterOwnershipStorage;
import com.ninuna.losttales.character.lore.ownership.LoreCharacterOwnershipWorldData;
import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.character.server.CharacterActiveResolver;
import com.ninuna.losttales.character.storage.CharacterStorage;
import com.ninuna.losttales.character.storage.CharacterWorldData;
import com.ninuna.losttales.character.validation.CharacterNames;
import com.ninuna.losttales.character.validation.CharacterValidator;
import com.ninuna.losttales.compat.lotr.LostTalesLotrWaystoneTravelAdapter;
import com.ninuna.losttales.compat.lotr.LostTalesWaystonePermissionPolicy;
import com.ninuna.losttales.fellowship.model.Fellowship;
import com.ninuna.losttales.fellowship.storage.FellowshipStorage;
import com.ninuna.losttales.fellowship.storage.FellowshipWorldData;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesWaystoneSettingsRequestPacket;
import com.ninuna.losttales.network.packet.LostTalesWaystoneStatePacket;
import com.ninuna.losttales.util.LostTalesLog;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;

// Block link and revision are checked on every request. A player who can't see the waystone is only
// told it's private and gets no state. A character share holds for that character only, whoever
// plays it. A deleted character's shares stay until it's purged.
public final class LostTalesWaystoneSettingsService {
    private static final double MIN_DISCOVERY_RADIUS = 1.0D;
    static final int MAX_ICON_LENGTH = 64;
    public static final String PRIVATE_LINE = "chat.losttales.waystone.private";
    public static final String OUT_OF_SIGHT_LINE =
            "chat.losttales.waystone.out_of_sight";

    private LostTalesWaystoneSettingsService() {}

    public static boolean open(
            EntityPlayerMP player, LostTalesTileEntityWaystone tile) {
        if (player == null || tile == null) {
            return false;
        }
        Context context = resolve(player, tile.xCoord, tile.yCoord,
                tile.zCoord, tile.getMarkerId());
        if (context == null || context.tile != tile) {
            return false;
        }
        if (!LostTalesMapMarkerVisibilityPolicy.canView(
                context.record, player)) {
            deny(player, PRIVATE_LINE);
            return false;
        }
        LostTalesWaystoneVisits.opened(player.getUniqueID(),
                context.record.getId(), context.world.provider.dimensionId,
                tile.xCoord, tile.yCoord, tile.zCoord);
        sendState(player, context.tile, context.record,
                LostTalesWaystoneStateReason.OPENED);
        return true;
    }

    public static void apply(
            EntityPlayerMP player,
            LostTalesWaystoneSettingsRequestPacket request) {
        if (player == null || request == null || request.isMalformed()) {
            return;
        }
        Context context = resolve(player, request.getX(), request.getY(),
                request.getZ(), request.getMarkerId());
        if (context == null) {
            deny(player, "chat.losttales.waystone.invalid");
            return;
        }
        // Before the revision, so a stale request from a stranger can't bring the state back
        // either.
        if (!LostTalesMapMarkerVisibilityPolicy.canView(
                context.record, player)) {
            deny(player, PRIVATE_LINE);
            return;
        }
        if (request.getOperation()
                == LostTalesWaystoneSettingsOperation.DESTINATIONS) {
            destinations(player, context, System.currentTimeMillis());
            return;
        }
        if (context.record.getRevision() != request.getExpectedRevision()) {
            refuse(player, context, LostTalesWaystoneStateReason.STALE);
            return;
        }
        if (!LostTalesWaystonePermissionPolicy.canBreakOrEdit(
                player, context.record, context.world,
                request.getX(), request.getY(), request.getZ(), true)) {
            refuse(player, context, LostTalesWaystoneStateReason.DENIED);
            return;
        }

        LostTalesMapMarkerRecord base = withoutLostShares(context.record,
                subjectsOf(context.world));
        Outcome outcome;
        switch (request.getOperation()) {
            case SAVE:
                outcome = applySettings(base,
                        request.getSettings(),
                        LostTalesWaystonePermissionPolicy.canMakePublic(
                                player));
                break;
            case SHARE_CHARACTER:
                outcome = shareCharacter(base, namedCharacter(
                        context.world, request.getTargetName()));
                break;
            case UNSHARE_CHARACTER:
                outcome = unshareCharacter(base, sharedNamed(
                        LostTalesWaystonePlacers.of(context.world), base,
                        request.getTargetName()));
                break;
            case SHARE_FELLOWSHIP:
                outcome = shareFellowship(base,
                        sharersFellowships(player),
                        request.getTargetName());
                break;
            case UNSHARE_FELLOWSHIP:
                outcome = unshareFellowship(base,
                        sharedFellowshipNames(context.world, base),
                        request.getTargetName());
                break;
            case HAND_OVER:
                outcome = handOver(base,
                        LostTalesWaystonePermissionPolicy.managesMarkers(
                                player),
                        namedCharacter(context.world,
                                request.getTargetName()));
                break;
            default:
                outcome = Outcome.refused(
                        LostTalesWaystoneStateReason.INVALID_SETTINGS);
        }
        if (outcome.refusal != null) {
            refuse(player, context, outcome.refusal);
            return;
        }

        LostTalesMapMarkerRecord updated = outcome.updated;
        try {
            context.data.saveRecord(updated);
            context.tile.linkTo(updated);
        } catch (RuntimeException exception) {
            refuse(player, context,
                    LostTalesWaystoneStateReason.SAVE_FAILED);
            return;
        }
        LostTalesMapMarkerSyncManager.syncViewersOf(context.record, updated);
        sendState(player, context.tile, updated,
                LostTalesWaystoneStateReason.SAVED);
        player.addChatMessage(new ChatComponentTranslation(
                LostTalesWaystoneStateReason.SAVED.getMessageKey()));
    }

    // Anyone who can see the waystone can travel from it. No revision check, since nothing on the
    // waystone changes.
    private static void destinations(EntityPlayerMP player, Context context,
                                     long nowMillis) {
        if (!LostTalesLotrWaystoneTravelAdapter.canTravelFrom(
                player, context.record)) {
            refuse(player, context,
                    LostTalesWaystoneStateReason.NO_FAST_TRAVEL);
            return;
        }
        LostTalesWaystoneVisits.destinations(player.getUniqueID(),
                context.record.getId(), context.world.provider.dimensionId,
                context.tile.xCoord, context.tile.yCoord,
                context.tile.zCoord, nowMillis);
        sendState(player, context.tile, context.record,
                LostTalesWaystoneStateReason.DESTINATIONS);
    }

    public static void checkSight(EntityPlayerMP player,
                                  LostTalesMapMarkerWorldData data) {
        if (player == null || data == null) {
            return;
        }
        LostTalesWaystoneVisits.Visit visit =
                LostTalesWaystoneVisits.get(player.getUniqueID());
        if (visit == null) {
            return;
        }
        LostTalesMapMarkerRecord record = data.getRecord(visit.getMarkerId());
        if (record == null || player.dimension != visit.getDimensionId()
                || player.getDistanceSq(visit.getX() + 0.5D,
                        visit.getY() + 0.5D, visit.getZ() + 0.5D)
                        > LostTalesTileEntityWaystone.REACH_SQ) {
            LostTalesWaystoneVisits.forget(player.getUniqueID());
            return;
        }
        if (!LostTalesMapMarkerVisibilityPolicy.canView(record, player)) {
            LostTalesWaystoneVisits.forget(player.getUniqueID());
            deny(player, OUT_OF_SIGHT_LINE);
        }
    }

    // Nothing to a player who can't see it, or they could read a private waystone through a
    // request.
    public static void sendState(
            EntityPlayerMP player,
            LostTalesTileEntityWaystone tile,
            LostTalesMapMarkerRecord record,
            LostTalesWaystoneStateReason reason) {
        if (player == null || tile == null || record == null
                || reason == null || player.worldObj == null
                || !tile.isUseableByPlayer(player)
                || !LostTalesMapMarkerVisibilityPolicy.canView(
                        record, player)) {
            return;
        }
        boolean manages =
                LostTalesWaystonePermissionPolicy.managesMarkers(player);
        boolean canEdit =
                LostTalesWaystonePermissionPolicy.canBreakOrEdit(
                        player, record, player.worldObj,
                        tile.xCoord, tile.yCoord, tile.zCoord, false);
        LostTalesNetworkHandler.CHANNEL.sendTo(
                new LostTalesWaystoneStatePacket(
                        player.dimension,
                        tile.xCoord, tile.yCoord, tile.zCoord,
                        withoutLostShares(record,
                                subjectsOf(player.worldObj)),
                        LostTalesWaystonePlacers.shown(player.worldObj,
                                record.getNamedAfter()),
                        ownerName(player.worldObj, record),
                        canEdit, manages, reason),
                player);
    }

    private static void refuse(
            EntityPlayerMP player, Context context,
            LostTalesWaystoneStateReason reason) {
        deny(player, reason.getMessageKey());
        sendState(player, context.tile, context.record, reason);
    }

    private static Context resolve(
            EntityPlayerMP player, int x, int y, int z, String markerId) {
        World world = player.worldObj;
        if (world == null || world.isRemote || markerId == null
                || markerId.length() == 0
                || player.dimension != world.provider.dimensionId) {
            return null;
        }
        if (player.getDistanceSq(x + 0.5D, y + 0.5D, z + 0.5D)
                > LostTalesTileEntityWaystone.REACH_SQ) {
            return null;
        }
        TileEntity raw = world.getTileEntity(x, y, z);
        if (!(raw instanceof LostTalesTileEntityWaystone)) {
            return null;
        }
        LostTalesTileEntityWaystone tile =
                (LostTalesTileEntityWaystone)raw;
        if (!tile.isUseableByPlayer(player)
                || !tile.isLinked()
                || !markerId.equals(tile.getMarkerId())) {
            return null;
        }
        LostTalesMapMarkerWorldData data =
                LostTalesMapMarkerStorage.get(world);
        LostTalesMapMarkerRecord record = data.getRecord(markerId);
        if (record == null || !record.isLinkedTo(
                world.provider.dimensionId, x, y, z, tile.getLinkToken())) {
            return null;
        }
        return new Context(world, tile, data, record);
    }

    static Outcome applySettings(
            LostTalesMapMarkerRecord record,
            LostTalesMapMarkerEditableSettings requested,
            boolean canMakePublic) {
        if (record == null || requested == null) {
            return Outcome.refused(
                    LostTalesWaystoneStateReason.INVALID_SETTINGS);
        }
        String name = trim(requested.getName());
        String icon = trim(requested.getIconName());
        String color = normalizeColor(requested.getColorName());
        String category = trim(requested.getCategoryName());
        String description = trim(requested.getDescription());
        double compassRadius = requested.getCompassFadeInRadius();
        double discoveryRadius = requested.getDiscoveryRadius();
        LostTalesMapMarkerVisibility visibility =
                requested.getVisibility();
        // An empty name goes back to what it's named after. One named after nothing must keep a
        // name.
        if (name.length() == 0 && record.getNamedAfter().length() == 0
                || !isPlainLine(name,
                        LostTalesMapMarkerRecord.MAX_NAME_LENGTH)
                || !isIconName(icon)
                || color == null
                || !isPlainLine(category,
                        LostTalesMapMarkerRecord.MAX_NAME_LENGTH)
                || !isPlainLine(description,
                        LostTalesMapMarkerRecord.MAX_TEXT_LENGTH)
                || !validRadius(compassRadius, 0.0D,
                        LostTalesMapMarkerRecord.MAX_RADIUS)
                || !validRadius(discoveryRadius, MIN_DISCOVERY_RADIUS,
                        LostTalesMapMarkerRecord.maxDiscoveryRadius(
                                record.getSource()))
                || requested.getPriority()
                        < LostTalesMapMarkerDefinition.MIN_PRIORITY
                || requested.getPriority()
                        > LostTalesMapMarkerDefinition.MAX_PRIORITY
                || visibility == null) {
            return Outcome.refused(
                    LostTalesWaystoneStateReason.INVALID_SETTINGS);
        }
        if (visibility == LostTalesMapMarkerVisibility.PUBLIC
                && record.getVisibility()
                        != LostTalesMapMarkerVisibility.PUBLIC
                && !canMakePublic) {
            return Outcome.refused(
                    LostTalesWaystoneStateReason.PUBLIC_DENIED);
        }
        LostTalesMapMarkerEditableSettings normalized =
                new LostTalesMapMarkerEditableSettings(
                        name, icon, color, category, description,
                        requested.hasFastTravel(),
                        compassRadius, discoveryRadius,
                        requested.isHiddenUntilDiscovered(),
                        requested.isDiscoverable(),
                        requested.requiresRegionUnlock(),
                        requested.getPriority(),
                        visibility);
        try {
            return Outcome.of(record.withEditableSettings(normalized));
        } catch (IllegalArgumentException exception) {
            return Outcome.refused(
                    LostTalesWaystoneStateReason.INVALID_SETTINGS);
        }
    }

    private static boolean validRadius(
            double value, double minimum, double maximum) {
        return !Double.isNaN(value) && !Double.isInfinite(value)
                && value >= minimum && value <= maximum;
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    static boolean isPlainLine(String words, int maxLength) {
        return words != null && words.length() <= maxLength
                && CharacterValidator.isValidLine(words, maxLength);
    }

    static boolean isIconName(String icon) {
        if (icon == null || icon.length() == 0
                || icon.length() > MAX_ICON_LENGTH) {
            return false;
        }
        for (int index = 0; index < icon.length(); index++) {
            char letter = icon.charAt(index);
            if (!(letter >= 'a' && letter <= 'z')
                    && !(letter >= 'A' && letter <= 'Z')
                    && !(letter >= '0' && letter <= '9')
                    && letter != '_' && letter != '-') {
                return false;
            }
        }
        return true;
    }

    interface Subjects {
        boolean hasCharacter(UUID characterId);

        boolean hasFellowship(UUID fellowshipId);
    }

    static LostTalesMapMarkerRecord withoutLostShares(
            LostTalesMapMarkerRecord record, Subjects subjects) {
        Set<UUID> characters = new LinkedHashSet<UUID>();
        for (UUID characterId : record.getSharedCharacterIds()) {
            if (subjects.hasCharacter(characterId)) {
                characters.add(characterId);
            }
        }
        Set<UUID> fellowships = new LinkedHashSet<UUID>();
        for (UUID fellowshipId : record.getSharedFellowshipIds()) {
            if (subjects.hasFellowship(fellowshipId)) {
                fellowships.add(fellowshipId);
            }
        }
        if (characters.size() == record.getSharedCharacterIds().size()
                && fellowships.size()
                        == record.getSharedFellowshipIds().size()) {
            return record;
        }
        return record.toBuilder()
                .sharedCharacterIds(characters)
                .sharedFellowshipIds(fellowships)
                .build();
    }

    private static Subjects subjectsOf(World world) {
        CharacterWorldData characters = null;
        LoreCharacterOwnershipWorldData loreFigures = null;
        CharacterDeletionWorldData deletions = null;
        FellowshipWorldData fellowshipData = null;
        try {
            characters = CharacterStorage.get(world);
            loreFigures = LoreCharacterOwnershipStorage.get(world);
            deletions = CharacterDeletionStorage.get(world);
        } catch (RuntimeException unreadable) {
            characters = null;
        }
        try {
            fellowshipData = FellowshipStorage.get(world);
        } catch (RuntimeException unreadable) {
            fellowshipData = null;
        }
        return subjects(characters, loreFigures, deletions, fellowshipData);
    }

    static Subjects subjects(CharacterWorldData characters,
                             LoreCharacterOwnershipWorldData loreFigures,
                             CharacterDeletionWorldData deletions,
                             FellowshipWorldData fellowshipData) {
        boolean everyCharacter = characters == null || loreFigures == null
                || deletions == null
                || characters.isReadOnlyForNewerVersion()
                || loreFigures.isReadOnly()
                || deletions.isReadOnlyForNewerVersion();
        final CharacterWorldData rosters = everyCharacter ? null : characters;
        final LoreCharacterOwnershipWorldData lore = loreFigures;
        final CharacterDeletionWorldData deleted = deletions;
        final FellowshipWorldData fellowships = fellowshipData == null
                || fellowshipData.isReadOnlyForNewerVersion()
                ? null : fellowshipData;
        return new Subjects() {
            @Override
            public boolean hasCharacter(UUID characterId) {
                return rosters == null
                        || rosters.containsCharacter(characterId)
                        || lore.getRecordByCharacterId(characterId) != null
                        || deleted.getTombstone(characterId) != null;
            }

            @Override
            public boolean hasFellowship(UUID fellowshipId) {
                return fellowships == null
                        || fellowships.getFellowship(fellowshipId) != null;
            }
        };
    }

    public static int characterPurged(World world, UUID characterId) {
        if (world == null || world.isRemote || characterId == null) {
            return 0;
        }
        int unshared = 0;
        try {
            LostTalesMapMarkerWorldData data =
                    LostTalesMapMarkerStorage.get(world);
            if (!data.isReadOnlyForNewerVersion()) {
                unshared = data.forgetSharedCharacter(characterId);
            }
            LostTalesMapMarkerSyncManager.placerChanged(world, characterId);
        } catch (RuntimeException exception) {
            LostTalesLog.warning("Could not remove the waystone shares of purged character %s."
                    + " They count for nothing and go with the next change to each waystone: %s",
                    characterId, exception.toString());
        }
        return unshared;
    }

    static Outcome shareCharacter(LostTalesMapMarkerRecord record,
                                  UUID characterId) {
        if (characterId == null) {
            return Outcome.refused(
                    LostTalesWaystoneStateReason.CHARACTER_NOT_FOUND);
        }
        if (record.getSharedCharacterIds().contains(characterId)) {
            return Outcome.refused(
                    LostTalesWaystoneStateReason.ALREADY_SHARED);
        }
        if (record.getSharedCharacterIds().size()
                >= LostTalesMapMarkerRecord.MAX_SHARED_CHARACTERS) {
            return Outcome.refused(
                    LostTalesWaystoneStateReason.SHARE_LIMIT);
        }
        Set<UUID> shared =
                new LinkedHashSet<UUID>(record.getSharedCharacterIds());
        shared.add(characterId);
        return Outcome.of(record.withSharedCharacters(shared));
    }

    static Outcome unshareCharacter(LostTalesMapMarkerRecord record,
                                    UUID sharedCharacterId) {
        if (sharedCharacterId == null || !record.getSharedCharacterIds()
                .contains(sharedCharacterId)) {
            return Outcome.refused(
                    LostTalesWaystoneStateReason.NOT_SHARED);
        }
        Set<UUID> shared =
                new LinkedHashSet<UUID>(record.getSharedCharacterIds());
        shared.remove(sharedCharacterId);
        return Outcome.of(record.withSharedCharacters(shared));
    }

    static Outcome shareFellowship(LostTalesMapMarkerRecord record,
                                   Map<UUID, String> sharersFellowships,
                                   String fellowshipName) {
        UUID fellowshipId = fellowshipNamed(sharersFellowships,
                fellowshipName);
        if (fellowshipId == null) {
            return Outcome.refused(
                    LostTalesWaystoneStateReason.FELLOWSHIP_NOT_FOUND);
        }
        if (record.getSharedFellowshipIds().contains(fellowshipId)) {
            return Outcome.refused(
                    LostTalesWaystoneStateReason.ALREADY_SHARED);
        }
        if (record.getSharedFellowshipIds().size()
                >= LostTalesMapMarkerRecord.MAX_SHARED_FELLOWSHIPS) {
            return Outcome.refused(
                    LostTalesWaystoneStateReason.SHARE_LIMIT);
        }
        Set<UUID> shared = new LinkedHashSet<UUID>(
                record.getSharedFellowshipIds());
        shared.add(fellowshipId);
        return Outcome.of(record.withSharedFellowships(shared));
    }

    static Outcome unshareFellowship(LostTalesMapMarkerRecord record,
                                     Map<UUID, String> sharedNames,
                                     String fellowshipName) {
        UUID fellowshipId = fellowshipNamed(sharedNames, fellowshipName);
        if (fellowshipId == null || !record.getSharedFellowshipIds()
                .contains(fellowshipId)) {
            return Outcome.refused(
                    LostTalesWaystoneStateReason.NOT_SHARED);
        }
        Set<UUID> shared = new LinkedHashSet<UUID>(
                record.getSharedFellowshipIds());
        shared.remove(fellowshipId);
        return Outcome.of(record.withSharedFellowships(shared));
    }

    static Outcome handOver(LostTalesMapMarkerRecord record,
                            boolean manages, UUID characterId) {
        if (!manages || record.getSource()
                != LostTalesMapMarkerSource.PLAYER_CREATED) {
            return Outcome.refused(
                    LostTalesWaystoneStateReason.HAND_OVER_DENIED);
        }
        if (characterId == null) {
            return Outcome.refused(
                    LostTalesWaystoneStateReason.CHARACTER_NOT_FOUND);
        }
        return Outcome.of(record.withOwner(characterId));
    }

    static UUID fellowshipNamed(Map<UUID, String> fellowships,
                                String fellowshipName) {
        String wanted = trim(fellowshipName).toLowerCase(Locale.ROOT);
        if (fellowships == null || wanted.length() == 0) {
            return null;
        }
        for (Map.Entry<UUID, String> fellowship : fellowships.entrySet()) {
            if (fellowship.getKey() != null && fellowship.getValue() != null
                    && trim(fellowship.getValue()).toLowerCase(Locale.ROOT)
                            .equals(wanted)) {
                return fellowship.getKey();
            }
        }
        return null;
    }

    private static Map<UUID, String> sharersFellowships(
            EntityPlayerMP player) {
        Map<UUID, String> named = new LinkedHashMap<UUID, String>();
        RoleplayCharacter played = CharacterActiveResolver.get(player);
        FellowshipWorldData data = fellowships(player.worldObj);
        if (played == null || data == null) {
            return named;
        }
        for (Fellowship fellowship
                : data.getFellowshipsForIdentity(played.getCharacterId())) {
            named.put(fellowship.getFellowshipId(), fellowship.getName());
        }
        return named;
    }

    private static Map<UUID, String> sharedFellowshipNames(
            World world, LostTalesMapMarkerRecord record) {
        Map<UUID, String> named = new LinkedHashMap<UUID, String>();
        FellowshipWorldData data = fellowships(world);
        if (data == null) {
            return named;
        }
        for (UUID fellowshipId : record.getSharedFellowshipIds()) {
            Fellowship fellowship = data.getFellowship(fellowshipId);
            if (fellowship != null) {
                named.put(fellowshipId, fellowship.getName());
            }
        }
        return named;
    }

    private static FellowshipWorldData fellowships(World world) {
        try {
            return world == null ? null : FellowshipStorage.get(world);
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    private static UUID namedCharacter(World world, String characterName) {
        try {
            RoleplayCharacter named = CharacterNames.named(
                    CharacterStorage.get(world).getRosters(), characterName);
            return named == null ? null : named.getCharacterId();
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    private static String ownerName(World world,
                                    LostTalesMapMarkerRecord record) {
        UUID owner = record.getOwnerCharacterId();
        if (owner == null) {
            return "";
        }
        try {
            RoleplayCharacter character =
                    CharacterStorage.get(world).findCharacter(owner);
            String name = character == null || character.getName() == null
                    ? "" : character.getName().trim();
            return name.getBytes(StandardCharsets.UTF_8).length
                    <= LostTalesWaystoneStatePacket.MAX_OWNER_NAME_BYTES
                    ? name : "";
        } catch (RuntimeException unreadable) {
            return "";
        }
    }

    static UUID sharedNamed(LostTalesMapMarkerNamedAfter.Names names,
                            LostTalesMapMarkerRecord record,
                            String characterName) {
        for (UUID shared : record.getSharedCharacterIds()) {
            String name = names == null ? null : names.nameOf(shared);
            if (name != null && CharacterNames.same(characterName, name)) {
                return shared;
            }
        }
        return null;
    }

    static String normalizeColor(String value) {
        String color = value == null ? ""
                : value.trim().toLowerCase(Locale.ROOT);
        return LostTalesMapMarkerFiles.COLORS.contains(color)
                || color.matches("#[0-9a-f]{6}") ? color : null;
    }

    private static void deny(EntityPlayerMP player, String key) {
        if (player != null) {
            player.addChatMessage(new ChatComponentTranslation(key));
        }
    }

    static final class Outcome {
        private final LostTalesMapMarkerRecord updated;
        private final LostTalesWaystoneStateReason refusal;

        private Outcome(LostTalesMapMarkerRecord updated,
                        LostTalesWaystoneStateReason refusal) {
            this.updated = updated;
            this.refusal = refusal;
        }

        static Outcome of(LostTalesMapMarkerRecord updated) {
            return updated == null ? refused(
                    LostTalesWaystoneStateReason.INVALID_SETTINGS)
                    : new Outcome(updated, null);
        }

        static Outcome refused(LostTalesWaystoneStateReason reason) {
            return new Outcome(null, reason);
        }

        LostTalesMapMarkerRecord updated() {
            return this.updated;
        }

        LostTalesWaystoneStateReason refusal() {
            return this.refusal;
        }
    }

    private static final class Context {
        private final World world;
        private final LostTalesTileEntityWaystone tile;
        private final LostTalesMapMarkerWorldData data;
        private final LostTalesMapMarkerRecord record;

        private Context(
                World world, LostTalesTileEntityWaystone tile,
                LostTalesMapMarkerWorldData data,
                LostTalesMapMarkerRecord record) {
            this.world = world;
            this.tile = tile;
            this.data = data;
            this.record = record;
        }
    }
}
