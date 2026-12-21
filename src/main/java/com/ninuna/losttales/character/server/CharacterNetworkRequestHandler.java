package com.ninuna.losttales.character.server;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.character.deletion.CharacterDeletionService;
import com.ninuna.losttales.character.model.CharacterProfile;
import com.ninuna.losttales.character.sync.CharacterAppearance;
import com.ninuna.losttales.character.sync.CharacterOperationType;
import com.ninuna.losttales.character.validation.CharacterErrorId;
import com.ninuna.losttales.chat.server.LostTalesChatService;
import com.ninuna.losttales.fellowship.server.FellowshipSyncManager;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerSyncManager;
import com.ninuna.losttales.character.lore.ownership.LoreCharacterOwnershipRecord;
import com.ninuna.losttales.character.lore.ownership.LoreCharacterOwnershipStorage;
import com.ninuna.losttales.character.lore.sync.LoreCharacterSyncManager;
import com.ninuna.losttales.character.lore.transfer.LoreCharacterTransferCoordinator;
import cpw.mods.fml.common.FMLLog;
import net.minecraft.entity.player.EntityPlayerMP;

import java.util.UUID;

public final class CharacterNetworkRequestHandler {

    private CharacterNetworkRequestHandler() {}

    public static void handleRosterRequest(final EntityPlayerMP player, final int requestId) {
        execute(player, requestId, CharacterOperationType.REQUEST_ROSTER, new Operation() {
            @Override
            public CharacterOperationResult run() {
                return CharacterService.getInstance().ensureRoster(player);
            }
        });
    }

    public static void handleCreateRequest(final EntityPlayerMP player, final int requestId,
                                           final CharacterCreationRequest request) {
        final boolean first = CharacterJoin.isWaiting(player);
        execute(player, requestId, CharacterOperationType.CREATE, new Operation() {
            @Override
            public CharacterOperationResult run() {
                CharacterOperationResult made = CharacterService.getInstance()
                        .createCharacter(player, request);
                if (!first || !made.isSuccessful() || made.getCharacter() == null) {
                    return made;
                }
                CharacterOperationResult joined = CharacterJoin.join(player,
                        made.getCharacter().getCharacterId());
                return joined.isSuccessful() ? joined : made;
            }
        });
    }

    public static void handleSelectRequest(final EntityPlayerMP player, final int requestId,
                                           final long expectedRosterRevision,
                                           final UUID characterId) {
        execute(player, requestId, CharacterOperationType.SELECT, new Operation() {
            @Override
            public CharacterOperationResult run() {
                return CharacterService.getInstance().selectCharacter(
                        player, requestId, expectedRosterRevision, characterId);
            }
        });
    }

    public static void handleDeleteRequest(final EntityPlayerMP player, final int requestId,
                                           final long expectedRosterRevision,
                                           final UUID characterId) {
        FellowshipSyncManager.AudienceSnapshot affectedAudience =
                FellowshipSyncManager.captureCharacterRelationsAudience(
                        player == null ? null : player.worldObj, characterId);
        execute(player, requestId, CharacterOperationType.DELETE, new Operation() {
            @Override
            public CharacterOperationResult run() {
                return CharacterService.getInstance().deleteCharacter(
                        player, expectedRosterRevision, characterId);
            }
        }, affectedAudience);
    }

    public static void handleCapeUpdateRequest(final EntityPlayerMP player,
                                               final int requestId,
                                               final long expectedRosterRevision,
                                               final UUID characterId,
                                               final boolean showMinecraftCape,
                                               final String cosmeticCapeId) {
        execute(player, requestId, CharacterOperationType.CAPE_UPDATE, new Operation() {
            @Override
            public CharacterOperationResult run() {
                return CharacterService.getInstance().updateCapeSettings(
                        player,
                        expectedRosterRevision,
                        characterId,
                        showMinecraftCape,
                        cosmeticCapeId);
            }
        });
    }

