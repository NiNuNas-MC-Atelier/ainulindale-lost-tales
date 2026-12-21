package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.chat.ChatNamedPlayer;
import com.ninuna.losttales.chat.ChatPresence;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraftforge.event.entity.player.PlayerEvent;

public final class ChatArrivals {
    private static final long WAIT_MILLIS = 60000L;
    private static final int MAX_WAITING = 64;
    private static final Map<String, Arrival> WAITING =
            new LinkedHashMap<String, Arrival>();

    @SubscribeEvent
    public void onLoadFromFile(PlayerEvent.LoadFromFile event) {
        if (event == null || event.entityPlayer == null
                || event.entityPlayer.getGameProfile() == null
                || event.entityPlayer.getUniqueID() == null) {
            return;
        }
        note(ChatNamedPlayer.account(event.entityPlayer.getUniqueID(),
                event.entityPlayer.getGameProfile().getName()),
                ChatPresenceRecord.read(event.entityPlayer) == ChatPresence.INVISIBLE);
    }

    static synchronized void note(ChatNamedPlayer player, boolean invisible) {
        if (player == null || !player.isValid()) {
            return;
        }
        String key = player.getAccount().toLowerCase(Locale.ROOT);
        WAITING.remove(key);
        WAITING.put(key, new Arrival(player, invisible, System.currentTimeMillis()));
        Iterator<String> oldest = WAITING.keySet().iterator();
        while (WAITING.size() > MAX_WAITING && oldest.hasNext()) {
            oldest.next();
            oldest.remove();
        }
    }

    static synchronized ChatNamedPlayer take(String account) {
        if (account == null) {
            return null;
        }
        Arrival arrival = WAITING.remove(account.trim().toLowerCase(Locale.ROOT));
        if (arrival == null
                || System.currentTimeMillis() - arrival.notedMillis > WAIT_MILLIS) {
            return null;
        }
        return arrival.player;
    }

    static synchronized boolean arrivesInvisible(String account) {
        if (account == null) {
            return false;
        }
        String key = account.trim().toLowerCase(Locale.ROOT);
        Arrival arrival = WAITING.get(key);
        if (arrival == null || !arrival.invisible
                || System.currentTimeMillis() - arrival.notedMillis > WAIT_MILLIS) {
            return false;
        }
        WAITING.remove(key);
        return true;
    }

    public static synchronized void clear() {
        WAITING.clear();
    }

    private static final class Arrival {
        final ChatNamedPlayer player;
        final boolean invisible;
        final long notedMillis;

        Arrival(ChatNamedPlayer player, boolean invisible, long notedMillis) {
            this.player = player;
            this.invisible = invisible;
            this.notedMillis = notedMillis;
        }
    }
}
