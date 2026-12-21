package com.ninuna.losttales.mapmarker;

import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesMapMarkerSnapshotPacket;
import com.ninuna.losttales.quest.LostTalesQuestManager;
import com.ninuna.losttales.quest.player.LostTalesQuestPlayerData;
import com.ninuna.losttales.util.LostTalesLog;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;

public final class LostTalesMapMarkerSyncManager {
    static final int FLUSH_TICKS = 20;
    static final int BYTES_PER_TICK = 1024 * 1024;

    private static final Set<UUID> PENDING = new LinkedHashSet<UUID>();
    private static final LostTalesMapMarkerSnapshotOutbox OUTBOX =
            new LostTalesMapMarkerSnapshotOutbox();
    private static int ticks;
    private static int sequence;

    public static void sync(EntityPlayerMP player) {
        if (player == null || player.worldObj == null
                || player.worldObj.isRemote) {
            return;
        }
        LostTalesMapMarkerWorldData data =
                LostTalesMapMarkerStorage.get(player.worldObj);
        final LostTalesQuestPlayerData quests =
                LostTalesQuestPlayerData.get(player);
        Discoveries discoveries = new Discoveries() {
            @Override
            public boolean has(String markerId) {
                return quests != null
                        && quests.isMarkerDiscovered(markerId);
            }
        };
        LostTalesMapMarkerVisibilityPolicy.Viewer viewer =
                LostTalesMapMarkerVisibilityPolicy.Viewer.of(player);
        Collection<LostTalesMapMarkerRecord> records = data.getRecords();
        if (quests != null) {
            for (String markerId : ownedNotFound(records, viewer,
                    discoveries)) {
                LostTalesQuestManager.revealMapMarker(player, markerId);
            }
        }
        synchronized (LostTalesMapMarkerSyncManager.class) {
            PENDING.remove(player.getUniqueID());
        }
        List<LostTalesMapMarkerDefinition> visible = select(
                records, viewer, discoveries,
                LostTalesWaystonePlacers.of(player.worldObj));
        try {
            OUTBOX.queue(player.getUniqueID(),
                    LostTalesMapMarkerSnapshotPacket.split(
                            nextSequence(), visible));
        } catch (RuntimeException exception) {
            LostTalesLog.warning("Could not make a snapshot of %s's %d map markers, their map"
                    + " keeps the last one: %s",
                    player.getCommandSenderName(),
                    Integer.valueOf(visible.size()), exception.toString());
        }
        LostTalesWaystoneSettingsService.checkSight(player, data);
    }

    static List<LostTalesMapMarkerDefinition> select(
            Collection<LostTalesMapMarkerRecord> records,
            LostTalesMapMarkerVisibilityPolicy.Viewer viewer,
            Discoveries discovered) {
        return select(records, viewer, discovered, null);
    }

    static List<LostTalesMapMarkerDefinition> select(
            Collection<LostTalesMapMarkerRecord> records,
            LostTalesMapMarkerVisibilityPolicy.Viewer viewer,
            Discoveries discovered,
            LostTalesMapMarkerNamedAfter.Names placers) {
        ArrayList<LostTalesMapMarkerDefinition> visible =
                new ArrayList<LostTalesMapMarkerDefinition>();
        if (records == null || viewer == null) {
            return visible;
        }
        for (LostTalesMapMarkerRecord record : records) {
            if (!LostTalesMapMarkerVisibilityPolicy.canView(record, viewer)) {
                continue;
            }
            if (record.isHiddenUntilDiscovered() && !viewer.isManager()
                    && (discovered == null
                        || !discovered.has(record.getId()))) {
                continue;
            }
            visible.add(record.toDefinition(placers));
        }
        return visible;
    }

    static List<String> ownedNotFound(
            Collection<LostTalesMapMarkerRecord> records,
            LostTalesMapMarkerVisibilityPolicy.Viewer viewer,
            Discoveries discovered) {
        List<String> found = new ArrayList<String>();
        UUID characterId = viewer == null ? null : viewer.characterId();
        if (records == null || characterId == null || discovered == null) {
            return found;
        }
        for (LostTalesMapMarkerRecord record : records) {
            if (characterId.equals(record.getOwnerCharacterId())
                    && record.isDiscoverable()
                    && !discovered.has(record.getId())) {
                found.add(record.getId());
            }
        }
        return found;
    }

