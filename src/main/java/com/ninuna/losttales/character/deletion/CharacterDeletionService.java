package com.ninuna.losttales.character.deletion;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.character.lore.LoreCharacterRegistry;
import com.ninuna.losttales.character.model.CharacterRoster;
import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.character.server.CharacterOperationResult;
import com.ninuna.losttales.character.server.CharacterSyncManager;
import com.ninuna.losttales.character.server.SeenAccountNames;
import com.ninuna.losttales.character.state.CharacterPlayerStateAccount;
import com.ninuna.losttales.character.state.CharacterPlayerStateRecord;
import com.ninuna.losttales.character.state.CharacterPlayerStateService;
import com.ninuna.losttales.character.state.CharacterPlayerStateSnapshot;
import com.ninuna.losttales.character.state.CharacterPlayerStateStorage;
import com.ninuna.losttales.character.state.CharacterPlayerStateWorldData;
import com.ninuna.losttales.character.state.CharacterStateValidationException;
import com.ninuna.losttales.character.storage.CharacterStorage;
import com.ninuna.losttales.character.storage.CharacterWorldData;
import com.ninuna.losttales.character.switching.CharacterSwitchSourceRestore;
import com.ninuna.losttales.character.sync.CharacterRosterSnapshot;
import com.ninuna.losttales.character.sync.DeletedCharacterSummary;
import com.ninuna.losttales.character.validation.CharacterErrorId;
import com.ninuna.losttales.character.validation.CharacterNames;
import com.ninuna.losttales.character.validation.CharacterValidationResult;
import com.ninuna.losttales.character.validation.CharacterValidator;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.fellowship.server.FellowshipErrorId;
import com.ninuna.losttales.fellowship.server.FellowshipOperationResult;
import com.ninuna.losttales.fellowship.server.FellowshipService;
import com.ninuna.losttales.mapmarker.LostTalesWaystoneSettingsService;
import com.ninuna.losttales.storage.WorldClock;
import com.ninuna.losttales.util.LostTalesMath;
import cpw.mods.fml.common.FMLLog;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public final class CharacterDeletionService {

    private static final CharacterDeletionService INSTANCE =
            new CharacterDeletionService();
    private static final long MILLIS_PER_DAY = 24L * 60L * 60L * 1000L;

    private CharacterDeletionService() {}

    public static CharacterDeletionService getInstance() {
        return INSTANCE;
    }

    public synchronized CharacterOperationResult delete(
            EntityPlayerMP player,
            CharacterWorldData characterData,
            CharacterRoster roster,
            RoleplayCharacter character) {
        if (player == null || characterData == null || roster == null
                || character == null
                || !player.getUniqueID().equals(character.getOwnerId())) {
            return CharacterOperationResult.failure(
                    CharacterErrorId.INTERNAL_ERROR, roster);
        }

        CharacterDeletionWorldData deletionData;
        CharacterPlayerStateWorldData playerStateData;
        try {
            deletionData = CharacterDeletionStorage.get(player.worldObj);
            playerStateData = CharacterPlayerStateStorage.get(
                    player.worldObj, player.getUniqueID());
        } catch (RuntimeException exception) {
            logFailure("delete_open_stores", player.getUniqueID(),
                    character.getCharacterId(), exception);
            return CharacterOperationResult.failure(
                    CharacterErrorId.INTERNAL_ERROR, roster);
        }
        if (deletionData.isReadOnlyForNewerVersion()) {
            return CharacterOperationResult.failure(
                    CharacterErrorId.DELETE_RECOVERY_STORAGE_READ_ONLY, roster);
        }
        if (playerStateData.isReadOnlyForNewerVersion()
                || playerStateData.isOwnerBlocked(player.getUniqueID())) {
            return CharacterOperationResult.failure(
                    CharacterErrorId.DELETE_PLAYER_STATE_STORAGE_READ_ONLY, roster);
        }
        CharacterErrorId journal = CharacterSwitchSourceRestore
                .characterRemovalRefusal(player.worldObj, player.getUniqueID());
        if (journal != CharacterErrorId.NONE) {
            return CharacterOperationResult.failure(journal, roster);
        }

        CharacterDeletionTombstone existing = deletionData.getTombstone(
                character.getCharacterId());
        if (existing != null && existing.isCommitted()) {
            return CharacterOperationResult.failure(
                    CharacterErrorId.DELETE_RECOVERY_REQUIRED, roster);
        }
        if (existing == null
                && deletionData.getTombstones(player.getUniqueID()).size()
                >= CharacterDeletionWorldData.MAX_TOMBSTONES_PER_OWNER) {
            return CharacterOperationResult.failure(
                    CharacterErrorId.DELETE_RECOVERY_LIMIT, roster);
        }

        CharacterPlayerStateSnapshot current;
        try {
            CharacterPlayerStateAccount account =
                    CharacterPlayerStateService.getInstance().ensureBootstrapped(
                            player, roster, playerStateData);
            current = CharacterPlayerStateService.getInstance().getCurrent(
                    account, character.getCharacterId());
            // Save the state first, because the deletion journal points to it.
            CharacterPlayerStateStorage.flush(player.worldObj);
        } catch (CharacterStateValidationException exception) {
            logFailure("delete_validate_state", player.getUniqueID(),
                    character.getCharacterId(), exception);
            return CharacterOperationResult.failure(
                    CharacterErrorId.DELETE_PLAYER_STATE_INVALID, roster);
        } catch (RuntimeException exception) {
            logFailure("delete_save_state", player.getUniqueID(),
                    character.getCharacterId(), exception);
            return CharacterOperationResult.failure(
                    CharacterErrorId.DELETE_PLAYER_STATE_STORAGE_READ_ONLY, roster);
        }

        CharacterDeletionTombstone tombstone =
                CharacterDeletionTombstone.prepared(
                        character,
                        current.getGeneration(),
                        Math.max(1L, System.currentTimeMillis()));
        try {
            deletionData.savePrepared(tombstone);
            // Save the recovery record before touching the fellowship or roster, so a crash can
            // always be restored.
            CharacterDeletionStorage.flush(player.worldObj);
        } catch (RuntimeException exception) {
            logFailure("delete_prepare", player.getUniqueID(),
                    character.getCharacterId(), exception);
            return CharacterOperationResult.failure(
                    CharacterErrorId.DELETE_RECOVERY_STORAGE_READ_ONLY, roster);
        }

        FellowshipOperationResult fellowshipCleanup = FellowshipService.getInstance()
                .removeCharacterForDeletion(player.worldObj, character);
        if (!fellowshipCleanup.isSuccessful()) {
            return CharacterOperationResult.failure(
                    mapFellowshipCleanupError(fellowshipCleanup.getErrorId()), roster);
        }

        RoleplayCharacter removed = roster.removeCharacter(
                character.getCharacterId());
        if (removed == null) {
            return CharacterOperationResult.failure(
                    CharacterErrorId.CHARACTER_NOT_FOUND, roster);
        }
        roster.incrementRevision();
        characterData.saveRoster(roster);

        long deletedAt = Math.max(
                tombstone.getPreparedAt(), System.currentTimeMillis());
        long purgeAfter = LostTalesMath.saturatingAdd(deletedAt,
                (long) Math.max(1, LostTalesConfig.characterDeletionRetentionDays)
                        * MILLIS_PER_DAY);
        tombstone.commit(deletedAt, purgeAfter);
        deletionData.saveTombstone(tombstone);
        try {
            CharacterDeletionStorage.flush(player.worldObj);
        } catch (RuntimeException exception) {
            // The deletion is done at this point. Reporting a failure now would only lead to a
            // retry that conflicts with it.
            logFailure("delete_post_commit_flush", player.getUniqueID(),
                    character.getCharacterId(), exception);
        }
        FMLLog.info("[%s] Deleted character %s for owner %s at state generation %d. It can be"
                + " purged after %d",
                LostTalesMetaData.MOD_ID,
                character.getCharacterId(),
                player.getUniqueID(),
                Long.valueOf(current.getGeneration()),
                Long.valueOf(purgeAfter));
        return CharacterOperationResult.success(true, roster, removed);
    }

    public synchronized CharacterDeletionMaintenanceResult restore(
            World world, UUID ownerId, String accountName,
            EntityPlayerMP online, UUID characterId) {
        if (world == null || world.isRemote || ownerId == null
                || characterId == null) {
            return CharacterDeletionMaintenanceResult.NOT_FOUND;
        }
        try {
            CharacterWorldData characterData = CharacterStorage.get(world);
            CharacterDeletionWorldData deletionData =
                    CharacterDeletionStorage.get(world);
            if (characterData.isReadOnlyForNewerVersion()
                    || deletionData.isReadOnlyForNewerVersion()) {
                return CharacterDeletionMaintenanceResult.STORAGE_READ_ONLY;
            }
            CharacterDeletionTombstone tombstone =
                    deletionData.getTombstone(characterId);
            if (tombstone == null
                    || !ownerId.equals(tombstone.getOwnerId())) {
                return CharacterDeletionMaintenanceResult.NOT_FOUND;
            }
            CharacterRoster roster = characterData.getOrCreateRoster(
                    ownerId);
            RoleplayCharacter existing = roster.getCharacter(characterId);
            if (existing != null) {
                deletionData.removeTombstone(characterId);
                flushCommitted(world, "restore_reconcile",
                        ownerId, characterId);
                return CharacterDeletionMaintenanceResult.RECONCILED;
            }
            if (characterData.containsCharacter(characterId)) {
                return CharacterDeletionMaintenanceResult.CHARACTER_ID_CONFLICT;
            }
            if (!tombstone.isCommitted()) {
                return CharacterDeletionMaintenanceResult.NOT_COMMITTED;
            }
            if (!isRestorable(tombstone, ownerId, System.currentTimeMillis(),
                    WorldClock.hold())) {
                return CharacterDeletionMaintenanceResult.RETENTION_OVER;
            }

            RoleplayCharacter character = tombstone.getCharacterCopy();
            if (roster.getCharacterAtSlot(character.getSlotIndex()) != null) {
                return CharacterDeletionMaintenanceResult.SLOT_OCCUPIED;
            }
            if (nameRefusal(characterData, character,
                    accountName,
                    SeenAccountNames.ofServer(world, ownerId))
                    != CharacterErrorId.NONE) {
                return CharacterDeletionMaintenanceResult.NAME_TAKEN;
            }
            CharacterPlayerStateWorldData playerStateData =
                    CharacterPlayerStateStorage.get(
                            world, ownerId);
            if (playerStateData.isReadOnlyForNewerVersion()
                    || playerStateData.isOwnerBlocked(ownerId)) {
                return CharacterDeletionMaintenanceResult.PLAYER_STATE_UNAVAILABLE;
            }
            CharacterPlayerStateAccount account = playerStateData.getAccount(
                    ownerId);
            CharacterPlayerStateRecord record = account == null ? null
                    : account.getRecord(characterId);
            if (record == null
                    || record.getCurrentGeneration()
                    != tombstone.getStateGeneration()) {
                return CharacterDeletionMaintenanceResult.PLAYER_STATE_UNAVAILABLE;
            }
            CharacterPlayerStateService.getInstance().validateSnapshot(
                    record.getCurrent());

            if (!roster.addCharacter(character)) {
                return CharacterDeletionMaintenanceResult.SLOT_OCCUPIED;
            }
            roster.unlockNextSlotAfter(character.getSlotIndex());
            roster.incrementRevision();
            characterData.saveRoster(roster);
            try {
                CharacterDeletionStorage.flush(world);
            } catch (RuntimeException exception) {
                logFailure("restore_publish_roster", ownerId,
                        characterId, exception);
                return CharacterDeletionMaintenanceResult.INTERNAL_ERROR;
            }
            deletionData.removeTombstone(characterId);
            flushCommitted(world, "restore_commit",
                    ownerId, characterId);
            try {
                if (online != null) {
                    CharacterSyncManager.sendRoster(
                            online,
                            CharacterSyncManager.UNSOLICITED_REQUEST_ID,
                            roster);
                }
            } catch (RuntimeException exception) {
                logFailure("restore_sync", ownerId,
                        characterId, exception);
            }
            FMLLog.info("[%s] Restored character %s for owner %s from state generation %d",
                    LostTalesMetaData.MOD_ID, characterId,
                    ownerId,
                    Long.valueOf(record.getCurrentGeneration()));
            return CharacterDeletionMaintenanceResult.SUCCESS;
        } catch (CharacterStateValidationException exception) {
            logFailure("restore_validate_state", ownerId,
                    characterId, exception);
            return CharacterDeletionMaintenanceResult.PLAYER_STATE_UNAVAILABLE;
        } catch (RuntimeException exception) {
            logFailure("restore", ownerId, characterId, exception);
            return CharacterDeletionMaintenanceResult.INTERNAL_ERROR;
        }
    }

    public synchronized CharacterDeletionMaintenanceResult purge(
            World world, UUID ownerId, UUID characterId) {
        if (!isValidTarget(world, ownerId, characterId)) {
            return CharacterDeletionMaintenanceResult.NOT_FOUND;
        }
        return purge(world, ownerId, characterId, true);
    }

    private CharacterDeletionMaintenanceResult purge(World world,
                                                     UUID ownerId,
                                                     UUID characterId,
                                                     boolean flush) {
        try {
            CharacterWorldData characterData = CharacterStorage.get(world);
            CharacterDeletionWorldData deletionData =
                    CharacterDeletionStorage.get(world);
            if (characterData.isReadOnlyForNewerVersion()
                    || deletionData.isReadOnlyForNewerVersion()) {
                return CharacterDeletionMaintenanceResult.STORAGE_READ_ONLY;
            }
            CharacterDeletionTombstone tombstone =
                    deletionData.getTombstone(characterId);
            if (tombstone == null
                    || !ownerId.equals(tombstone.getOwnerId())) {
                return CharacterDeletionMaintenanceResult.NOT_FOUND;
            }
            if (!tombstone.isCommitted()) {
                return CharacterDeletionMaintenanceResult.NOT_COMMITTED;
            }
            if (!tombstone.isPurgeAllowed(System.currentTimeMillis())) {
                return CharacterDeletionMaintenanceResult.RETENTION_ACTIVE;
            }
            if (characterData.containsCharacter(characterId)) {
                return CharacterDeletionMaintenanceResult.CHARACTER_ID_CONFLICT;
            }

            CharacterPlayerStateWorldData playerStateData =
                    CharacterPlayerStateStorage.get(world, ownerId);
            if (playerStateData.isReadOnlyForNewerVersion()
                    || playerStateData.isOwnerBlocked(ownerId)) {
                return CharacterDeletionMaintenanceResult.PLAYER_STATE_UNAVAILABLE;
            }
            CharacterPlayerStateAccount account = playerStateData.getAccount(
                    ownerId);
            if (account != null) {
                account.removeRecord(characterId);
                playerStateData.saveAccount(account);
            }
            deletionData.removeTombstone(characterId);
            if (flush) {
                flushCommitted(world, "purge_commit", ownerId, characterId);
            }
            int unshared = LostTalesWaystoneSettingsService.characterPurged(
                    world, characterId);
            FMLLog.info("[%s] Purged deleted character %s for owner %s, %d waystone share(s)"
                    + " went with it",
                    LostTalesMetaData.MOD_ID, characterId, ownerId,
                    Integer.valueOf(unshared));
            return CharacterDeletionMaintenanceResult.SUCCESS;
        } catch (RuntimeException exception) {
            logFailure("purge", ownerId, characterId, exception);
            return CharacterDeletionMaintenanceResult.INTERNAL_ERROR;
        }
    }

    public synchronized int purgeExpired(World world, UUID ownerId, int limit) {
        if (world == null || world.isRemote || ownerId == null) {
            return 0;
        }
        try {
            CharacterDeletionWorldData data = CharacterDeletionStorage.get(world);
            if (data.isReadOnlyForNewerVersion()) {
                return 0;
            }
            return purgeAll(world, data.getExpired(ownerId,
                    System.currentTimeMillis(), limit, WorldClock.hold()), "login");
        } catch (RuntimeException exception) {
            logFailure("purge_expired_owner", ownerId, null, exception);
            return 0;
        }
    }

    public synchronized int purgeExpired(World world, int limit) {
        if (world == null || world.isRemote) {
            return 0;
        }
        try {
            CharacterDeletionWorldData data = CharacterDeletionStorage.get(world);
            if (data.isReadOnlyForNewerVersion()) {
                return 0;
            }
            return purgeAll(world, data.getExpired(null,
                    System.currentTimeMillis(), limit, WorldClock.hold()), "start");
        } catch (RuntimeException exception) {
            logFailure("purge_expired", null, null, exception);
            return 0;
        }
    }

    private int purgeAll(World world, List<CharacterDeletionTombstone> due,
                         String when) {
        int purged = 0;
        for (CharacterDeletionTombstone tombstone : due) {
            if (purge(world, tombstone.getOwnerId(), tombstone.getCharacterId(),
                    false) == CharacterDeletionMaintenanceResult.SUCCESS) {
                purged++;
            }
        }
        if (purged > 0) {
            flushCommitted(world, "purge_expired_" + when, null, null);
            FMLLog.info("[%s] Purged %d deleted character(s) past their retention at %s",
                    LostTalesMetaData.MOD_ID, Integer.valueOf(purged), when);
        }
        return purged;
    }

    public synchronized CharacterOperationResult restoreOwn(
            EntityPlayerMP player, long expectedRosterRevision,
            UUID characterId) {
        if (player == null || player.worldObj == null
                || player.worldObj.isRemote) {
            return CharacterOperationResult.failure(
                    CharacterErrorId.INVALID_PLAYER, null);
        }
        if (characterId == null) {
            return CharacterOperationResult.failure(
                    CharacterErrorId.INVALID_CHARACTER_ID, null);
        }
        CharacterValidationResult manage =
                CharacterValidator.validatePlayerCanManage(player);
        if (!manage.isValid()) {
            CharacterErrorId error = manage.getErrorId();
            if (error == CharacterErrorId.PLAYER_DEAD
                    || error == CharacterErrorId.PLAYER_SLEEPING) {
                error = CharacterErrorId.RESTORE_NOT_ALLOWED;
            }
            return CharacterOperationResult.failure(error, null);
        }
        UUID ownerId = player.getUniqueID();
        World world = player.worldObj;
        CharacterRoster roster = null;
        try {
            CharacterWorldData characterData = CharacterStorage.get(world);
            if (characterData.isReadOnlyForNewerVersion()) {
                return CharacterOperationResult.failure(
                        CharacterErrorId.STORAGE_READ_ONLY, null);
            }
            roster = characterData.getOrCreateRoster(ownerId);
            CharacterDeletionWorldData deletionData =
                    CharacterDeletionStorage.get(world);
            if (deletionData.isReadOnlyForNewerVersion()) {
                return CharacterOperationResult.failure(
                        CharacterErrorId.RESTORE_STORAGE_READ_ONLY, roster);
            }
            CharacterValidationResult revision =
                    CharacterValidator.validateExpectedRevision(
                            roster, expectedRosterRevision);
            if (!revision.isValid()) {
                return CharacterOperationResult.failure(
                        revision.getErrorId(), roster);
            }
            CharacterDeletionTombstone tombstone =
                    deletionData.getTombstone(characterId);
            if (!isRestorable(tombstone, ownerId,
                    System.currentTimeMillis(), WorldClock.hold())) {
                return CharacterOperationResult.failure(
                        CharacterErrorId.RESTORE_NOT_FOUND, roster);
            }
            if (characterData.containsCharacter(characterId)) {
                return CharacterOperationResult.failure(
                        CharacterErrorId.RESTORE_NOT_FOUND, roster);
            }
            RoleplayCharacter stored = tombstone.getCharacterCopy();
            CharacterErrorId name = nameRefusal(characterData, stored,
                    SeenAccountNames.accountNameOf(player),
                    SeenAccountNames.ofServer(world, ownerId));
            if (name != CharacterErrorId.NONE) {
                return CharacterOperationResult.failure(name, roster);
            }
            int slot = firstFreeOpenSlot(roster);
            if (slot < 0 || roster.characterCount()
                    >= CharacterRoster.MAX_SLOTS) {
                return CharacterOperationResult.failure(
                        CharacterErrorId.RESTORE_NO_SLOT, roster);
            }
            CharacterPlayerStateWorldData playerStateData =
                    CharacterPlayerStateStorage.get(world, ownerId);
            if (playerStateData.isReadOnlyForNewerVersion()
                    || playerStateData.isOwnerBlocked(ownerId)) {
                return CharacterOperationResult.failure(
                        CharacterErrorId.RESTORE_STATE_UNAVAILABLE, roster);
            }
            CharacterPlayerStateAccount account =
                    playerStateData.getAccount(ownerId);
            CharacterPlayerStateRecord record = account == null ? null
                    : account.getRecord(characterId);
            if (record == null || record.getCurrentGeneration()
                    != tombstone.getStateGeneration()) {
                return CharacterOperationResult.failure(
                        CharacterErrorId.RESTORE_STATE_UNAVAILABLE, roster);
            }
            CharacterPlayerStateService.getInstance().validateSnapshot(
                    record.getCurrent());

            RoleplayCharacter character = RoleplayCharacter.builder(stored)
                    .slot(slot).build();
            if (!roster.addCharacter(character)) {
                return CharacterOperationResult.failure(
                        CharacterErrorId.RESTORE_NO_SLOT, roster);
            }
            roster.unlockNextSlotAfter(slot);
            roster.incrementRevision();
            characterData.saveRoster(roster);
            CharacterDeletionStorage.flush(world);
            deletionData.removeTombstone(characterId);
            flushCommitted(world, "restore_own_commit", ownerId, characterId);
            FMLLog.info("[%s] Owner %s restored deleted character %s into slot %d",
                    LostTalesMetaData.MOD_ID, ownerId, characterId,
                    Integer.valueOf(slot));
            return CharacterOperationResult.success(true, roster, character);
        } catch (CharacterStateValidationException exception) {
            logFailure("restore_own_validate_state", ownerId, characterId,
                    exception);
            return CharacterOperationResult.failure(
                    CharacterErrorId.RESTORE_STATE_UNAVAILABLE, roster);
        } catch (RuntimeException exception) {
            logFailure("restore_own", ownerId, characterId, exception);
            return CharacterOperationResult.failure(
                    CharacterErrorId.INTERNAL_ERROR, roster);
        }
    }

    public synchronized List<DeletedCharacterSummary> deletedOf(World world,
                                                               UUID ownerId) {
        if (world == null || world.isRemote || ownerId == null) {
            return Collections.emptyList();
        }
        try {
            CharacterDeletionWorldData data = CharacterDeletionStorage.get(world);
            if (data.isReadOnlyForNewerVersion()) {
                return Collections.emptyList();
            }
            long now = System.currentTimeMillis();
            WorldClock.Hold hold = WorldClock.hold();
            List<CharacterDeletionTombstone> kept =
                    new ArrayList<CharacterDeletionTombstone>();
            for (CharacterDeletionTombstone tombstone
                    : data.getTombstones(ownerId)) {
                if (isRestorable(tombstone, ownerId, now, hold)) {
                    kept.add(tombstone);
                }
            }
            CharacterDeletionWorldData.sortByPurgeTime(kept);
            List<DeletedCharacterSummary> deleted =
                    new ArrayList<DeletedCharacterSummary>();
            for (CharacterDeletionTombstone tombstone : kept) {
                if (deleted.size() >= CharacterRosterSnapshot.MAX_DELETED) {
                    break;
                }
                RoleplayCharacter character = tombstone.getCharacterCopy();
                deleted.add(new DeletedCharacterSummary(
                        character.getCharacterId(), character.getName(),
                        character.getRaceId(), character.getSkinId(),
                        DeletedCharacterSummary.daysLeft(now,
                                tombstone.getPurgeAfter())));
            }
            return deleted;
        } catch (RuntimeException exception) {
            logFailure("list_deleted", ownerId, null, exception);
            return Collections.emptyList();
        }
    }

    static boolean isRestorable(CharacterDeletionTombstone tombstone,
                                UUID ownerId, long now) {
        return isRestorable(tombstone, ownerId, now, WorldClock.NONE);
    }

    static boolean isRestorable(CharacterDeletionTombstone tombstone,
                                UUID ownerId, long now, WorldClock.Hold hold) {
        return tombstone != null && ownerId != null
                && ownerId.equals(tombstone.getOwnerId())
                && tombstone.isCommitted()
                && (!tombstone.isPurgeAllowed(now)
                        || hold.holds(tombstone.getPurgeAfter()));
    }

    static CharacterErrorId nameRefusal(CharacterWorldData characterData,
                                        RoleplayCharacter character,
                                        String ownAccountName,
                                        SeenAccountNames.Source accounts) {
        String name = character.getName();
        if (LoreCharacterRegistry.getByName(name) != null
                || CharacterNames.isVoice(name)) {
            return CharacterErrorId.NAME_RESERVED;
        }
        if (characterData.isNameTaken(name, character.getCharacterId())) {
            return CharacterErrorId.DUPLICATE_NAME;
        }
        return SeenAccountNames.isAnotherAccountsName(name, ownAccountName,
                accounts) ? CharacterErrorId.ACCOUNT_NAME : CharacterErrorId.NONE;
    }

    static int firstFreeOpenSlot(CharacterRoster roster) {
        for (int slot = 0; slot < roster.getUnlockedSlotCount()
                && slot < CharacterRoster.MAX_SLOTS; slot++) {
            if (roster.getCharacterAtSlot(slot) == null) {
                return slot;
            }
        }
        return -1;
    }

    public synchronized CharacterDeletionMaintenanceResult rollbackInactive(
            World world, UUID ownerId, UUID characterId) {
        if (!isValidTarget(world, ownerId, characterId)) {
            return CharacterDeletionMaintenanceResult.NOT_FOUND;
        }
        try {
            CharacterWorldData characterData = CharacterStorage.get(world);
            if (characterData.isReadOnlyForNewerVersion()) {
                return CharacterDeletionMaintenanceResult.STORAGE_READ_ONLY;
            }
            CharacterRoster roster = characterData.getRoster(ownerId);
            if (roster == null || roster.getCharacter(characterId) == null) {
                return CharacterDeletionMaintenanceResult.NOT_FOUND;
            }
            if (characterId.equals(roster.getActiveCharacterId())) {
                return CharacterDeletionMaintenanceResult.CHARACTER_ACTIVE;
            }
            // No rollback while a switch journal is held, because the switch would undo it.
            CharacterDeletionMaintenanceResult journal = rollbackRefusal(
                    CharacterSwitchSourceRestore.characterRemovalRefusal(
                            world, ownerId));
            if (journal != CharacterDeletionMaintenanceResult.SUCCESS) {
                return journal;
            }
            CharacterPlayerStateWorldData playerStateData =
                    CharacterPlayerStateStorage.get(
                            world, ownerId);
            if (playerStateData.isReadOnlyForNewerVersion()
                    || playerStateData.isOwnerBlocked(ownerId)) {
                return CharacterDeletionMaintenanceResult.PLAYER_STATE_UNAVAILABLE;
            }
            CharacterPlayerStateAccount account = playerStateData.getAccount(
                    ownerId);
            CharacterPlayerStateRecord record = account == null ? null
                    : account.getRecord(characterId);
            if (record == null || record.getPrevious() == null) {
                return CharacterDeletionMaintenanceResult.PREVIOUS_GENERATION_UNAVAILABLE;
            }
            CharacterPlayerStateService stateService =
                    CharacterPlayerStateService.getInstance();
            stateService.validateSnapshot(record.getPrevious());
            CharacterPlayerStateSnapshot rollback = record.createNext(
                    Math.max(1L, System.currentTimeMillis()),
                    record.getPrevious().copyComponents());
            stateService.validateSnapshot(rollback);
            long replacedGeneration = record.getCurrentGeneration();
            record.commit(rollback);
            playerStateData.saveAccount(account);
            flushCommitted(world, "rollback_commit",
                    ownerId, characterId);
            FMLLog.info("[%s] Rolled inactive character %s for owner %s from generation %d into recovery generation %d",
                    LostTalesMetaData.MOD_ID, characterId,
                    ownerId,
                    Long.valueOf(replacedGeneration),
                    Long.valueOf(rollback.getGeneration()));
            return CharacterDeletionMaintenanceResult.SUCCESS;
        } catch (CharacterStateValidationException exception) {
            logFailure("rollback_validate_state", ownerId,
                    characterId, exception);
            return CharacterDeletionMaintenanceResult.PLAYER_STATE_UNAVAILABLE;
        } catch (RuntimeException exception) {
            logFailure("rollback", ownerId, characterId, exception);
            return CharacterDeletionMaintenanceResult.INTERNAL_ERROR;
        }
    }

    static CharacterDeletionMaintenanceResult rollbackRefusal(
            CharacterErrorId journal) {
        if (journal == null || journal == CharacterErrorId.NONE) {
            return CharacterDeletionMaintenanceResult.SUCCESS;
        }
        return journal == CharacterErrorId.SWITCH_JOURNAL_HELD
                ? CharacterDeletionMaintenanceResult.JOURNAL_HELD
                : CharacterDeletionMaintenanceResult.STORAGE_READ_ONLY;
    }

    public synchronized List<CharacterDeletionTombstone> getTombstones(
            World world, UUID ownerId) {
        if (world == null || ownerId == null) {
            return Collections.emptyList();
        }
        CharacterDeletionWorldData data = CharacterDeletionStorage.get(world);
        if (data.isReadOnlyForNewerVersion()) {
            return Collections.emptyList();
        }
        return data.getTombstones(ownerId);
    }

    public synchronized CharacterDeletionTombstone getTombstone(
            World world, UUID characterId) {
        if (world == null || characterId == null) {
            return null;
        }
        CharacterDeletionWorldData data = CharacterDeletionStorage.get(world);
        return data.isReadOnlyForNewerVersion()
                ? null : data.getTombstone(characterId);
    }

    private static boolean isValidTarget(World world, UUID ownerId,
                                         UUID characterId) {
        return world != null && !world.isRemote && ownerId != null
                && characterId != null;
    }

    private static CharacterErrorId mapFellowshipCleanupError(
            FellowshipErrorId errorId) {
        if (errorId == FellowshipErrorId.FELLOWSHIP_STORAGE_READ_ONLY) {
            return CharacterErrorId.FELLOWSHIP_STORAGE_READ_ONLY;
        }
        if (errorId == FellowshipErrorId.INVITATION_STORAGE_READ_ONLY) {
            return CharacterErrorId.FELLOWSHIP_INVITATION_STORAGE_READ_ONLY;
        }
        return CharacterErrorId.FELLOWSHIP_CLEANUP_FAILED;
    }

    private static void flushCommitted(
            World world, String phase, UUID ownerId, UUID characterId) {
        try {
            CharacterDeletionStorage.flush(world);
        } catch (RuntimeException exception) {
            logFailure(phase, ownerId, characterId, exception);
        }
    }

    private static void logFailure(
            String phase, UUID ownerId, UUID characterId, Throwable throwable) {
        FMLLog.warning("[%s] Character deletion phase %s failed for owner %s, character %s: %s",
                LostTalesMetaData.MOD_ID,
                phase,
                ownerId,
                characterId,
                throwable == null ? "unknown" : throwable.toString());
    }
}
