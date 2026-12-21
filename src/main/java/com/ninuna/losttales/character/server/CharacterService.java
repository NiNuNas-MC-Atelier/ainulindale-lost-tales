package com.ninuna.losttales.character.server;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.character.cape.CharacterCapeCatalog;
import com.ninuna.losttales.character.model.CharacterProfile;
import com.ninuna.losttales.character.deletion.CharacterDeletionService;
import com.ninuna.losttales.character.lore.ownership.LoreCharacterOwnershipStorage;
import com.ninuna.losttales.character.lore.ownership.LoreCharacterOwnershipWorldData;
import com.ninuna.losttales.character.model.CharacterRoster;
import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.character.registry.CharacterFactionResolver;
import com.ninuna.losttales.character.storage.CharacterStorage;
import com.ninuna.losttales.character.switching.CharacterSwitchCoordinator;
import com.ninuna.losttales.character.storage.CharacterWorldData;
import com.ninuna.losttales.character.validation.CharacterAppearanceValidationResult;
import com.ninuna.losttales.character.validation.CharacterCreationValidationResult;
import com.ninuna.losttales.character.validation.CharacterErrorId;
import com.ninuna.losttales.character.validation.CharacterNames;
import com.ninuna.losttales.character.validation.CharacterValidationResult;
import com.ninuna.losttales.character.validation.CharacterValidator;
import com.ninuna.losttales.character.validation.ValidatedCharacterAppearance;
import com.ninuna.losttales.character.validation.ValidatedCharacterCreation;
import com.ninuna.losttales.compat.lotr.LotrCharacterAdapter;
import cpw.mods.fml.common.FMLLog;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.World;

import java.util.UUID;

// Call on the server thread only.
public final class CharacterService {

    private static final int UUID_GENERATION_ATTEMPTS = 8;

    private final CharacterFactionResolver factionResolver;
    private final CharacterCapeEligibilityPolicy capeEligibilityPolicy;

    public CharacterService(CharacterFactionResolver factionResolver,
                            CharacterCapeEligibilityPolicy capeEligibilityPolicy) {
        if (factionResolver == null) {
            throw new IllegalArgumentException("factionResolver must not be null");
        }
        if (capeEligibilityPolicy == null) {
            throw new IllegalArgumentException("capeEligibilityPolicy must not be null");
        }
        this.factionResolver = factionResolver;
        this.capeEligibilityPolicy = capeEligibilityPolicy;
    }

    public static CharacterService getInstance() {
        return Holder.INSTANCE;
    }

    public synchronized CharacterOperationResult ensureRoster(EntityPlayerMP player) {
        CharacterValidationResult playerValidation = validateServerPlayer(player);
        if (!playerValidation.isValid()) {
            return CharacterOperationResult.failure(playerValidation.getErrorId(), null);
        }

        CharacterWorldData data = getData(player);
        if (data == null) {
            return CharacterOperationResult.failure(CharacterErrorId.INTERNAL_ERROR, null);
        }
        if (data.isReadOnlyForNewerVersion()) {
            return CharacterOperationResult.failure(CharacterErrorId.STORAGE_READ_ONLY, null);
        }
        CharacterRoster existing = data.getRoster(player.getUniqueID());
        if (existing != null) {
            return CharacterOperationResult.success(false, existing, existing.getActiveCharacter());
        }
        CharacterRoster created = data.getOrCreateRoster(player.getUniqueID());
        return CharacterOperationResult.success(true, created, null);
    }