    public static void discoveryChanged(EntityPlayer player,
                                        String markerId) {
        if (!(player instanceof EntityPlayerMP) || player.worldObj == null
                || player.worldObj.isRemote || markerId == null) {
            return;
        }
        LostTalesMapMarkerRecord record =
                LostTalesMapMarkerStorage.get(player.worldObj)
                        .getRecord(markerId.trim());
        if (record != null && record.isHiddenUntilDiscovered()) {
            mark((EntityPlayerMP)player);
        }
    }

    interface Discoveries {
        boolean has(String markerId);
    }

    public static void syncAll() {
        for (EntityPlayerMP player : onlinePlayers()) {
            mark(player);
        }
    }

    public static void syncViewersOf(
            LostTalesMapMarkerRecord before, LostTalesMapMarkerRecord after) {
        for (EntityPlayerMP player : onlinePlayers()) {
            LostTalesMapMarkerVisibilityPolicy.Viewer viewer =
                    LostTalesMapMarkerVisibilityPolicy.Viewer.of(player);
            if (LostTalesMapMarkerVisibilityPolicy.canView(before, viewer)
                    || LostTalesMapMarkerVisibilityPolicy.canView(after, viewer)) {
                mark(player);
            }
        }
    }

    public static void placerChanged(World world, UUID characterId) {
        if (world == null || world.isRemote || characterId == null) {
            return;
        }
        List<LostTalesMapMarkerRecord> calledAfter =
                new ArrayList<LostTalesMapMarkerRecord>();
        for (LostTalesMapMarkerRecord record
                : LostTalesMapMarkerStorage.get(world).getRecords()) {
            if (record.isCalledAfter(characterId)) {
                calledAfter.add(record);
            }
        }
        if (calledAfter.isEmpty()) {
            return;
        }
        for (EntityPlayerMP player : onlinePlayers()) {
            LostTalesMapMarkerVisibilityPolicy.Viewer viewer =
                    LostTalesMapMarkerVisibilityPolicy.Viewer.of(player);
            for (LostTalesMapMarkerRecord record : calledAfter) {
                if (LostTalesMapMarkerVisibilityPolicy.canView(record, viewer)) {
                    mark(player);
                    break;
                }
            }
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (++ticks >= FLUSH_TICKS) {
            ticks = 0;
            syncMarked();
        }
        sendWaitingParts();
    }

    private static void syncMarked() {
        List<UUID> due;
        synchronized (LostTalesMapMarkerSyncManager.class) {
            if (PENDING.isEmpty()) {
                return;
            }
            due = new ArrayList<UUID>(PENDING);
            PENDING.clear();
        }
        for (EntityPlayerMP player : onlinePlayers()) {
            if (due.contains(player.getUniqueID())) {
                sync(player);
            }
        }
    }

    private static void sendWaitingParts() {
        if (OUTBOX.isEmpty()) {
            return;
        }
        final Map<UUID, EntityPlayerMP> online =
                new HashMap<UUID, EntityPlayerMP>();
        for (EntityPlayerMP player : onlinePlayers()) {
            online.put(player.getUniqueID(), player);
        }
        OUTBOX.send(BYTES_PER_TICK, new LostTalesMapMarkerSnapshotOutbox.Sender() {
            @Override
            public boolean send(UUID playerId,
                                LostTalesMapMarkerSnapshotPacket part) {
                EntityPlayerMP player = online.get(playerId);
                if (player == null) {
                    return false;
                }
                try {
                    LostTalesNetworkHandler.CHANNEL.sendTo(part, player);
                    return true;
                } catch (RuntimeException exception) {
                    LostTalesLog.warning("Could not send %s part %d of %d of their map markers: %s",
                            player.getCommandSenderName(),
                            Integer.valueOf(part.getIndex() + 1),
                            Integer.valueOf(part.getTotal()),
                            exception.toString());
                    return false;
                }
            }
        });
    }

    private static synchronized int nextSequence() {
        return ++sequence;
    }

    public static synchronized void clear() {
        PENDING.clear();
        OUTBOX.clear();
        ticks = 0;
        sequence = 0;
    }

    private static synchronized void mark(EntityPlayerMP player) {
        if (player != null && player.getUniqueID() != null) {
            PENDING.add(player.getUniqueID());
        }
    }

    private static List<EntityPlayerMP> onlinePlayers() {
        List<EntityPlayerMP> players = new ArrayList<EntityPlayerMP>();
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null) {
            return players;
        }
        Collection<?> online = server.getConfigurationManager().playerEntityList;
        if (online == null) {
            return players;
        }
        for (Object value : online) {
            if (value instanceof EntityPlayerMP) {
                players.add((EntityPlayerMP) value);
            }
        }
        return players;
    }
}
