package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.chat.ChatEpithet;
import com.ninuna.losttales.chat.ChatNames;
import com.ninuna.losttales.faction.FactionDemonyms;
import com.ninuna.losttales.util.LostTalesWords;

public abstract class DiscordPostName {
    public static final DiscordPostName NARRATOR = new DiscordPostName() {
        @Override
        public String in(LostTalesWords words) {
            return ChatNames.narrator(words);
        }
    };

    private DiscordPostName() {}

    public abstract String in(LostTalesWords words);

    public static DiscordPostName plain(String name) {
        final String plain = name == null ? "" : name;
        return new DiscordPostName() {
            @Override
            public String in(LostTalesWords words) {
                return plain;
            }
        };
    }

    public static DiscordPostName titled(final String name, final String factionId,
                                         final String factionName, final String title) {
        return new DiscordPostName() {
            @Override
            public String in(LostTalesWords words) {
                return ChatEpithet.titledName(words, name,
                        FactionDemonyms.of(words, factionId, factionName), title);
            }
        };
    }

    public static DiscordPostName discordMember(final String name, final String guildName) {
        return new DiscordPostName() {
            @Override
            public String in(LostTalesWords words) {
                return ChatEpithet.discordName(words, name, guildName);
            }
        };
    }
}