    public static void handleProfileUpdateRequest(final EntityPlayerMP player,
                                                  final int requestId,
                                                  final long expectedRosterRevision,
                                                  final UUID characterId,
                                                  final CharacterProfile profile,
                                                  final int age) {
        execute(player, requestId, CharacterOperationType.PROFILE_UPDATE,
                new Operation() {
                    @Override
                    public CharacterOperationResult run() {
                        return CharacterService.getInstance().updateProfile(
                                player,
                                expectedRosterRevision,
                                characterId,
                                profile,
                                age);
                    }
                });
    }

    public static void handleLookUpdateRequest(final EntityPlayerMP player,
                                               final int requestId,
                                               final long expectedRosterRevision,
                                               final UUID characterId,
                                               final String skinId,
                                               final String armsId,
                                               final String chestTypeId) {
        execute(player, requestId, CharacterOperationType.LOOK_UPDATE,
                new Operation() {
                    @Override
                    public CharacterOperationResult run() {
                        return CharacterService.getInstance().updateLook(
                                player, expectedRosterRevision, characterId,
                                skinId, armsId, chestTypeId);
                    }
                });
    }

    public static void handleRestoreRequest(final EntityPlayerMP player,
                                            final int requestId,
                                            final long expectedRosterRevision,
                                            final UUID characterId) {
        execute(player, requestId, CharacterOperationType.RESTORE,
                new Operation() {
                    @Override
                    public CharacterOperationResult run() {
                        return CharacterDeletionService.getInstance().restoreOwn(
                                player, expectedRosterRevision, characterId);
                    }
                });
    }

    public static void handleLoreClaimRequest(
            final EntityPlayerMP player,
            final int requestId,
            final String loreCharacterId,
            final long expectedOwnershipRevision,
            final long expectedRosterRevision,
            final int slotIndex) {
        execute(player, requestId, CharacterOperationType.LORE_CLAIM,
                new Operation() {
                    @Override public CharacterOperationResult run() {
                        return LoreCharacterTransferCoordinator.getInstance()
                                .claim(player, loreCharacterId,
                                        expectedOwnershipRevision,
                                        expectedRosterRevision, slotIndex);
                    }
                }, figureAudience(player, loreCharacterId));
    }

    public static void handleLoreReleaseRequest(
            final EntityPlayerMP player,
            final int requestId,
            final String loreCharacterId,
            final long expectedOwnershipRevision,
            final long expectedRosterRevision) {
        execute(player, requestId, CharacterOperationType.LORE_RELEASE,
                new Operation() {
                    @Override public CharacterOperationResult run() {
                        return LoreCharacterTransferCoordinator.getInstance()
                                .release(player, loreCharacterId,
                                        expectedOwnershipRevision,
                                        expectedRosterRevision);
                    }
                }, figureAudience(player, loreCharacterId));
    }

    private static FellowshipSyncManager.AudienceSnapshot figureAudience(
            EntityPlayerMP player, String loreCharacterId) {
        UUID characterId = null;
        if (player != null && player.worldObj != null) {
            try {
                LoreCharacterOwnershipRecord record = LoreCharacterOwnershipStorage
                        .get(player.worldObj).getRecord(loreCharacterId);
                characterId = record == null ? null : record.getCharacterId();
            } catch (RuntimeException unreadable) {
                // The claim or release refuses an unreadable store itself.
            }
        }
        return FellowshipSyncManager.captureCharacterRelationsAudience(
                player == null ? null : player.worldObj, characterId);
    }

    private static void execute(EntityPlayerMP player,
                                int requestId,
                                CharacterOperationType operationType,
                                Operation operation) {
        execute(player, requestId, operationType, operation, null);
    }

