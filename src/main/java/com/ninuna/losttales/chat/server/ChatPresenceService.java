package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.character.server.CharacterActiveResolver;
import com.ninuna.losttales.chat.ChatPresence;
import com.ninuna.losttales.chat.ChatPresenceIdentity;
import com.ninuna.losttales.chat.ChatStatusLine;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesChatPresenceSyncPacket;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;

public final class ChatPresenceService {
    private static final int REFRESH_TICKS = 20;
    private static final Map<UUID, Map<ChatPresenceIdentity, ChatPresence>> CHOSEN =
            new HashMap<UUID, Map<ChatPresenceIdentity, ChatPresence>>();
    private static final Set<UUID> IDLE = new HashSet<UUID>();
    private static final Map<UUID, Map<ChatPresenceIdentity, ChatPresence>> SHOWN =
            new LinkedHashMap<UUID, Map<ChatPresenceIdentity, ChatPresence>>();
    private static final Map<UUID, Map<ChatPresenceIdentity, String>> LINES =
            new HashMap<UUID, Map<ChatPresenceIdentity, String>>();
    private static final Map<UUID, Map<ChatPresenceIdentity, String>> SHOWN_LINES =
            new HashMap<UUID, Map<ChatPresenceIdentity, String>>();
    private static int ticks;

    public ChatPresenceService() {}

    public static synchronized void state(EntityPlayerMP player,
                                          Map<ChatPresenceIdentity, ChatPresence> choices,
                                          Map<ChatPresenceIdentity, String> lines,
                                          boolean idle) {
        if (player == null) {
            return;
        }
        UUID account = player.getUniqueID();
        CHOSEN.put(account, choices == null
                ? new HashMap<ChatPresenceIdentity, ChatPresence>()
                : new HashMap<ChatPresenceIdentity, ChatPresence>(choices));
        Map<ChatPresenceIdentity, String> statedLines = cleaned(lines);
        boolean muted = LostTalesChatService.isMuted(player);
        Map<ChatPresenceIdentity, String> keptLines = frozen(muted,
                LINES.get(account), statedLines);
        if (keptLines != statedLines && !keptLines.equals(statedLines)) {
            LostTalesChatService.refuseIfMuted(player);
        }
        LINES.put(account, keptLines);
        if (idle) {
            IDLE.add(account);
        } else {
            IDLE.remove(account);
        }
        refresh(player);
    }

    public static synchronized void refresh(EntityPlayerMP player) {
        if (player == null) {
            return;
        }
        UUID account = player.getUniqueID();
        Map<ChatPresenceIdentity, ChatPresence> chosen = CHOSEN.get(account);
        if (chosen == null) {
            return;
        }
        ChatPresenceRecord.remember(player, playedChoice(chosen, playedIdentity(player)));
        Map<ChatPresenceIdentity, ChatPresence> shown = shown(chosen,
                IDLE.contains(account), inUse(player));
        Map<ChatPresenceIdentity, String> lines = shownLines(shown,
                LINES.get(account));
        if (!shown.equals(SHOWN.get(account))
                || !lines.equals(SHOWN_LINES.get(account))) {
            SHOWN.put(account, shown);
            SHOWN_LINES.put(account, lines);
            LostTalesNetworkHandler.CHANNEL.sendToAll(
                    new LostTalesChatPresenceSyncPacket(
                            Collections.singletonMap(account, shown),
                            Collections.singletonMap(account, lines)));
            ChatMemberWatches.markChanged();
        }
    }

    static <V> Map<ChatPresenceIdentity, V> frozen(boolean muted,
                                                   Map<ChatPresenceIdentity, V> held,
                                                   Map<ChatPresenceIdentity, V> stated) {
        return muted && held != null ? held : stated;
    }

    static Map<ChatPresenceIdentity, String> cleaned(
            Map<ChatPresenceIdentity, String> lines) {
        Map<ChatPresenceIdentity, String> kept =
                new HashMap<ChatPresenceIdentity, String>();
        if (lines != null) {
            for (Map.Entry<ChatPresenceIdentity, String> entry
                    : lines.entrySet()) {
                String line = ChatStatusLine.clean(entry.getValue());
                if (entry.getKey() != null && line.length() > 0) {
                    kept.put(entry.getKey(), line);
                }
            }
        }
        return kept;
    }

    static Map<ChatPresenceIdentity, String> shownLines(
            Map<ChatPresenceIdentity, ChatPresence> shown,
            Map<ChatPresenceIdentity, String> lines) {
        Map<ChatPresenceIdentity, String> told =
                new LinkedHashMap<ChatPresenceIdentity, String>();
        if (lines != null) {
            for (ChatPresenceIdentity identity : shown.keySet()) {
                String line = lines.get(identity);
                if (line != null) {
                    told.put(identity, line);
                }
            }
        }
        return told;
    }

