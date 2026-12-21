package com.ninuna.losttales.network.server;

import com.ninuna.losttales.util.LostTalesLog;
import net.minecraft.entity.player.EntityPlayerMP;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class LostTalesRequestRateLimiter {

    private static final long LOG_INTERVAL_MILLIS = 10000L;
    private static final ConcurrentMap<RequestKey, RequestWindow> WINDOWS =
            new ConcurrentHashMap<RequestKey, RequestWindow>();

    private LostTalesRequestRateLimiter() {}

    public enum RequestType {
        QUICK_LOOT_SNAPSHOT(30, 5000L),
        QUICK_LOOT_MUTATION(20, 5000L),
        QUEST_ACTION(30, 5000L),
        MISSIVE_ACCEPT(10, 5000L),
        MISSIVE_BOARD(12, 5000L),
        FELLOWSHIP_SNAPSHOT(20, 5000L),
        FELLOWSHIP_MUTATION(12, 5000L),
        THIRD_PERSON_ENTITY_ACTION(120, 5000L),
        THIRD_PERSON_BLOCK_ACTION(120, 5000L),
        // Aim is synced every two client ticks while active.
        THIRD_PERSON_AIM(70, 5000L),
        WAYSTONE_SETTINGS(20, 5000L),
        WAYSTONE_TRAVEL(6, 5000L),
        CHAT_MESSAGE(20, 5000L),
        CHAT_COMMAND_CONTEXT(20, 5000L),
        CHAT_TYPING(8, 5000L),
        CHAT_REVISION(10, 5000L),
        CHAT_REACTION(20, 5000L),
        CHAT_REPORT(3, 5000L),
        CHAT_HISTORY(6, 5000L),
        CHAT_IDENTITY(6, 5000L),
        CHAT_PRESENCE(6, 5000L),
        CHAT_MEMBERS(20, 5000L),
        SERVER_CONFIG(6, 5000L),
        CHARACTER_REQUEST(40, 5000L),
        LORE_TRANSFER(4, 60000L),
        CHARACTER_PROFILE(12, 5000L),
        CHARACTER_GEAR(12, 5000L),
        PROGRESSION_REQUEST(10, 5000L);

        private final int maximumRequests;
        private final long windowMillis;

        RequestType(int maximumRequests, long windowMillis) {
            this.maximumRequests = maximumRequests;
            this.windowMillis = windowMillis;
        }
    }

    public static boolean allow(EntityPlayerMP player, RequestType requestType) {
        if (player == null || player.getUniqueID() == null || requestType == null) {
            return false;
        }
        return allow(player.getUniqueID(), requestType, monotonicMillis());
    }

    public static boolean allowSender(UUID senderId, RequestType requestType) {
        if (senderId == null || requestType == null) {
            return false;
        }
        return allow(senderId, requestType, monotonicMillis());
    }

    static boolean allow(UUID ownerId, RequestType requestType, long now) {
        RequestWindow window = getWindow(ownerId, requestType, now);
        synchronized (window) {
            if (now - window.startedAt >= requestType.windowMillis
                    || now < window.startedAt) {
                window.startedAt = now;
                window.requestCount = 0;
            }
            window.requestCount++;
            return window.requestCount <= requestType.maximumRequests;
        }
    }

    static long monotonicMillis() {
        return System.nanoTime() / 1000000L;
    }

    public static void logMalformed(EntityPlayerMP player, String packetName) {
        logThrottled(player, null, "Rejected malformed " + safePacketName(packetName));
    }

    public static void logRateLimited(EntityPlayerMP player, RequestType requestType, String packetName) {
        logThrottled(player, requestType,
                "Rate-limited " + safePacketName(packetName) + " requests");
    }

    public static void logSenderRateLimited(UUID senderId, RequestType requestType,
                                            String what) {
        if (senderId == null) {
            return;
        }
        logThrottled(senderId, requestType, "Rate-limited " + safePacketName(what)
                + " requests", "sender");
    }

    public static void logQueueFull(EntityPlayerMP player, String packetName) {
        logThrottled(player, null,
                "Rejected " + safePacketName(packetName) + " because the request queue is full"
                        + " (the player's share is used up, or the server is stopping)");
    }

    public static void clearPlayer(UUID ownerId) {
        if (ownerId == null) {
            return;
        }
        for (RequestType requestType : RequestType.values()) {
            WINDOWS.remove(new RequestKey(ownerId, requestType));
        }
        WINDOWS.remove(new RequestKey(ownerId, null));
    }

    public static void clear() {
        WINDOWS.clear();
    }

    // A flood of requests would otherwise be a flood of replies.
    public static boolean allowReply(EntityPlayerMP player,
                                     RequestType requestType,
                                     long intervalMillis) {
        if (player == null || player.getUniqueID() == null) {
            return false;
        }
        return allowReply(player.getUniqueID(), requestType, intervalMillis,
                monotonicMillis());
    }

    static boolean allowReply(UUID ownerId, RequestType requestType,
                              long intervalMillis, long now) {
        RequestWindow window = getWindow(ownerId, requestType, now);
        synchronized (window) {
            if (window.replied && now >= window.lastReplyAt
                    && now - window.lastReplyAt < intervalMillis) {
                return false;
            }
            window.replied = true;
            window.lastReplyAt = now;
            return true;
        }
    }

    private static void logThrottled(EntityPlayerMP player, RequestType requestType, String message) {
        if (player == null || player.getUniqueID() == null) {
            return;
        }
        logThrottled(player.getUniqueID(), requestType, message, "player");
    }

    private static void logThrottled(UUID ownerId, RequestType requestType,
                                     String message, String who) {
        long now = monotonicMillis();
        RequestWindow window = getWindow(ownerId, requestType, now);
        synchronized (window) {
            if (window.logged && now >= window.lastLogAt
                    && now - window.lastLogAt < LOG_INTERVAL_MILLIS) {
                return;
            }
            window.logged = true;
            window.lastLogAt = now;
        }
        LostTalesLog.warning("%s from %s %s", message, who, ownerId);
    }

    private static RequestWindow getWindow(UUID ownerId, RequestType requestType, long now) {
        RequestKey key = new RequestKey(ownerId, requestType);
        RequestWindow window = WINDOWS.get(key);
        if (window == null) {
            RequestWindow created = new RequestWindow(now);
            RequestWindow previous = WINDOWS.putIfAbsent(key, created);
            window = previous == null ? created : previous;
        }
        return window;
    }

    private static String safePacketName(String packetName) {
        return packetName == null || packetName.length() == 0 ? "packet" : packetName;
    }

    private static final class RequestKey {
        private final UUID ownerId;
        private final RequestType requestType;

        private RequestKey(UUID ownerId, RequestType requestType) {
            this.ownerId = ownerId;
            this.requestType = requestType;
        }

        @Override
        public boolean equals(Object object) {
            if (this == object) {
                return true;
            }
            if (!(object instanceof RequestKey)) {
                return false;
            }
            RequestKey other = (RequestKey) object;
            return this.ownerId.equals(other.ownerId) && this.requestType == other.requestType;
        }

        @Override
        public int hashCode() {
            return 31 * this.ownerId.hashCode() + (this.requestType == null ? 0 : this.requestType.hashCode());
        }
    }

    private static final class RequestWindow {
        private long startedAt;
        private int requestCount;
        private boolean logged;
        private long lastLogAt;
        private boolean replied;
        private long lastReplyAt;

        private RequestWindow(long startedAt) {
            this.startedAt = startedAt;
        }
    }
}
