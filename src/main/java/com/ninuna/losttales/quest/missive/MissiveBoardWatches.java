package com.ninuna.losttales.quest.missive;

import com.ninuna.losttales.block.tileentity.LostTalesTileEntityMissiveBoard;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesMissiveBoardStatePacket;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;

public final class MissiveBoardWatches {
    static final int SWEEP_TICKS = 5;
    static final int MAX_WATCHES = 512;

    private static final Map<UUID, Watch> WATCHES =
            new LinkedHashMap<UUID, Watch>();
    private static boolean changed;
    private static int ticks;

    static final class Watch {
        final int dimensionId;
        final int x;
        final int y;
        final int z;
        long fingerprint;

        Watch(int dimensionId, int x, int y, int z, long fingerprint) {
            this.dimensionId = dimensionId;
            this.x = x;
            this.y = y;
            this.z = z;
            this.fingerprint = fingerprint;
        }
    }

    public static synchronized void watch(UUID player, int dimensionId,
                                          int x, int y, int z,
                                          long fingerprint) {
        if (player == null) {
            return;
        }
        WATCHES.remove(player);
        WATCHES.put(player, new Watch(dimensionId, x, y, z, fingerprint));
        Iterator<UUID> oldest = WATCHES.keySet().iterator();
        while (WATCHES.size() > MAX_WATCHES && oldest.hasNext()) {
            oldest.next();
            oldest.remove();
        }
    }

    public static synchronized void markChanged() {
        changed = true;
    }

    public static synchronized void forget(UUID player) {
        if (player != null) {
            WATCHES.remove(player);
        }
    }

    public static synchronized void clear() {
        WATCHES.clear();
        changed = false;
        ticks = 0;
    }

    @SubscribeEvent
    public void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Map<UUID, Watch> due;
        synchronized (MissiveBoardWatches.class) {
            if (ticks < SWEEP_TICKS) {
                ticks++;
            }
            if (!changed || ticks < SWEEP_TICKS || WATCHES.isEmpty()) {
                return;
            }
            changed = false;
            ticks = 0;
            due = new HashMap<UUID, Watch>(WATCHES);
        }
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null) {
            return;
        }
        List<UUID> ended = new ArrayList<UUID>();
        Map<UUID, EntityPlayerMP> online = new HashMap<UUID, EntityPlayerMP>();
        for (Object value : server.getConfigurationManager().playerEntityList) {
            if (value instanceof EntityPlayerMP) {
                EntityPlayerMP player = (EntityPlayerMP)value;
                online.put(player.getUniqueID(), player);
            }
        }
        for (Map.Entry<UUID, Watch> entry : due.entrySet()) {
            EntityPlayerMP player = online.get(entry.getKey());
            Watch watch = entry.getValue();
            LostTalesTileEntityMissiveBoard board = boardFor(player, watch);
            if (board == null) {
                ended.add(entry.getKey());
                continue;
            }
            LostTalesMissiveBoardStatePacket state = MissiveBoardService.stateOf(
                    board, MissiveBoardStateReason.CHANGED);
            if (state.getFingerprint() == watch.fingerprint) {
                continue;
            }
            synchronized (MissiveBoardWatches.class) {
                watch.fingerprint = state.getFingerprint();
            }
            LostTalesNetworkHandler.CHANNEL.sendTo(state, player);
        }
        synchronized (MissiveBoardWatches.class) {
            for (UUID player : ended) {
                if (WATCHES.get(player) == due.get(player)) {
                    WATCHES.remove(player);
                }
            }
        }
    }

    private static LostTalesTileEntityMissiveBoard boardFor(
            EntityPlayerMP player, Watch watch) {
        if (player == null || player.worldObj == null
                || player.worldObj.provider == null
                || player.worldObj.provider.dimensionId != watch.dimensionId
                || !LostTalesTileEntityMissiveBoard.isWithinReach(player,
                        watch.x, watch.y, watch.z)) {
            return null;
        }
        TileEntity tile = player.worldObj.getTileEntity(watch.x, watch.y,
                watch.z);
        if (!(tile instanceof LostTalesTileEntityMissiveBoard)) {
            return null;
        }
        LostTalesTileEntityMissiveBoard board =
                (LostTalesTileEntityMissiveBoard)tile;
        return board.isUseableByPlayer(player) ? board : null;
    }
}
