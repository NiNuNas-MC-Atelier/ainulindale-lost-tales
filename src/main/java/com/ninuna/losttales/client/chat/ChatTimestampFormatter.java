package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatEpithet;
import com.ninuna.losttales.util.LostTalesLangFile;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.Language;
import net.minecraft.util.StatCollector;

public final class ChatTimestampFormatter {
    static final String CLOCK_KEY = "gui.losttales.chat.time.clock";
    static final String DATE_KEY = "gui.losttales.chat.time.date";
    private static final String ENGLISH = "en_US";
    private static final String ITALIC = "§o";
    private static final String RESET = "§r";
    private static final Map<String, Made> FORMATS = new HashMap<String, Made>();

    private ChatTimestampFormatter() {}

    public static synchronized String format(long timestampMillis) {
        return format(CLOCK_KEY, timestampMillis, languageCode());
    }

    static synchronized String format(String key, long timestampMillis,
                                      String languageCode) {
        return formatFor(key, languageCode).format(
                new Date(Math.max(0L, timestampMillis)));
    }

    static synchronized String[] widestTimes() {
        Calendar calendar = Calendar.getInstance();
        calendar.clear();
        calendar.set(2026, Calendar.JANUARY, 10, 10, 0);
        String language = languageCode();
        String morning = format(CLOCK_KEY, calendar.getTimeInMillis(), language);
        calendar.set(Calendar.HOUR_OF_DAY, 22);
        String evening = format(CLOCK_KEY, calendar.getTimeInMillis(), language);
        return new String[] {morning, evening};
    }

    private static DateFormat formatFor(String key, String languageCode) {
        String pattern = StatCollector.canTranslate(key)
                ? StatCollector.translateToLocal(key) : null;
        Made made = FORMATS.get(key);
        if (made == null || !same(made.pattern, pattern)
                || !same(made.languageCode, languageCode)) {
            Locale locale = locale(languageCode);
            DateFormat format = create(pattern, locale);
            if (format == null) {
                format = create(LostTalesLangFile.english().get(key), locale);
            }
            if (format == null) {
                format = CLOCK_KEY.equals(key)
                        ? DateFormat.getTimeInstance(DateFormat.SHORT, locale)
                        : DateFormat.getDateInstance(DateFormat.LONG, locale);
            }
            made = new Made(pattern, languageCode, format);
            FORMATS.put(key, made);
        }
        return made.format;
    }

    private static boolean same(String left, String right) {
        return left == null ? right == null : left.equals(right);
    }

    private static final class Made {
        final String pattern;
        final String languageCode;
        final DateFormat format;

        Made(String pattern, String languageCode, DateFormat format) {
            this.pattern = pattern;
            this.languageCode = languageCode;
            this.format = format;
        }
    }

    private static DateFormat create(String pattern, Locale locale) {
        if (pattern == null || pattern.trim().length() == 0) {
            return null;
        }
        try {
            return new SimpleDateFormat(pattern, locale);
        } catch (IllegalArgumentException notAPattern) {
            return null;
        }
    }

    static Locale locale(String languageCode) {
        String code = languageCode == null || languageCode.length() == 0
                ? ENGLISH : languageCode;
        int split = code.indexOf('_');
        return split < 0 ? new Locale(code)
                : new Locale(code.substring(0, split), code.substring(split + 1));
    }

    private static String languageCode() {
        Minecraft minecraft = Minecraft.getMinecraft();
        Language language = minecraft == null
                || minecraft.getLanguageManager() == null ? null
                : minecraft.getLanguageManager().getCurrentLanguage();
        return language == null ? ENGLISH : language.getLanguageCode();
    }

    static String formatDrawnStamp(long timestampMillis, long nowMillis) {
        String time = formatDrawnTime(timestampMillis);
        long day = dayKey(timestampMillis);
        if (day == dayKey(nowMillis)) {
            return time;
        }
        Calendar yesterday = Calendar.getInstance();
        yesterday.setTimeInMillis(Math.max(0L, nowMillis));
        yesterday.add(Calendar.DAY_OF_YEAR, -1);
        if (day == dayKey(yesterday.getTimeInMillis())) {
            return words("gui.losttales.chat.time.yesterday", time);
        }
        return words("gui.losttales.chat.time.day",
                formatDay(timestampMillis), time);
    }

    private static String words(String key, Object... arguments) {
        return ChatEpithet.translate(key, arguments);
    }

    static String formatDrawnTime(long timestampMillis) {
        return ITALIC + format(timestampMillis) + RESET;
    }

    public static long dayKey(long timestampMillis) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(Math.max(0L, timestampMillis));
        return calendar.get(Calendar.YEAR) * 1000L
                + calendar.get(Calendar.DAY_OF_YEAR);
    }

    public static boolean isSameDay(long firstMillis, long secondMillis) {
        return dayKey(firstMillis) == dayKey(secondMillis);
    }

    public static synchronized String formatDay(long timestampMillis) {
        return format(DATE_KEY, timestampMillis, languageCode());
    }
}
