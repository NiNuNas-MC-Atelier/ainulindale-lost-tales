package com.ninuna.losttales.quest;

import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesServerQuestSyncPacket;
import com.ninuna.losttales.quest.player.LostTalesQuestPlayerData;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;

public final class ServerQuestSync {
    private static final Map<UUID, Set<String>> SENT = new HashMap<UUID, Set<String>>();

    private ServerQuestSync() {}

    public static void reveal(EntityPlayerMP player, Collection<String> questIds) {
        if (player == null || questIds == null || questIds.isEmpty()) {
            return;
        }
        List<LostTalesQuestDefinition> quests;
        synchronized (ServerQuestSync.class) {
            Set<String> sent = sentTo(player.getUniqueID());
            List<String> fresh = ServerQuestVisibility.newlyVisible(sent,
                    questIds, LostTalesQuestRegistry.serverQuestIds());
            if (fresh.isEmpty()) {
                return;
            }
            quests = definitions(fresh);
            sent.addAll(fresh);
        }
        send(player, LostTalesServerQuestSyncPacket.packetsFor(quests, false));
    }

    public static void revealLog(EntityPlayerMP player,
                                 LostTalesQuestPlayerData data) {
        if (data != null) {
            reveal(player, data.getQuestIdsInLog());
        }
    }

    public static void resendAfterReload(MinecraftServer server) {
        if (server == null || server.getConfigurationManager() == null) {
            return;
        }
        Set<String> serverQuests = LostTalesQuestRegistry.serverQuestIds();
        for (Object each : server.getConfigurationManager().playerEntityList) {
            if (!(each instanceof EntityPlayerMP)) {
                continue;
            }
            EntityPlayerMP player = (EntityPlayerMP)each;
            LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
            List<LostTalesQuestDefinition> quests;
            synchronized (ServerQuestSync.class) {
                Set<String> holds = ServerQuestVisibility.afterReload(
                        sentTo(player.getUniqueID()),
                        data == null ? Collections.<String>emptySet()
                                : data.getQuestIdsInLog(),
                        serverQuests);
                SENT.put(player.getUniqueID(), holds);
                quests = definitions(holds);
            }
            send(player, LostTalesServerQuestSyncPacket.packetsFor(quests, true));
        }
    }

    public static synchronized void forget(UUID playerId) {
        SENT.remove(playerId);
    }

    public static synchronized void clear() {
        SENT.clear();
    }

    private static Set<String> sentTo(UUID playerId) {
        Set<String> sent = SENT.get(playerId);
        if (sent == null) {
            sent = new LinkedHashSet<String>();
            SENT.put(playerId, sent);
        }
        return sent;
    }

    private static List<LostTalesQuestDefinition> definitions(
            Collection<String> questIds) {
        List<LostTalesQuestDefinition> quests =
                new ArrayList<LostTalesQuestDefinition>();
        for (String questId : questIds) {
            LostTalesQuestDefinition quest =
                    LostTalesQuestRegistry.getServerQuest(questId);
            if (quest != null) {
                quests.add(quest);
            }
        }
        return quests;
    }

    private static void send(EntityPlayerMP player,
                             List<LostTalesServerQuestSyncPacket> packets) {
        for (LostTalesServerQuestSyncPacket packet : packets) {
            LostTalesNetworkHandler.CHANNEL.sendTo(packet, player);
        }
    }
}
