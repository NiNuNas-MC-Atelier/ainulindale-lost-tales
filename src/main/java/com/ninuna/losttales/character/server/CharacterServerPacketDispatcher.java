package com.ninuna.losttales.character.server;

import com.ninuna.losttales.character.sync.CharacterOperationType;
import com.ninuna.losttales.character.switching.CharacterLifecycleStateTracker;
import com.ninuna.losttales.character.validation.CharacterErrorId;
import com.ninuna.losttales.network.server.LostTalesRequestRateLimiter;
import com.ninuna.losttales.network.server.LostTalesServerPacketDispatcher;
import com.ninuna.losttales.network.server.LostTalesServerTaskQueue;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import net.minecraft.entity.player.EntityPlayerMP;

// Refused requests still get an answer, or the character screen waits forever. A request is refused
// if the player switched, died or changed dimension before the server got to it.
public final class CharacterServerPacketDispatcher {

    private static final long RATE_LIMIT_REPLY_INTERVAL_MILLIS = 1000L;
    private static final LostTalesRequestRateLimiter.RequestType REQUESTS =
            LostTalesRequestRateLimiter.RequestType.CHARACTER_REQUEST;
    private static final LostTalesRequestRateLimiter.RequestType LORE_TRANSFERS =
            LostTalesRequestRateLimiter.RequestType.LORE_TRANSFER;

    private CharacterServerPacketDispatcher() {}

    private static boolean isLoreTransfer(CharacterOperationType operationType) {
        return operationType == CharacterOperationType.LORE_CLAIM
                || operationType == CharacterOperationType.LORE_RELEASE;
    }

    private static boolean readsInUnreadySession(EntityPlayerMP player,
                                                 long epoch,
                                                 CharacterOperationType operationType) {
        return operationType == CharacterOperationType.REQUEST_ROSTER
                && CharacterLifecycleStateTracker.isRequestInSession(player, epoch);
    }

    private static CharacterErrorId sessionRefusal(EntityPlayerMP player,
                                                   CharacterOperationType operationType) {
        if (CharacterJoin.isHeldForJournal(player)) {
            return CharacterErrorId.SWITCH_JOURNAL_HELD;
        }
        return operationType == CharacterOperationType.SELECT
                ? CharacterErrorId.SWITCH_SESSION_CHANGED
                : CharacterErrorId.INVALID_PLAYER;
    }

    public static EntityPlayerMP getPlayer(MessageContext context) {
        return LostTalesServerPacketDispatcher.getPlayer(context);
    }

    public static void submit(EntityPlayerMP player,
                              int requestId,
                              CharacterOperationType operationType,
                              boolean malformed,
                              String packetName,
                              LostTalesServerTaskQueue.PlayerTask task) {
        if (player == null || operationType == null || task == null) {
            return;
        }
        LostTalesRequestRateLimiter.RequestType spent =
                !LostTalesRequestRateLimiter.allow(player, REQUESTS) ? REQUESTS
                : isLoreTransfer(operationType)
                        && !LostTalesRequestRateLimiter.allow(player, LORE_TRANSFERS)
                        ? LORE_TRANSFERS : null;
        if (spent != null) {
            LostTalesRequestRateLimiter.logRateLimited(player, spent, packetName);
            if (LostTalesRequestRateLimiter.allowReply(player, spent,
                    RATE_LIMIT_REPLY_INTERVAL_MILLIS)) {
                CharacterSyncManager.sendFailure(
                        player, requestId, operationType,
                        CharacterErrorId.RATE_LIMITED);
            }
            return;
        }
        if (malformed) {
            LostTalesRequestRateLimiter.logMalformed(player, packetName);
            CharacterSyncManager.sendFailure(
                    player, requestId, operationType,
                    CharacterErrorId.MALFORMED_REQUEST);
            return;
        }
        final long requestEpoch = CharacterLifecycleStateTracker.captureRequestEpoch(player);
        if (requestEpoch <= 0L) {
            CharacterSyncManager.sendFailure(
                    player, requestId, operationType,
                    CharacterErrorId.INVALID_PLAYER);
            return;
        }
        final LostTalesServerTaskQueue.PlayerTask guardedTask = task;
        final int guardedRequestId = requestId;
        final CharacterOperationType guardedOperationType = operationType;
        if (!LostTalesServerTaskQueue.enqueue(player.getUniqueID(), packetName,
                new LostTalesServerTaskQueue.PlayerTask() {
                    @Override
                    public void run(EntityPlayerMP livePlayer) {
                        if (!CharacterLifecycleStateTracker.isRequestEpochCurrent(
                                livePlayer, requestEpoch)
                                && !readsInUnreadySession(livePlayer,
                                        requestEpoch, guardedOperationType)) {
                            CharacterSyncManager.sendFailure(
                                    livePlayer,
                                    guardedRequestId,
                                    guardedOperationType,
                                    sessionRefusal(livePlayer, guardedOperationType));
                            return;
                        }
                        guardedTask.run(livePlayer);
                    }
                })) {
            LostTalesRequestRateLimiter.logQueueFull(player, packetName);
            CharacterSyncManager.sendFailure(
                    player, requestId, operationType,
                    CharacterErrorId.INTERNAL_ERROR);
        }
    }
}