    static Map<ChatPresenceIdentity, ChatPresence> shown(
            Map<ChatPresenceIdentity, ChatPresence> chosen, boolean idle,
            Collection<ChatPresenceIdentity> inUse) {
        Map<ChatPresenceIdentity, ChatPresence> shown =
                new LinkedHashMap<ChatPresenceIdentity, ChatPresence>();
        for (ChatPresenceIdentity identity : inUse) {
            ChatPresence choice = chosen == null ? null : chosen.get(identity);
            ChatPresence seen = choice == null ? ChatPresence.ONLINE
                    : choice.shownToOthers();
            if (seen == ChatPresence.OFFLINE) {
                continue;
            }
            shown.put(identity, idle && seen == ChatPresence.ONLINE
                    ? ChatPresence.AWAY : seen);
        }
        return shown;
    }

    private static Set<ChatPresenceIdentity> inUse(EntityPlayerMP player) {
        Set<ChatPresenceIdentity> identities =
                new LinkedHashSet<ChatPresenceIdentity>();
        identities.add(ChatPresenceIdentity.ACCOUNT);
        RoleplayCharacter played = CharacterActiveResolver.get(player);
        if (played != null) {
            identities.add(ChatPresenceIdentity.character(
                    played.getCharacterId()));
        }
        for (RoleplayCharacter read : ChatIdentitySelection.alsoRead(player)) {
            identities.add(ChatPresenceIdentity.character(
                    read.getCharacterId()));
        }
        return identities;
    }

    public static synchronized boolean isShown(UUID account,
                                               ChatPresenceIdentity identity) {
        Map<ChatPresenceIdentity, ChatPresence> shown = SHOWN.get(account);
        return shown != null && shown.containsKey(identity);
    }

    public static synchronized boolean showsOnline(EntityPlayerMP player) {
        if (player == null || player.getUniqueID() == null) {
            return false;
        }
        return isShown(player.getUniqueID(), playedIdentity(player));
    }

    public static synchronized boolean playsInvisible(EntityPlayerMP player) {
        if (player == null || player.getUniqueID() == null) {
            return false;
        }
        Map<ChatPresenceIdentity, ChatPresence> chosen = CHOSEN.get(player.getUniqueID());
        ChatPresence presence = chosen != null
                ? playedChoice(chosen, playedIdentity(player))
                : ChatPresenceRecord.read(player);
        return presence == ChatPresence.INVISIBLE;
    }

    private static ChatPresenceIdentity playedIdentity(EntityPlayerMP player) {
        RoleplayCharacter played = CharacterActiveResolver.get(player);
        return played == null ? ChatPresenceIdentity.ACCOUNT
                : ChatPresenceIdentity.character(played.getCharacterId());
    }

    static ChatPresence playedChoice(Map<ChatPresenceIdentity, ChatPresence> chosen,
                                     ChatPresenceIdentity played) {
        ChatPresence presence = chosen == null ? null : chosen.get(played);
        return presence == null ? ChatPresence.ONLINE : presence;
    }

    public static synchronized int countShownOnline(Iterable<?> players) {
        int count = 0;
        if (players != null) {
            for (Object player : players) {
                if (player instanceof EntityPlayerMP && showsOnline((EntityPlayerMP) player)) {
                    count++;
                }
            }
        }
        return count;
    }

    public static synchronized void forget(UUID account) {
        if (account == null) {
            return;
        }
        CHOSEN.remove(account);
        IDLE.remove(account);
        LINES.remove(account);
        SHOWN_LINES.remove(account);
        if (SHOWN.remove(account) != null) {
            LostTalesNetworkHandler.CHANNEL.sendToAll(
                    new LostTalesChatPresenceSyncPacket(Collections.singletonMap(
                            account,
                            Collections.<ChatPresenceIdentity, ChatPresence>emptyMap()),
                            null));
        }
    }

    public static synchronized void sendAll(EntityPlayerMP joiner) {
        if (joiner == null || SHOWN.isEmpty()) {
            return;
        }
        Map<UUID, Map<ChatPresenceIdentity, ChatPresence>> batch =
                new LinkedHashMap<UUID, Map<ChatPresenceIdentity, ChatPresence>>();
        for (Map.Entry<UUID, Map<ChatPresenceIdentity, ChatPresence>> entry
                : SHOWN.entrySet()) {
            batch.put(entry.getKey(), entry.getValue());
            if (batch.size() == LostTalesChatPresenceSyncPacket.MAX_ACCOUNTS) {
                LostTalesNetworkHandler.CHANNEL.sendTo(
                        new LostTalesChatPresenceSyncPacket(batch, SHOWN_LINES),
                        joiner);
                batch = new LinkedHashMap<UUID, Map<ChatPresenceIdentity, ChatPresence>>();
            }
        }
        if (!batch.isEmpty()) {
            LostTalesNetworkHandler.CHANNEL.sendTo(
                    new LostTalesChatPresenceSyncPacket(batch, SHOWN_LINES),
                    joiner);
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ++ticks < REFRESH_TICKS) {
            return;
        }
        ticks = 0;
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null) {
            return;
        }
        for (Object value : server.getConfigurationManager().playerEntityList) {
            if (value instanceof EntityPlayerMP) {
                refresh((EntityPlayerMP)value);
            }
        }
    }

    public static synchronized void clear() {
        CHOSEN.clear();
        IDLE.clear();
        SHOWN.clear();
        LINES.clear();
        SHOWN_LINES.clear();
        ticks = 0;
    }
}
