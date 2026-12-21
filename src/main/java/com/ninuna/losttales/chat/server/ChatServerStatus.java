package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.chat.ChatStatusLine;
import com.ninuna.losttales.compat.discord.LostTalesDiscordBridge;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesServerStatusPacket;
import com.ninuna.losttales.util.LostTalesLangFile;
import com.ninuna.losttales.util.LostTalesWords;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;

// Discord allows two topic edits per channel in ten minutes, so the topic only changes when
// something real does.
public final class ChatServerStatus {
    private static final int LOOK_TICKS = 20;
    static final int TOPIC_TICKS_STEP = 5;
    private static boolean told;
    private static int players;
    private static int maxPlayers;
    private static String address = "";
    private static int ticksPerSecond;
    private static List<String> topicParts = Collections.emptyList();
    private static long startedMillis;
    private static int ticks;

    public ChatServerStatus() {}

    @SubscribeEvent
    public void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ++ticks < LOOK_TICKS) {
            return;
        }
        ticks = 0;
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null) {
            return;
        }
        look(ChatPresenceService.countShownOnline(
                        server.getConfigurationManager().playerEntityList),
                server.getMaxPlayers(), LostTalesConfig.serverAddress,
                ticksPerSecond(server.tickTimeArray));
    }

    private static synchronized void look(int playersNow, int maxNow,
                                          String addressNow, int ticksNow) {
        int shown = Math.max(0, Math.min(LostTalesServerStatusPacket.MAX_PLAYERS,
                playersNow));
        int cap = Math.max(0, Math.min(LostTalesServerStatusPacket.MAX_PLAYERS,
                maxNow));
        String named = ChatStatusLine.clean(addressNow);
        int speed = Math.max(0, Math.min(
                LostTalesServerStatusPacket.MAX_TICKS_PER_SECOND, ticksNow));
        if (!told || shown != players || cap != maxPlayers
                || !named.equals(address) || speed != ticksPerSecond) {
            told = true;
            players = shown;
            maxPlayers = cap;
            address = named;
            ticksPerSecond = speed;
            LostTalesNetworkHandler.CHANNEL.sendToAll(packet());
        }
        List<String> topic = topicPartsOf(LostTalesLangFile.ENGLISH_WORDS, shown, cap,
                named, speed);
        if (!topic.equals(topicParts)) {
            topicParts = Collections.unmodifiableList(topic);
            LostTalesDiscordBridge.getInstance().requestStatusRefresh();
        }
    }

    public static synchronized void sendTo(EntityPlayerMP joiner) {
        if (joiner != null && told) {
            LostTalesNetworkHandler.CHANNEL.sendTo(packet(), joiner);
        }
    }

    private static LostTalesServerStatusPacket packet() {
        return new LostTalesServerStatusPacket(players, maxPlayers, address,
                ticksPerSecond, upMillis());
    }

    private static long upMillis() {
        return startedMillis <= 0L ? 0L
                : Math.max(1L, System.currentTimeMillis() - startedMillis);
    }

    public static synchronized List<String> parts(LostTalesWords words) {
        return !told ? Collections.<String>emptyList()
                : partsOf(words, players, maxPlayers, address, ticksPerSecond,
                        upMillis());
    }

    public static synchronized List<String> topicParts(LostTalesWords words) {
        return !told ? Collections.<String>emptyList()
                : topicPartsOf(words, players, maxPlayers, address, ticksPerSecond);
    }

    public static List<String> topicPartsOf(LostTalesWords words, int players,
                                            int maxPlayers, String address,
                                            int ticksPerSecond) {
        return partsOf(words, players, maxPlayers, address,
                topicTicksPerSecond(ticksPerSecond), 0L);
    }

    static int topicTicksPerSecond(int ticksPerSecond) {
        int speed = Math.max(0, Math.min(20, ticksPerSecond));
        return (speed + TOPIC_TICKS_STEP / 2) / TOPIC_TICKS_STEP * TOPIC_TICKS_STEP;
    }

    public static List<String> partsOf(LostTalesWords words, int players,
                                       int maxPlayers, String address,
                                       int ticksPerSecond, long upMillis) {
        List<String> parts = new ArrayList<String>(4);
        parts.add(playersPart(words, players, maxPlayers));
        String shown = ChatStatusLine.clean(address);
        if (shown.length() > 0) {
            parts.add(shown);
        }
        parts.add(speedPart(words, ticksPerSecond));
        if (upMillis > 0L) {
            parts.add(words.format("chat.losttales.server.status.up",
                    uptime(words, upMillis)));
        }
        return parts;
    }

    private static String playersPart(LostTalesWords words, int players, int maxPlayers) {
        int online = Math.max(0, players);
        if (maxPlayers > 0) {
            return words.format("chat.losttales.server.status.players",
                    online, maxPlayers);
        }
        return words.format(online == 1
                ? "chat.losttales.server.status.player"
                : "chat.losttales.server.status.players_uncapped", online);
    }

    public static String speedPart(LostTalesWords words, int ticksPerSecond) {
        return words.format("chat.losttales.server.status.tps",
                Math.max(0, ticksPerSecond));
    }

    public static String uptime(LostTalesWords words, long millis) {
        long[] parts = uptimeParts(millis);
        if (parts[0] > 0) {
            return words.format("chat.losttales.server.status.uptime.days",
                    parts[0], parts[1]);
        }
        if (parts[1] > 0) {
            return words.format("chat.losttales.server.status.uptime.hours",
                    parts[1], parts[2]);
        }
        return parts[2] > 0
                ? words.format("chat.losttales.server.status.uptime.minutes",
                        parts[2])
                : words.format("chat.losttales.server.status.uptime.moment");
    }

    static long[] uptimeParts(long millis) {
        long minutes = Math.max(0L, millis) / 60000L;
        return new long[] {minutes / 1440L, (minutes % 1440L) / 60L,
                minutes % 60L};
    }

    static int ticksPerSecond(long[] tickNanos) {
        if (tickNanos == null || tickNanos.length == 0) {
            return 20;
        }
        long total = 0L;
        int counted = 0;
        for (long nanos : tickNanos) {
            if (nanos > 0L) {
                total += nanos;
                counted++;
            }
        }
        if (counted == 0) {
            return 20;
        }
        double millis = total / (double)counted / 1.0E6D;
        return millis <= 50.0D ? 20 : (int)Math.round(1000.0D / millis);
    }

    public static synchronized void started() {
        startedMillis = System.currentTimeMillis();
    }

    public static synchronized void clear() {
        told = false;
        players = 0;
        maxPlayers = 0;
        address = "";
        ticksPerSecond = 0;
        topicParts = Collections.emptyList();
        startedMillis = 0L;
        ticks = 0;
    }
}
