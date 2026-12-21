package com.ninuna.losttales.character.server;

import com.ninuna.losttales.character.deletion.CharacterDeletionService;
import com.ninuna.losttales.character.state.CharacterLastSeen;
import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.accessory.player.AccessoryInventorySyncManager;
import com.ninuna.losttales.accessory.player.AccessoryRecoveryService;
import com.ninuna.losttales.accessory.effect.AccessoryEffectService;
import com.ninuna.losttales.chat.server.LostTalesChatService;
import com.ninuna.losttales.character.switching.CharacterLifecycleStateTracker;
import com.ninuna.losttales.character.switching.CharacterSwitchCoordinator;
import com.ninuna.losttales.character.identity.PlayableIdentity;
import com.ninuna.losttales.character.identity.PlayableIdentityResolver;
import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.compat.lotr.hired.LotrHiredUnitCustody;
import com.ninuna.losttales.character.lore.transfer.LoreCharacterTransferCoordinator;
import com.ninuna.losttales.character.validation.CharacterErrorId;
import com.ninuna.losttales.chat.server.ChatPresenceService;
import com.ninuna.losttales.chat.server.ChatServerStatus;
import cpw.mods.fml.common.FMLLog;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerChangedDimensionEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedOutEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerRespawnEvent;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

public final class CharacterPlayerEventHandler {

