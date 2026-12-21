package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.server.ChatServerStatus;
import com.ninuna.losttales.network.packet.LostTalesServerStatusPacket;
import com.ninuna.losttales.util.LostTalesWords;
import java.util.ArrayList;
import java.util.List;

public final class ClientServerStatus {
    static final String SEPARATOR = " · ";

    private static boolean known;
    private static int players;
    private static int maxPlayers;
    private static String address = "";
    private static int ticksPerSecond;
    private static long upMillis;
    private static long receivedMillis;

    private ClientServerStatus() {}

    public static synchronized void accept(LostTalesServerStatusPacket packet) {
        if (packet == null || packet.isMalformed()) {
            return;
        }
        known = true;
        players = packet.getPlayers();
        maxPlayers = packet.getMaxPlayers();
        address = packet.getAddress();
        ticksPerSecond = packet.getTicksPerSecond();
        upMillis = packet.getUpMillis();
        receivedMillis = System.currentTimeMillis();
    }

    public static synchronized String address() {
        return address;
    }

    public static synchronized String count() {
        return !known ? "" : maxPlayers > 0 ? players + "/" + maxPlayers
                : String.valueOf(players);
    }

    public static synchronized String speed() {
        return !known ? "" : ChatServerStatus.speedPart(LostTalesWords.LANG,
                ticksPerSecond);
    }

    public static synchronized String uptime() {
        return !known || upMillis <= 0L ? "" : ChatServerStatus.uptime(
                LostTalesWords.LANG, upMillis + Math.max(0L,
                        System.currentTimeMillis() - receivedMillis));
    }

    public static synchronized List<String> parts() {
        if (!known) {
            return new ArrayList<String>(0);
        }
        return ChatServerStatus.partsOf(LostTalesWords.LANG, players,
                maxPlayers, address, ticksPerSecond, upMillis <= 0L ? 0L
                        : upMillis + Math.max(0L,
                                System.currentTimeMillis() - receivedMillis));
    }

    public static String line() {
        StringBuilder line = new StringBuilder();
        for (String part : parts()) {
            if (line.length() > 0) {
                line.append(SEPARATOR);
            }
            line.append(part);
        }
        return line.toString();
    }

    public static synchronized void clear() {
        known = false;
        players = 0;
        maxPlayers = 0;
        address = "";
        ticksPerSecond = 0;
        upMillis = 0L;
        receivedMillis = 0L;
    }
}