    public synchronized CharacterOperationResult createCharacter(
            EntityPlayerMP player, CharacterCreationRequest request) {
        CharacterValidationResult playerValidation = validateServerPlayer(player);
        if (!playerValidation.isValid()) {
            return CharacterOperationResult.failure(playerValidation.getErrorId(), null);
        }
        CharacterValidationResult managementValidation =
                CharacterValidator.validatePlayerCanManage(player);
        if (!managementValidation.isValid()) {
            return CharacterOperationResult.failure(managementValidation.getErrorId(), null);
        }

        CharacterWorldData data = getData(player);
        if (data == null) {
            return CharacterOperationResult.failure(CharacterErrorId.INTERNAL_ERROR, null);
        }
        if (data.isReadOnlyForNewerVersion()) {
            return CharacterOperationResult.failure(CharacterErrorId.STORAGE_READ_ONLY, null);
        }
        CharacterRoster roster = data.getOrCreateRoster(player.getUniqueID());
        CharacterCreationValidationResult validation = CharacterValidator.validateCreation(
                roster, request, this.factionResolver);
        if (!validation.isValid()) {
            return CharacterOperationResult.failure(validation.getErrorId(), roster);
        }

        ValidatedCharacterCreation creation = validation.getCreation();
        if (nameTakenElsewhere(data, player.getUniqueID(), creation.getName())) {
            return CharacterOperationResult.failure(CharacterErrorId.DUPLICATE_NAME, roster);
        }
        if (isAnotherAccountsName(player, creation.getName())) {
            return CharacterOperationResult.failure(CharacterErrorId.ACCOUNT_NAME, roster);
        }
        RoleplayCharacter character = createUniqueCharacter(
                data, player.getUniqueID(), creation);
        if (character == null) {
            return CharacterOperationResult.failure(CharacterErrorId.INTERNAL_ERROR, roster);
        }
        CharacterValidationResult cape = this.capeEligibilityPolicy.validate(
                player, character, request.getCosmeticCapeId());
        if (!cape.isValid()) {
            return CharacterOperationResult.failure(cape.getErrorId(), roster);
        }
        character.setCapeSettings(request.isMinecraftCapeVisible(),
                request.getCosmeticCapeId());
        if (!roster.addCharacter(character)) {
            return CharacterOperationResult.failure(CharacterErrorId.INTERNAL_ERROR, roster);
        }

        roster.unlockNextSlotAfter(creation.getSlotIndex());
        roster.incrementRevision();
        data.saveRoster(roster);
        return CharacterOperationResult.success(true, roster, character);
    }

    public CharacterOperationResult selectCharacter(
            EntityPlayerMP player, int requestId,
            long expectedRosterRevision, UUID characterId) {
        return CharacterSwitchCoordinator.getInstance().selectCharacter(
                player, requestId, expectedRosterRevision, characterId);
    }

    public synchronized CharacterOperationResult renameByAdmin(World world,
            UUID ownerId, String accountName, UUID characterId, String newName) {
        if (world == null || world.isRemote || ownerId == null || characterId == null) {
            return CharacterOperationResult.failure(CharacterErrorId.INVALID_CHARACTER_ID, null);
        }
        CharacterWorldData data = CharacterStorage.get(world);
        if (data.isReadOnlyForNewerVersion()) {
            return CharacterOperationResult.failure(CharacterErrorId.STORAGE_READ_ONLY, null);
        }
        CharacterRoster roster = data.getRoster(ownerId);
        RoleplayCharacter current = roster == null ? null : roster.getCharacter(characterId);
        if (current == null) {
            return CharacterOperationResult.failure(CharacterErrorId.CHARACTER_NOT_FOUND, roster);
        }
        CharacterErrorId lore = refuseLoreCharacter(world, characterId,
                CharacterErrorId.LORE_CHARACTER_KEEPS_NAME);
        if (lore != CharacterErrorId.NONE) {
            return CharacterOperationResult.failure(lore, roster);
        }
        CharacterAppearanceValidationResult appearance =
                CharacterValidator.validateAppearance(roster, characterId,
                        newName, current.getRaceId(),
                        current.getBodyTypeId(), current.getSkinId(),
                        current.getArmsId(), current.getChestTypeId(),
                        current.getProfile().section(CharacterProfile.Section.HISTORY),
                        current.getAge());
        if (!appearance.isValid()) {
            return CharacterOperationResult.failure(appearance.getErrorId(), roster);
        }
        String name = appearance.getAppearance().getName();
        if (nameTakenElsewhere(data, ownerId, name)) {
            return CharacterOperationResult.failure(CharacterErrorId.DUPLICATE_NAME, roster);
        }
        if (SeenAccountNames.isAnotherAccountsName(name, accountName,
                SeenAccountNames.ofServer(world, ownerId))) {
            return CharacterOperationResult.failure(CharacterErrorId.ACCOUNT_NAME, roster);
        }
        if (name.equals(current.getName())) {
            return CharacterOperationResult.success(false, roster, current);
        }
        RoleplayCharacter renamed = RoleplayCharacter.builder(current).name(name).build();
        if (!roster.replaceCharacter(renamed)) {
            return CharacterOperationResult.failure(CharacterErrorId.INTERNAL_ERROR, roster);
        }
        roster.incrementRevision();
        data.saveRoster(roster);
        FMLLog.info("[%s] Character %s of %s renamed by an administrator",
                LostTalesMetaData.MOD_ID, characterId, ownerId);
        return CharacterOperationResult.success(true, roster, renamed);
    }