    private static final int PURGES_AT_LOGIN = 32;

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerLoggedInEvent event) {
        if (event != null && event.player instanceof EntityPlayerMP) {
            CharacterRaceCatalogSync.send((EntityPlayerMP) event.player);
        }
        initializePlayer(event == null ? null : event.player, LifecycleAction.LOGIN);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlayerLoggedOut(PlayerLoggedOutEvent event) {
        if (event == null || !(event.player instanceof EntityPlayerMP)) {
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        PlayableIdentityResolver.Resolution leaving = PlayableIdentityResolver.resolve(player);
        if (leaving.isAvailable()) {
            CharacterLastSeen.saw(player.worldObj, leaving.getCharacter() == null
                    ? player.getUniqueID() : leaving.getCharacter().getCharacterId());
        }
        CharacterLotrRecord.refresh(player);
        CharacterSwitchCoordinator.getInstance().saveActiveStateOnLogout(player);
        AccessoryInventorySyncManager.clearPlayer(player.getUniqueID());
        CharacterSyncManager.forget(player.getUniqueID());
        CharacterAppearanceSyncManager.broadcastRemoval(player.getUniqueID());
        com.ninuna.losttales.chat.server.ChatIdentitySelection.forget(player.getUniqueID());
        ChatPresenceService.forget(player.getUniqueID());
        com.ninuna.losttales.chat.server.ChatMemberWatches.forget(
                player.getUniqueID());
        com.ninuna.losttales.compat.discord.LostTalesDiscordBridge.getInstance()
                .forgetPlayer(player.getUniqueID());
        LostTalesChatService.sendAccessToAll(player);
        CharacterSwitchCoordinator.getInstance().clearRuntimeState(player.getUniqueID());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void useCharacterName(PlayerEvent.NameFormat event) {
        if (event == null || !(event.entityPlayer instanceof EntityPlayerMP)) {
            return;
        }
        PlayableIdentityResolver.Resolution identity =
                PlayableIdentityResolver.resolve((EntityPlayerMP) event.entityPlayer);
        RoleplayCharacter character = identity.isAvailable()
                ? identity.getCharacter() : null;
        if (character != null) {
            event.displayname = PlayableIdentity.formatDisplayName(
                    event.displayname, event.username,
                    PlayableIdentity.displayName(character, event.username));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlayerDeath(LivingDeathEvent event) {
        if (event != null && !event.isCanceled()
                && event.entityLiving instanceof EntityPlayerMP) {
            CharacterSwitchCoordinator.getInstance().markDeathPending(
                    (EntityPlayerMP) event.entityLiving);
        }
    }

    @SubscribeEvent
    public void onPlayerChangedDimension(PlayerChangedDimensionEvent event) {
        EntityPlayer player = event == null ? null : event.player;
        if (player instanceof EntityPlayerMP
                && CharacterLifecycleStateTracker.isOwnedDimensionTransition(
                        (EntityPlayerMP) player)) {
            return;
        }
        initializePlayer(player, LifecycleAction.DIMENSION_CHANGE);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        initializePlayer(event == null ? null : event.player,
                LifecycleAction.RESPAWN);
    }

    @SubscribeEvent
    public void onPlayerClone(PlayerEvent.Clone event) {
        if (event != null && event.entityPlayer instanceof EntityPlayerMP) {
            CharacterService.getInstance().ensureRoster(
                    (EntityPlayerMP) event.entityPlayer);
        }
    }

    @SubscribeEvent
    public void onStartTracking(PlayerEvent.StartTracking event) {
        if (event == null || !(event.entityPlayer instanceof EntityPlayerMP)
                || !(event.target instanceof EntityPlayerMP)) {
            return;
        }
        CharacterAppearanceSyncManager.sendPlayer(
                (EntityPlayerMP) event.entityPlayer,
                (EntityPlayerMP) event.target);
    }

    private void initializePlayer(EntityPlayer player, LifecycleAction action) {
        if (!(player instanceof EntityPlayerMP)
                || player.worldObj == null || player.worldObj.isRemote) {
            return;
        }
        EntityPlayerMP serverPlayer = (EntityPlayerMP) player;
        LoreCharacterTransferCoordinator.getInstance()
                .recoverForPlayer(serverPlayer);
        CharacterOperationResult result = CharacterService.getInstance()
                .ensureRoster(serverPlayer);
        if (!result.isSuccessful()) {
            FMLLog.warning("[%s] Could not set up the character roster for player %s: %s",
                    LostTalesMetaData.MOD_ID,
                    player.getUniqueID(),
                    result.getErrorId().getId());
            if (action == LifecycleAction.LOGIN && CharacterJoin.isWaiting(serverPlayer)) {
                CharacterJoin.arriveUnreadable(serverPlayer);
                CharacterSyncManager.sendUnreadable(serverPlayer,
                        CharacterSyncManager.UNSOLICITED_REQUEST_ID);
                CharacterAppearanceSyncManager.sendFullSnapshot(serverPlayer);
                LostTalesChatService.sendAccessToAll(null);
                LostTalesChatService.sendLoginReplay(serverPlayer);
                ChatPresenceService.sendAll(serverPlayer);
                ChatServerStatus.sendTo(serverPlayer);
            }
            AccessoryRecoveryService.recover(serverPlayer);
            AccessoryInventorySyncManager.send(serverPlayer);
            return;
        }
        settle(serverPlayer, action, result, false);
    }

    static boolean retryUnreadable(EntityPlayerMP serverPlayer) {
        LoreCharacterTransferCoordinator.getInstance()
                .recoverForPlayer(serverPlayer);
        CharacterOperationResult result = CharacterService.getInstance()
                .ensureRoster(serverPlayer);
        if (!result.isSuccessful()) {
            return false;
        }
        CharacterJoin.readsAgain(serverPlayer);
        settle(serverPlayer, LifecycleAction.LOGIN, result, true);
        return true;
    }

    private static void settle(EntityPlayerMP serverPlayer, LifecycleAction action,
                               CharacterOperationResult result, boolean chatSent) {
        CharacterErrorId lifecycleResult;
        if (action == LifecycleAction.RESPAWN) {
            lifecycleResult = CharacterSwitchCoordinator.getInstance()
                    .handleRespawn(serverPlayer);
        } else if (action == LifecycleAction.DIMENSION_CHANGE) {
            lifecycleResult = CharacterSwitchCoordinator.getInstance()
                    .handleDimensionChange(serverPlayer);
        } else {
            lifecycleResult = CharacterSwitchCoordinator.getInstance()
                    .recover(serverPlayer);
        }
        if (lifecycleResult != CharacterErrorId.NONE
                && lifecycleResult != CharacterErrorId.SWITCH_DEATH_PENDING) {
            FMLLog.warning("[%s] Character lifecycle recovery for player %s returned %s",
                    LostTalesMetaData.MOD_ID,
                    serverPlayer.getUniqueID(),
                    lifecycleResult.getId());
        }

        if (action == LifecycleAction.LOGIN) {
            CharacterLotrRecord.refresh(serverPlayer);
            CharacterDeletionService.getInstance().purgeExpired(
                    serverPlayer.worldObj, serverPlayer.getUniqueID(),
                    PURGES_AT_LOGIN);
        }

        boolean switchingReady = lifecycleResult == CharacterErrorId.NONE
                || lifecycleResult == CharacterErrorId.SWITCH_DEATH_PENDING;
        boolean journalHeld = CharacterJoin.settleJournalHold(serverPlayer);
        if (switchingReady) {
            CharacterLifecycleStateTracker.markReady(serverPlayer);
        }
        if (action == LifecycleAction.LOGIN && (journalHeld || !switchingReady)) {
            serverPlayer.addChatMessage(new ChatComponentTranslation(journalHeld
                    ? "chat.losttales.character.journal_held"
                    : "chat.losttales.character.switching_unavailable"));
        }
        if (action == LifecycleAction.LOGIN) {
            SavedLifeNotices.tell(serverPlayer);
            CharacterJoin.arrive(serverPlayer, result.getRoster());
        }
        CharacterSyncManager.sendRoster(
                serverPlayer,
                CharacterSyncManager.UNSOLICITED_REQUEST_ID,
                result.getRoster());
        CharacterAppearanceSyncManager.sendFullSnapshot(serverPlayer);
        if (action == LifecycleAction.LOGIN && !chatSent) {
            LostTalesChatService.sendAccessToAll(null);
            LostTalesChatService.sendLoginReplay(serverPlayer);
            ChatPresenceService.sendAll(serverPlayer);
            ChatServerStatus.sendTo(serverPlayer);
        } else if (action != LifecycleAction.LOGIN) {
            LostTalesChatService.sendAccess(serverPlayer);
        }
        CharacterRaceGameplayHandler.apply(serverPlayer);
        if (action == LifecycleAction.LOGIN && result.getRoster() != null) {
            LotrHiredUnitCustody.settle(serverPlayer,
                    PlayableIdentity.fromRoster(result.getRoster()),
                    result.getRoster());
        }
        CharacterAppearanceSyncManager.broadcastPlayer(serverPlayer, result.getRoster());
        AccessoryRecoveryService.recover(serverPlayer);
        AccessoryInventorySyncManager.send(serverPlayer);
        AccessoryEffectService.refresh(serverPlayer);
    }

    private enum LifecycleAction {
        LOGIN,
        RESPAWN,
        DIMENSION_CHANGE
    }
}
