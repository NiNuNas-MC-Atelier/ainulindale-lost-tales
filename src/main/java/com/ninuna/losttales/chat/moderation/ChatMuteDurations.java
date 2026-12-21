package com.ninuna.losttales.chat.moderation;

import com.ninuna.losttales.util.LostTalesDuration;
import java.util.Locale;

public final class ChatMuteDurations {

    public static final long NOT_A_DURATION = -1L;
    public static final long MAX_MILLIS = 365L * 24L * 60L * 60L * 1000L;

    private ChatMuteDurations() {}

    public static long parse(String token) {
        String trimmed = token == null ? ""
                : token.trim().toLowerCase(Locale.ROOT);
        if (trimmed.length() < 2) {
            return NOT_A_DURATION;
        }
        char unit = trimmed.charAt(trimmed.length() - 1);
        long perUnit;
        if (unit == 's') {
            perUnit = 1000L;
        } else if (unit == 'm') {
            perUnit = 60L * 1000L;
        } else if (unit == 'h') {
            perUnit = 60L * 60L * 1000L;
        } else if (unit == 'd') {
            perUnit = 24L * 60L * 60L * 1000L;
        } else {
            return NOT_A_DURATION;
        }
        String digits = trimmed.substring(0, trimmed.length() - 1);
        if (digits.length() > 9) {
            return MAX_MILLIS;
        }
        long count = 0L;
        for (int index = 0; index < digits.length(); index++) {
            char digit = digits.charAt(index);
            if (digit < '0' || digit > '9') {
                return NOT_A_DURATION;
            }
            count = count * 10L + (digit - '0');
        }
        if (count == 0L) {
            return NOT_A_DURATION;
        }
        long millis = count * perUnit;
        return millis > MAX_MILLIS ? MAX_MILLIS : millis;
    }

    public static LostTalesDuration remaining(long remainingMillis) {
        long seconds = (remainingMillis + 999L) / 1000L;
        if (seconds < 1L) {
            seconds = 1L;
        }
        long days = seconds / 86400L;
        long hours = (seconds % 86400L) / 3600L;
        long minutes = (seconds % 3600L) / 60L;
        long secondsLeft = seconds % 60L;
        if (days > 0L) {
            return pair(days, LostTalesDuration.Unit.DAYS,
                    hours, LostTalesDuration.Unit.HOURS);
        }
        if (hours > 0L) {
            return pair(hours, LostTalesDuration.Unit.HOURS,
                    minutes, LostTalesDuration.Unit.MINUTES);
        }
        if (minutes > 0L) {
            return pair(minutes, LostTalesDuration.Unit.MINUTES,
                    secondsLeft, LostTalesDuration.Unit.SECONDS);
        }
        return LostTalesDuration.of(secondsLeft, LostTalesDuration.Unit.SECONDS);
    }

    private static LostTalesDuration pair(long count, LostTalesDuration.Unit unit,
                                          long below, LostTalesDuration.Unit belowUnit) {
        LostTalesDuration written = LostTalesDuration.of(count, unit);
        return below > 0L ? written.and(below, belowUnit) : written;
    }
}