    private static boolean nameTakenElsewhere(CharacterWorldData data,
                                              UUID ownerId, String name) {
        for (CharacterRoster other : data.getRosters()) {
            if (other == null || ownerId.equals(other.getOwnerId())) {
                continue;
            }
            for (RoleplayCharacter character : other.getCharacters()) {
                if (character != null && CharacterNames.same(name, character.getName())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isAnotherAccountsName(EntityPlayerMP player,
                                                 String name) {
        return SeenAccountNames.isAnotherAccountsName(name,
                SeenAccountNames.accountNameOf(player),
                SeenAccountNames.ofServer(player.worldObj, player.getUniqueID()));
    }

    public synchronized CharacterOperationResult updateCapeSettings(
            EntityPlayerMP player, long expectedRosterRevision, UUID characterId,
            boolean showMinecraftCape, String cosmeticCapeId) {
        CharacterValidationResult playerValidation = validateServerPlayer(player);
        if (!playerValidation.isValid()) {
            return CharacterOperationResult.failure(playerValidation.getErrorId(), null);
        }
        CharacterValidationResult managementValidation =
                CharacterValidator.validatePlayerCanManage(player);
        if (!managementValidation.isValid()) {
            CharacterErrorId error = managementValidation.getErrorId();
            if (error == CharacterErrorId.PLAYER_DEAD
                    || error == CharacterErrorId.PLAYER_SLEEPING) {
                error = CharacterErrorId.CAPE_UPDATE_NOT_ALLOWED;
            }
            return CharacterOperationResult.failure(error, null);
        }

        CharacterWorldData data = getData(player);
        if (data == null) {
            return CharacterOperationResult.failure(CharacterErrorId.INTERNAL_ERROR, null);
        }
        if (data.isReadOnlyForNewerVersion()) {
            return CharacterOperationResult.failure(CharacterErrorId.STORAGE_READ_ONLY, null);
        }
        CharacterRoster roster = data.getOrCreateRoster(player.getUniqueID());
        CharacterValidationResult referenceValidation =
                CharacterValidator.validateCharacterReference(
                        roster, characterId, expectedRosterRevision);
        if (!referenceValidation.isValid()) {
            return CharacterOperationResult.failure(
                    referenceValidation.getErrorId(), roster);
        }
        RoleplayCharacter character = roster.getCharacter(characterId);
        boolean kept = character.getCosmeticCapeId().equals(cosmeticCapeId);
        if (!kept && !CharacterCapeCatalog.isValidSelection(cosmeticCapeId)) {
            return CharacterOperationResult.failure(CharacterErrorId.INVALID_CAPE, roster);
        }
        CharacterValidationResult eligibility = kept
                ? CharacterValidationResult.success()
                : this.capeEligibilityPolicy.validate(player, character, cosmeticCapeId);
        if (!eligibility.isValid()) {
            CharacterErrorId error = eligibility.getErrorId();
            if (error == CharacterErrorId.NONE) {
                error = CharacterErrorId.CAPE_NOT_ELIGIBLE;
            }
            return CharacterOperationResult.failure(error, roster);
        }

        boolean changed = character.setCapeSettings(showMinecraftCape,
                cosmeticCapeId);
        if (changed) {
            roster.incrementRevision();
            data.saveRoster(roster);
        }
        return CharacterOperationResult.success(changed, roster, character);
    }

    // Lore characters can't be edited, because their record passes from player to player.
    public synchronized CharacterOperationResult updateProfile(
            EntityPlayerMP player, long expectedRosterRevision, UUID characterId,
            CharacterProfile requestedProfile, int requestedAge) {
        CharacterValidationResult playerValidation = validateServerPlayer(player);
        if (!playerValidation.isValid()) {
            return CharacterOperationResult.failure(playerValidation.getErrorId(), null);
        }
        CharacterValidationResult managementValidation =
                CharacterValidator.validatePlayerCanManage(player);
        if (!managementValidation.isValid()) {
            CharacterErrorId error = managementValidation.getErrorId();
            if (error == CharacterErrorId.PLAYER_DEAD
                    || error == CharacterErrorId.PLAYER_SLEEPING) {
                error = CharacterErrorId.PROFILE_UPDATE_NOT_ALLOWED;
            }
            return CharacterOperationResult.failure(error, null);
        }

        CharacterWorldData data = getData(player);
        if (data == null) {
            return CharacterOperationResult.failure(CharacterErrorId.INTERNAL_ERROR, null);
        }
        if (data.isReadOnlyForNewerVersion()) {
            return CharacterOperationResult.failure(CharacterErrorId.STORAGE_READ_ONLY, null);
        }
        CharacterRoster roster = data.getOrCreateRoster(player.getUniqueID());
        CharacterValidationResult reference = CharacterValidator.validateCharacterReference(
                roster, characterId, expectedRosterRevision);
        if (!reference.isValid()) {
            return CharacterOperationResult.failure(reference.getErrorId(), roster);
        }
        CharacterErrorId lore = refuseLoreCharacter(player, characterId,
                CharacterErrorId.LORE_CHARACTER_CANNOT_EDIT);
        if (lore != CharacterErrorId.NONE) {
            return CharacterOperationResult.failure(lore, roster);
        }
        CharacterProfile profile = CharacterValidator.normalizeProfile(
                requestedProfile);
        CharacterValidationResult validation = CharacterValidator.validateProfile(
                profile, requestedAge);
        if (!validation.isValid()) {
            return CharacterOperationResult.failure(validation.getErrorId(),
                    roster);
        }

        RoleplayCharacter current = roster.getCharacter(characterId);
        if (current.getAge() == requestedAge
                && current.getProfile().equals(profile)) {
            return CharacterOperationResult.success(false, roster, current);
        }
        RoleplayCharacter updated = RoleplayCharacter.builder(current)
                .profile(profile)
                .age(requestedAge)
                .build();
        if (!roster.replaceCharacter(updated)) {
            return CharacterOperationResult.failure(CharacterErrorId.INTERNAL_ERROR, roster);
        }
        roster.incrementRevision();
        data.saveRoster(roster);
        return CharacterOperationResult.success(true, roster, updated);
    }

    public synchronized CharacterOperationResult updateLook(
            EntityPlayerMP player, long expectedRosterRevision, UUID characterId,
            String skinId, String armsId, String chestTypeId) {
        CharacterValidationResult playerValidation = validateServerPlayer(player);
        if (!playerValidation.isValid()) {
            return CharacterOperationResult.failure(playerValidation.getErrorId(), null);
        }
        CharacterValidationResult managementValidation =
                CharacterValidator.validatePlayerCanManage(player);
        if (!managementValidation.isValid()) {
            CharacterErrorId error = managementValidation.getErrorId();
            if (error == CharacterErrorId.PLAYER_DEAD
                    || error == CharacterErrorId.PLAYER_SLEEPING) {
                error = CharacterErrorId.LOOK_UPDATE_NOT_ALLOWED;
            }
            return CharacterOperationResult.failure(error, null);
        }

        CharacterWorldData data = getData(player);
        if (data == null) {
            return CharacterOperationResult.failure(CharacterErrorId.INTERNAL_ERROR, null);
        }
        if (data.isReadOnlyForNewerVersion()) {
            return CharacterOperationResult.failure(CharacterErrorId.STORAGE_READ_ONLY, null);
        }
        CharacterRoster roster = data.getOrCreateRoster(player.getUniqueID());
        CharacterValidationResult reference = CharacterValidator.validateCharacterReference(
                roster, characterId, expectedRosterRevision);
        if (!reference.isValid()) {
            return CharacterOperationResult.failure(reference.getErrorId(), roster);
        }
        CharacterErrorId lore = refuseLoreCharacter(player, characterId,
                CharacterErrorId.LORE_CHARACTER_KEEPS_LOOK);
        if (lore != CharacterErrorId.NONE) {
            return CharacterOperationResult.failure(lore, roster);
        }
        RoleplayCharacter current = roster.getCharacter(characterId);
        CharacterAppearanceValidationResult validation =
                CharacterValidator.validateLook(current, skinId, armsId,
                        chestTypeId);
        if (!validation.isValid()) {
            return CharacterOperationResult.failure(validation.getErrorId(),
                    roster);
        }
        ValidatedCharacterAppearance look = validation.getAppearance();
        if (look.getSkinId().equals(current.getSkinId())
                && look.getArmsId().equals(current.getArmsId())
                && look.getChestTypeId().equals(current.getChestTypeId())) {
            return CharacterOperationResult.success(false, roster, current);
        }
        RoleplayCharacter updated = RoleplayCharacter.builder(current)
                .skin(look.getSkinId())
                .arms(look.getArmsId())
                .chestType(look.getChestTypeId())
                .build();
        if (!roster.replaceCharacter(updated)) {
            return CharacterOperationResult.failure(CharacterErrorId.INTERNAL_ERROR, roster);
        }
        roster.incrementRevision();
        data.saveRoster(roster);
        return CharacterOperationResult.success(true, roster, updated);
    }

    public synchronized CharacterOperationResult deleteCharacter(
            EntityPlayerMP player, long expectedRosterRevision, UUID characterId) {
        CharacterValidationResult playerValidation = validateServerPlayer(player);
        if (!playerValidation.isValid()) {
            return CharacterOperationResult.failure(playerValidation.getErrorId(), null);
        }
        CharacterValidationResult managementValidation =
                CharacterValidator.validatePlayerCanManage(player);
        if (!managementValidation.isValid()) {
            CharacterErrorId error = managementValidation.getErrorId();
            if (error == CharacterErrorId.PLAYER_DEAD
                    || error == CharacterErrorId.PLAYER_SLEEPING) {
                error = CharacterErrorId.DELETE_NOT_ALLOWED;
            }
            return CharacterOperationResult.failure(error, null);
        }

        CharacterWorldData data = getData(player);
        if (data == null) {
            return CharacterOperationResult.failure(CharacterErrorId.INTERNAL_ERROR, null);
        }
        if (data.isReadOnlyForNewerVersion()) {
            return CharacterOperationResult.failure(CharacterErrorId.STORAGE_READ_ONLY, null);
        }
        CharacterRoster roster = data.getOrCreateRoster(player.getUniqueID());
        CharacterValidationResult validation = CharacterValidator.validateCharacterReference(
                roster, characterId, expectedRosterRevision);
        if (!validation.isValid()) {
            return CharacterOperationResult.failure(validation.getErrorId(), roster);
        }

        if (characterId.equals(roster.getActiveCharacterId())) {
            return CharacterOperationResult.failure(
                    CharacterErrorId.DELETE_ACTIVE_CHARACTER, roster);
        }

        RoleplayCharacter character = roster.getCharacter(characterId);
        CharacterErrorId lore = refuseLoreCharacter(player, characterId,
                CharacterErrorId.LORE_CHARACTER_CANNOT_DELETE);
        if (lore != CharacterErrorId.NONE) {
            return CharacterOperationResult.failure(lore, roster);
        }
        return CharacterDeletionService.getInstance().delete(
                player, data, roster, character);
    }

    private static CharacterErrorId refuseLoreCharacter(EntityPlayerMP player,
                                                        UUID characterId,
                                                        CharacterErrorId refusal) {
        return refuseLoreCharacter(player.worldObj, characterId, refusal);
    }

    private static CharacterErrorId refuseLoreCharacter(World world,
                                                        UUID characterId,
                                                        CharacterErrorId refusal) {
        try {
            LoreCharacterOwnershipWorldData loreOwnership =
                    LoreCharacterOwnershipStorage.get(world);
            if (loreOwnership.isReadOnly()) {
                return CharacterErrorId.LORE_CHARACTER_OWNERSHIP_STORAGE_READ_ONLY;
            }
            return loreOwnership.getRecordByCharacterId(characterId) != null
                    ? refusal : CharacterErrorId.NONE;
        } catch (RuntimeException exception) {
            FMLLog.warning("[%s] Lore character ownership could not be read for character %s: %s",
                    LostTalesMetaData.MOD_ID, characterId, exception.toString());
            return CharacterErrorId.LORE_CHARACTER_OWNERSHIP_STORAGE_READ_ONLY;
        }
    }

    private CharacterValidationResult validateServerPlayer(EntityPlayerMP player) {
        if (player == null || player.worldObj == null) {
            return CharacterValidationResult.failure(CharacterErrorId.INVALID_PLAYER);
        }
        if (player.worldObj.isRemote) {
            return CharacterValidationResult.failure(CharacterErrorId.CLIENT_SIDE_REQUEST);
        }
        return CharacterValidationResult.success();
    }

    private CharacterWorldData getData(EntityPlayerMP player) {
        try {
            return CharacterStorage.get(player.worldObj);
        } catch (RuntimeException exception) {
            FMLLog.warning("[%s] Could not read the character data for player %s: %s",
                    LostTalesMetaData.MOD_ID, player.getUniqueID(), exception.toString());
            return null;
        }
    }

    private RoleplayCharacter createUniqueCharacter(CharacterWorldData data, UUID ownerId,
                                                     ValidatedCharacterCreation creation) {
        for (int attempt = 0; attempt < UUID_GENERATION_ATTEMPTS; attempt++) {
            UUID characterId = UUID.randomUUID();
            if (data.containsCharacter(characterId)) {
                continue;
            }
            return RoleplayCharacter.builder(characterId, ownerId)
                    .slot(creation.getSlotIndex())
                    .name(creation.getName())
                    .race(creation.getRaceId())
                    .bodyType(creation.getBodyTypeId())
                    .skin(creation.getSkinId())
                    .age(creation.getAge())
                    .startingFaction(creation.getStartingFactionId())
                    .createdAt(System.currentTimeMillis())
                    .startingWaypoint(creation.getStartingWaypointId())
                    .unconventionalSettings(creation.hasUnconventionalSettings())
                    .profile(CharacterProfile.EMPTY.withSection(
                            CharacterProfile.Section.HISTORY,
                            creation.getHistory()))
                    .arms(creation.getArmsId())
                    .chestType(creation.getChestTypeId())
                    .build();
        }
        return null;
    }

    private static final class Holder {
        private static final CharacterService INSTANCE =
                new CharacterService(
                        LotrCharacterAdapter.getInstance(),
                        new AllowlistedCharacterCapeEligibilityPolicy());
    }
}
