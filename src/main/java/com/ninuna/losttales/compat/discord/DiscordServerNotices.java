package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.chat.ChatFormattingCodes;
import com.ninuna.losttales.chat.server.ChatServerStatus;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.util.LostTalesWords;
import java.util.List;

public final class DiscordServerNotices {
    private static final String JOINED = "✅";
    private static final String LEFT = "👋";
    private static final String DIED = "💀";
    private static final String ACHIEVED = "🏆";
    static final String SEPARATOR = " • ";
    private static final int MAX_TOPIC_LENGTH = 1024;
    private DiscordServerNotices() {}

    public static DiscordNotice playerJoined(String name, String iconUrl) {
        return new DiscordNotice(DiscordNotice.Kind.PLAYER_JOINED, JOINED,
                "chat.losttales.discord.notice.joined", plain(name),
                iconUrl, LostTalesColors.rgb(LostTalesColors.MEADOW_GREEN));
    }

    public static DiscordNotice playerLeft(String name, String iconUrl) {
        return new DiscordNotice(DiscordNotice.Kind.PLAYER_LEFT, LEFT,
                "chat.losttales.discord.notice.left", plain(name),
                iconUrl, LostTalesColors.rgb(LostTalesColors.SALMON));
    }

    public static DiscordNotice playerDied(String deathMessage,
                                           String iconUrl) {
        return new DiscordNotice(DiscordNotice.Kind.PLAYER_DIED, DIED, null,
                plain(deathMessage), iconUrl,
                LostTalesColors.rgb(LostTalesColors.PLUM_GRAY));
    }

    public static DiscordNotice achievement(String announcement,
                                            String iconUrl) {
        return new DiscordNotice(DiscordNotice.Kind.ACHIEVEMENT, ACHIEVED, null,
                plain(announcement), iconUrl,
                LostTalesColors.rgb(LostTalesColors.HONEY));
    }

    public static String onlineTopic(LostTalesWords words,
                                     List<String> status) {
        StringBuilder topic = new StringBuilder(
                words.format("chat.losttales.discord.topic.online"));
        for (String part : status) {
            topic.append(SEPARATOR).append(plain(part));
        }
        return bound(topic.toString());
    }

    public static String offlineTopic(LostTalesWords words) {
        return words.format("chat.losttales.discord.topic.offline");
    }

    static String plain(String text) {
        return ChatFormattingCodes.stripSectionCodes(text)
                .replaceAll("\\s+", " ").trim();
    }

    private static String bound(String topic) {
        return topic.length() <= MAX_TOPIC_LENGTH ? topic
                : topic.substring(0, MAX_TOPIC_LENGTH);
    }
}