    private static void execute(EntityPlayerMP player,
                                int requestId,
                                CharacterOperationType operationType,
                                Operation operation,
                                FellowshipSyncManager.AudienceSnapshot affectedAudience) {
        if (CharacterJoin.isWaiting(player)
                && operationType != CharacterOperationType.REQUEST_ROSTER
                && operationType != CharacterOperationType.CREATE) {
            CharacterSyncManager.sendFailure(player, requestId, operationType,
                    CharacterErrorId.FIRST_CHARACTER_PENDING);
            return;
        }
        if (CharacterJoin.waitsOnUnreadableStore(player)
                && operationType == CharacterOperationType.REQUEST_ROSTER) {
            if (!CharacterPlayerEventHandler.retryUnreadable(player)) {
                CharacterSyncManager.sendUnreadable(player, requestId);
                return;
            }
        }
        CharacterAppearance lookBefore = operationType == CharacterOperationType.REQUEST_ROSTER
                ? null : CharacterAppearanceSyncManager.appearanceOf(player);
        CharacterOperationResult result;
        try {
            result = operation.run();
        } catch (Throwable throwable) {
            FMLLog.warning("[%s] Character %s request failed for player %s: %s",
                    LostTalesMetaData.MOD_ID,
                    operationType.getId(),
                    player == null ? "unknown" : player.getUniqueID(),
                    throwable.toString());
            CharacterSyncManager.sendFailure(
                    player, requestId, operationType,
                    CharacterErrorId.INTERNAL_ERROR);
            return;
        }

        if (result.isSuccessful() && result.wasChanged()
                && result.getRoster() != null
                && operationType != CharacterOperationType.REQUEST_ROSTER) {
            try {
                if (touchesGameplay(operationType)) {
                    CharacterRaceGameplayHandler.apply(player);
                }
                CharacterAppearanceSyncManager.broadcastIfChanged(
                        player, lookBefore, result.getRoster());
                if (operationType == CharacterOperationType.LORE_CLAIM
                        || operationType == CharacterOperationType.LORE_RELEASE) {
                    LoreCharacterSyncManager.broadcast(player);
                }
                if (operationType == CharacterOperationType.PROFILE_UPDATE
                        && result.getCharacter() != null) {
                    CharacterProfileViews.send(player,
                            result.getCharacter().getCharacterId());
                }
                if (touchesGameplay(operationType)) {
                    FellowshipSyncManager.sendState(
                            player, FellowshipSyncManager.UNSOLICITED_REQUEST_ID);
                    FellowshipSyncManager.sendStateToAudience(
                            affectedAudience, player.getUniqueID());
                    FellowshipSyncManager.presenceChanged(player.getUniqueID());
                    LostTalesMapMarkerSyncManager.sync(player);
                }
                if (operationType == CharacterOperationType.SELECT) {
                    LostTalesChatService.sendAccess(player);
                }
            } catch (Throwable synchronizationFailure) {
                FMLLog.warning("[%s] Character %s went through for player %s, but syncing"
                        + " afterwards failed: %s",
                        LostTalesMetaData.MOD_ID,
                        operationType.getId(),
                        player == null ? "unknown" : player.getUniqueID(),
                        synchronizationFailure.toString());
            }
        }

        try {
            CharacterSyncManager.sendResultAndRoster(
                    player, requestId, operationType, result);
        } catch (Throwable responseFailure) {
            FMLLog.warning("[%s] Could not send the character %s result to player %s: %s",
                    LostTalesMetaData.MOD_ID,
                    operationType.getId(),
                    player == null ? "unknown" : player.getUniqueID(),
                    responseFailure.toString());
        }
    }

    private static boolean touchesGameplay(CharacterOperationType operationType) {
        return operationType != CharacterOperationType.CAPE_UPDATE
                && operationType != CharacterOperationType.PROFILE_UPDATE
                && operationType != CharacterOperationType.LOOK_UPDATE
                && operationType != CharacterOperationType.RESTORE;
    }

    private interface Operation {
        CharacterOperationResult run();
    }
}
