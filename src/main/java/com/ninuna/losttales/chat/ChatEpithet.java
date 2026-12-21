package com.ninuna.losttales.chat;

import com.ninuna.losttales.util.LostTalesLangFile;
import com.ninuna.losttales.util.LostTalesWords;
import net.minecraft.util.StatCollector;

public final class ChatEpithet {
    private static final LostTalesWords SIDE = new LostTalesWords() {
        @Override
        public String format(String key, Object... arguments) {
            return translate(key, arguments);
        }
    };

    private ChatEpithet() {}

    public static String titleName(String titleKey) {
        String key = titleKey == null ? "" : titleKey.trim();
        if (key.length() == 0) {
            return "";
        }
        String said = StatCollector.translateToLocal(key);
        return said == null || said.trim().length() == 0 ? key : said.trim();
    }

    public static String epithet(String factionName, String title) {
        return epithet(SIDE, factionName, title);
    }

    public static String epithet(LostTalesWords words, String factionName,
                                 String title) {
        String faction = factionName == null ? "" : factionName.trim();
        String bare = title == null ? "" : title.trim();
        if (faction.length() == 0) {
            return bare;
        }
        return words.format("chat.losttales.title.epithet", faction, bare);
    }

    public static String titledName(String name, String factionName,
                                    String title) {
        return titledName(SIDE, name, factionName, title);
    }

    public static String titledName(LostTalesWords words, String name,
                                    String factionName, String title) {
        String plain = name == null ? "" : name.trim();
        if (title == null || title.trim().length() == 0) {
            return plain;
        }
        return plain + words.format("chat.losttales.title.suffix",
                epithet(words, factionName, title));
    }

    public static String titleSuffix(boolean discordMember, String epithet) {
        return titleSuffix(SIDE, discordMember, epithet);
    }

    public static String titleSuffix(LostTalesWords words, boolean discordMember,
                                     String epithet) {
        return discordMember
                ? words.format("chat.losttales.title.discord", epithet)
                : words.format("chat.losttales.title.suffix", epithet);
    }

    public static String discordName(String name, String guildName) {
        return discordName(SIDE, name, guildName);
    }

    public static String discordName(LostTalesWords words, String name,
                                     String guildName) {
        String plain = name == null ? "" : name.trim();
        String guild = guildName == null ? "" : guildName.trim();
        return guild.length() == 0 ? plain : plain + titleSuffix(words, true, guild);
    }

    public static String translate(String key, Object... arguments) {
        String format = StatCollector.canTranslate(key)
                ? StatCollector.translateToLocal(key)
                : LostTalesLangFile.english().get(key);
        if (format == null || format.length() == 0) {
            return key;
        }
        try {
            return String.format(format, arguments);
        } catch (IllegalArgumentException unformattable) {
            return format;
        }
    }
}
