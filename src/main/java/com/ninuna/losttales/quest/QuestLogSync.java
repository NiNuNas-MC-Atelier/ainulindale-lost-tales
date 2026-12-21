package com.ninuna.losttales.quest;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.PacketDigest;
import com.ninuna.losttales.network.packet.LostTalesQuestProgressPacket;
import com.ninuna.losttales.network.packet.LostTalesQuestSyncPacket;
import com.ninuna.losttales.quest.progress.LostTalesQuestProgress;
import cpw.mods.fml.common.FMLLog;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;

// Sends the whole log when anything but counts changed, only the changed counts when nothing else
// did, and nothing otherwise. A log a switch put in place is sent whole, marked as a replacement.
public final class QuestLogSync {
    private static final Map<UUID, Sent> SENT = new HashMap<UUID, Sent>();
    private static final Set<UUID> WARNED = new HashSet<UUID>();
    private static final Set<UUID> REPLACING = new HashSet<UUID>();

    private QuestLogSync() {}

    static final class Sent {
        final byte[] shape;
        final Map<String, Map<String, Integer>> counts;

        Sent(byte[] shape, Map<String, Map<String, Integer>> counts) {
            this.shape = shape;
            this.counts = counts;
        }
    }

    static final class Step {
        final LostTalesQuestSyncPacket whole;
        final LostTalesQuestProgressPacket counts;
        final Sent sent;

        Step(LostTalesQuestSyncPacket whole, LostTalesQuestProgressPacket counts,
             Sent sent) {
            this.whole = whole;
            this.counts = counts;
            this.sent = sent;
        }
    }

    public static void send(EntityPlayerMP player, LostTalesQuestSyncPacket log,
                            boolean replaces) {
        if (player == null || player.getUniqueID() == null || log == null) {
            return;
        }
        UUID account = player.getUniqueID();
        boolean replacing = replaces || REPLACING.contains(account);
        Step step;
        try {
            step = step(SENT.get(account), log, replacing);
        } catch (IllegalStateException unsendable) {
            if (replacing) {
                REPLACING.add(account);
            }
            if (WARNED.add(account)) {
                FMLLog.warning("[%s] Could not send the quest log of player %s (%s). Their"
                        + " client keeps the log it has.",
                        LostTalesMetaData.MOD_ID, account, unsendable.getMessage());
            }
            return;
        }
        if (step.whole != null) {
            LostTalesNetworkHandler.CHANNEL.sendTo(step.whole, player);
        } else if (step.counts != null) {
            LostTalesNetworkHandler.CHANNEL.sendTo(step.counts, player);
        }
        REPLACING.remove(account);
        SENT.put(account, step.sent);
    }

    static Step step(Sent previous, LostTalesQuestSyncPacket log, boolean replaces) {
        Sent sent = new Sent(PacketDigest.of(log.withoutObjectiveCounts()), countsOf(log));
        if (replaces) {
            LostTalesQuestSyncPacket whole = log.replacing();
            fits(whole);
            return new Step(whole, null, sent);
        }
        if (previous == null || !Arrays.equals(previous.shape, sent.shape)) {
            fits(log);
            return new Step(log, null, sent);
        }
        List<LostTalesQuestProgress> moved = new ArrayList<LostTalesQuestProgress>();
        for (LostTalesQuestProgress progress : log.getActiveQuests()) {
            if (!progress.getObjectiveProgress().equals(
                    previous.counts.get(progress.getQuestId()))) {
                moved.add(progress);
            }
        }
        return new Step(null, moved.isEmpty() ? null
                : new LostTalesQuestProgressPacket(moved), sent);
    }

    public static void forget(UUID account) {
        if (account != null) {
            SENT.remove(account);
            WARNED.remove(account);
            REPLACING.remove(account);
        }
    }

    public static void clear() {
        SENT.clear();
        WARNED.clear();
        REPLACING.clear();
    }

    private static Map<String, Map<String, Integer>> countsOf(
            LostTalesQuestSyncPacket log) {
        Map<String, Map<String, Integer>> counts =
                new HashMap<String, Map<String, Integer>>();
        for (LostTalesQuestProgress progress : log.getActiveQuests()) {
            counts.put(progress.getQuestId(), new LinkedHashMap<String, Integer>(
                    progress.getObjectiveProgress()));
        }
        return counts;
    }

    private static void fits(LostTalesQuestSyncPacket log) {
        ByteBuf buffer = Unpooled.buffer();
        try {
            log.toBytes(buffer);
        } finally {
            buffer.release();
        }
    }
}
