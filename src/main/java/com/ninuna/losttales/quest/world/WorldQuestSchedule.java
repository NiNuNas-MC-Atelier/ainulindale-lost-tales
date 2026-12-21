package com.ninuna.losttales.quest.world;

import com.ninuna.losttales.quest.LostTalesQuestIds;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

// A line of worldQuestSchedules in server.cfg: losttales:server/wolf_hunt saturday 18:00, or
// losttales:server/harvest every 7 days 20:00.
// Uses the server machine's time zone, since players gather at real times. Every N days counts from
// 1 January 1970, so it doesn't depend on when the server starts.
public final class WorldQuestSchedule {
    public static final int MAX_EVERY_DAYS = 365;
    private static final long DAY_MILLIS = 24L * 60L * 60L * 1000L;
    private static final String[] WEEKDAYS = { "sunday", "monday", "tuesday",
            "wednesday", "thursday", "friday", "saturday" };

    private final String line;
    private final String questId;
    private final int weekday;
    private final int everyDays;
    private final int hour;
    private final int minute;

    private WorldQuestSchedule(String line, String questId, int weekday,
                               int everyDays, int hour, int minute) {
        this.line = line;
        this.questId = questId;
        this.weekday = weekday;
        this.everyDays = everyDays;
        this.hour = hour;
        this.minute = minute;
    }

    public static WorldQuestSchedule parse(String line) {
        return problem(line).length() == 0 ? read(line) : null;
    }

    public static String problem(String line) {
        String[] words = words(line);
        if (words.length != 3 && words.length != 5) {
            return "write it as <quest id> <weekday> <HH:MM> or <quest id> every <days> days"
                    + " <HH:MM>";
        }
        if (!LostTalesQuestIds.fits(words[0])) {
            return "its quest id is longer than " + LostTalesQuestIds.MAX_BYTES + " bytes";
        }
        if (minuteOfDay(words[words.length - 1]) < 0) {
            return "its time '" + words[words.length - 1] + "' is not HH:MM";
        }
        if (words.length == 3) {
            return weekdayOf(words[1]) == 0
                    ? "'" + words[1] + "' is not a weekday" : "";
        }
        if (!"every".equals(words[1]) || !"days".equals(words[3])
                && !"day".equals(words[3])) {
            return "write it as <quest id> every <days> days <HH:MM>";
        }
        int days;
        try {
            days = Integer.parseInt(words[2]);
        } catch (NumberFormatException notANumber) {
            return "'" + words[2] + "' is not a number of days";
        }
        return days < 1 || days > MAX_EVERY_DAYS
                ? "it must run every 1 to " + MAX_EVERY_DAYS + " days" : "";
    }

    private static WorldQuestSchedule read(String line) {
        String[] words = words(line);
        int minuteOfDay = minuteOfDay(words[words.length - 1]);
        return new WorldQuestSchedule(line.trim(), words[0],
                words.length == 3 ? weekdayOf(words[1]) : 0,
                words.length == 5 ? Integer.parseInt(words[2]) : 0,
                minuteOfDay / 60, minuteOfDay % 60);
    }

    public String getQuestId() {
        return this.questId;
    }

    public String getLine() {
        return this.line;
    }

    public long latestDue(long nowMillis, TimeZone zone) {
        Calendar day = Calendar.getInstance(zone, Locale.ROOT);
        day.setTimeInMillis(nowMillis);
        day.set(Calendar.HOUR_OF_DAY, this.hour);
        day.set(Calendar.MINUTE, this.minute);
        day.set(Calendar.SECOND, 0);
        day.set(Calendar.MILLISECOND, 0);
        for (int back = 0; back <= MAX_EVERY_DAYS; back++) {
            if (day.getTimeInMillis() <= nowMillis && fallsOn(day, zone)) {
                return day.getTimeInMillis();
            }
            day.add(Calendar.DAY_OF_MONTH, -1);
        }
        return -1L;
    }

    public static boolean isToday(long dueMillis, long nowMillis, TimeZone zone) {
        if (dueMillis < 0L) {
            return false;
        }
        return dayNumber(dueMillis, zone) == dayNumber(nowMillis, zone);
    }

    private boolean fallsOn(Calendar day, TimeZone zone) {
        if (this.weekday != 0) {
            return day.get(Calendar.DAY_OF_WEEK) == this.weekday;
        }
        return dayNumber(day.getTimeInMillis(), zone) % this.everyDays == 0;
    }

    private static long dayNumber(long millis, TimeZone zone) {
        return Math.floorDiv(millis + zone.getOffset(millis), DAY_MILLIS);
    }

    private static String[] words(String line) {
        String trimmed = line == null ? "" : line.trim();
        String[] words = trimmed.length() == 0 ? new String[0] : trimmed.split("\\s+");
        for (int index = 1; index < words.length; index++) {
            words[index] = words[index].toLowerCase(Locale.ROOT);
        }
        return words;
    }

    private static int weekdayOf(String word) {
        for (int index = 0; index < WEEKDAYS.length; index++) {
            if (WEEKDAYS[index].equals(word)) {
                return Calendar.SUNDAY + index;
            }
        }
        return 0;
    }

    private static int minuteOfDay(String time) {
        String[] parts = time.split(":");
        if (parts.length != 2 || parts[0].length() == 0 || parts[1].length() != 2) {
            return -1;
        }
        try {
            int hour = Integer.parseInt(parts[0]);
            int minute = Integer.parseInt(parts[1]);
            return hour < 0 || hour > 23 || minute < 0 || minute > 59 ? -1
                    : hour * 60 + minute;
        } catch (NumberFormatException notATime) {
            return -1;
        }
    }
}
