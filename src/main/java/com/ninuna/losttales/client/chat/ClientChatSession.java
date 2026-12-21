package com.ninuna.losttales.client.chat;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

public final class ClientChatSession {
    private static String serverKey = "";

    private ClientChatSession() {}

    public static boolean resume(Minecraft minecraft) {
        return resume(keyOf(minecraft));
    }

    static synchronized boolean resume(String key) {
        String named = key == null ? "" : key;
        boolean same = named.length() > 0 && named.equals(serverKey);
        serverKey = named;
        return same;
    }

    public static synchronized String currentKey() {
        return serverKey;
    }

    private static String keyOf(Minecraft minecraft) {
        if (minecraft == null) {
            return "";
        }
        ServerData server = minecraft.func_147104_D();
        if (server != null && server.serverIP != null
                && server.serverIP.trim().length() > 0) {
            return "server:" + server.serverIP.trim()
                    .toLowerCase(Locale.ROOT);
        }
        if (minecraft.isSingleplayer()
                && minecraft.getIntegratedServer() != null) {
            String folder = minecraft.getIntegratedServer().getFolderName();
            if (folder != null && folder.trim().length() > 0) {
                return "world:" + folder.trim();
            }
        }
        return "";
    }
}
