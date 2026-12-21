package com.ninuna.losttales.compat.discord;

import java.util.Locale;

final class DiscordRateLimit {
    static final DiscordRateLimit NONE =
            new DiscordRateLimit(-1, 0L, "", false);
    static final int MAX_BUCKET_LENGTH = 64;
    static final long MAX_RESET_MILLIS = DiscordOutboundLanes.MAX_RETRY_MILLIS;
    private static final int MAX_NUMBER_LENGTH = 32;
    private static final long SATURATED_SECONDS = 1000000L;
    private static final int MAX_SCOPE_LENGTH = 16;

    final int remaining;
    final long resetAfterMillis;
    final String bucket;
    final boolean global;

    private DiscordRateLimit(int remaining, long resetAfterMillis,
                             String bucket, boolean global) {
        this.remaining = remaining;
        this.resetAfterMillis = resetAfterMillis;
        this.bucket = bucket;
        this.global = global;
    }

    static DiscordRateLimit parse(String remaining, String resetAfter,
                                  String bucket, String global, String scope) {
        int left = -1;
        String remainingText = trimmed(remaining);
        if (remainingText.length() > 0) {
            left = parseCount(remainingText);
            if (left < 0) {
                return NONE;
            }
        }
        long reset = 0L;
        String resetText = trimmed(resetAfter);
        if (resetText.length() > 0) {
            reset = parseSeconds(resetText);
            if (reset < 0L) {
                return NONE;
            }
        }
        String hash = cleanBucket(bucket);
        boolean isGlobal = "true".equalsIgnoreCase(trimmed(global))
                || "global".equals(cleanScope(scope));
        if (left < 0 && reset == 0L && hash.length() == 0 && !isGlobal) {
            return NONE;
        }
        return new DiscordRateLimit(left, reset, hash, isGlobal);
    }

    boolean exhausted() {
        return this.remaining == 0;
    }

    private static String trimmed(String text) {
        return text == null ? "" : text.trim();
    }

    private static int parseCount(String text) {
        if (text.length() > MAX_NUMBER_LENGTH) {
            return -1;
        }
        long count = 0L;
        for (int index = 0; index < text.length(); index++) {
            char c = text.charAt(index);
            if (c < '0' || c > '9') {
                return -1;
            }
            count = Math.min(Integer.MAX_VALUE, count * 10L + (c - '0'));
        }
        return (int)count;
    }

    private static long parseSeconds(String text) {
        if (text.length() > MAX_NUMBER_LENGTH) {
            return -1L;
        }
        long seconds = 0L;
        long millis = 0L;
        int fractionDigits = 0;
        boolean wholeDigits = false;
        boolean point = false;
        boolean beyondMillis = false;
        for (int index = 0; index < text.length(); index++) {
            char c = text.charAt(index);
            if (c == '.' && !point) {
                point = true;
                continue;
            }
            if (c < '0' || c > '9') {
                return -1L;
            }
            int digit = c - '0';
            if (!point) {
                wholeDigits = true;
                seconds = Math.min(SATURATED_SECONDS, seconds * 10L + digit);
            } else if (fractionDigits < 3) {
                millis = millis * 10L + digit;
                fractionDigits++;
            } else if (digit != 0) {
                beyondMillis = true;
            }
        }
        if (!wholeDigits) {
            return -1L;
        }
        for (; fractionDigits < 3; fractionDigits++) {
            millis *= 10L;
        }
        return Math.min(MAX_RESET_MILLIS,
                seconds * 1000L + millis + (beyondMillis ? 1L : 0L));
    }

    private static String cleanBucket(String bucket) {
        String text = trimmed(bucket);
        if (text.length() > MAX_BUCKET_LENGTH) {
            return "";
        }
        for (int index = 0; index < text.length(); index++) {
            char c = text.charAt(index);
            boolean plain = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9') || c == '_' || c == '-';
            if (!plain) {
                return "";
            }
        }
        return text;
    }

    private static String cleanScope(String scope) {
        String text = trimmed(scope).toLowerCase(Locale.ROOT);
        if (text.length() > MAX_SCOPE_LENGTH) {
            return "";
        }
        for (int index = 0; index < text.length(); index++) {
            char c = text.charAt(index);
            if (c < 'a' || c > 'z') {
                return "";
            }
        }
        return text;
    }
}
