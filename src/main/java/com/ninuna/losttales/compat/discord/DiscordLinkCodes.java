package com.ninuna.losttales.compat.discord;

import java.security.SecureRandom;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class DiscordLinkCodes {
    public static final long LIFETIME_MILLIS = 10L * 60L * 1000L;
    static final int MAX_PENDING = 32;
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int LENGTH = 8;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Map<String, Pending> PENDING = new LinkedHashMap<String, Pending>();

    private DiscordLinkCodes() {}

    public static final class Pending {
        public final String gameKey;
        public final DiscordBridgeDirection direction;
        public final UUID issuer;
        public final String issuerName;
        final long expiresMillis;

        Pending(String gameKey, DiscordBridgeDirection direction, UUID issuer,
                String issuerName, long expiresMillis) {
            this.gameKey = gameKey;
            this.direction = direction;
            this.issuer = issuer;
            this.issuerName = issuerName == null ? "" : issuerName;
            this.expiresMillis = expiresMillis;
        }
    }

    public static synchronized String issue(String gameKey, DiscordBridgeDirection direction,
                                            UUID issuer, String issuerName,
                                            long nowMillis) {
        prune(nowMillis);
        String letters;
        do {
            StringBuilder code = new StringBuilder(LENGTH);
            for (int index = 0; index < LENGTH; index++) {
                code.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
            }
            letters = code.toString();
        } while (PENDING.containsKey(letters));
        PENDING.put(letters, new Pending(gameKey, direction, issuer, issuerName,
                nowMillis + LIFETIME_MILLIS));
        Iterator<String> oldest = PENDING.keySet().iterator();
        while (PENDING.size() > MAX_PENDING && oldest.hasNext()) {
            oldest.next();
            oldest.remove();
        }
        return letters.substring(0, LENGTH / 2) + "-" + letters.substring(LENGTH / 2);
    }

    public static synchronized Pending peek(String typed, long nowMillis) {
        prune(nowMillis);
        return PENDING.get(normalized(typed));
    }

    public static synchronized Pending take(String typed, long nowMillis) {
        prune(nowMillis);
        return PENDING.remove(normalized(typed));
    }

    public static synchronized void clear() {
        PENDING.clear();
    }

    static String normalized(String typed) {
        if (typed == null || typed.length() > 4 * LENGTH) {
            return "";
        }
        StringBuilder letters = new StringBuilder(LENGTH);
        String upper = typed.toUpperCase(Locale.ROOT);
        for (int index = 0; index < upper.length(); index++) {
            char letter = upper.charAt(index);
            if (ALPHABET.indexOf(letter) >= 0) {
                letters.append(letter);
            } else if (letter != '-' && letter != ' ') {
                return "";
            }
        }
        return letters.length() == LENGTH ? letters.toString() : "";
    }

    private static void prune(long nowMillis) {
        Iterator<Pending> waiting = PENDING.values().iterator();
        while (waiting.hasNext()) {
            if (waiting.next().expiresMillis <= nowMillis) {
                waiting.remove();
            }
        }
    }
}
