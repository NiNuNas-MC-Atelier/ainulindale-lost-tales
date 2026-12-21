package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatChannelSuggester;
import com.ninuna.losttales.chat.ChatMessageIds;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class DiscordMessageLinkRewriter {
    private static final String ID = "(\\d{1," + DiscordChannelLinks.MAX_SNOWFLAKE_DIGITS + "})";
    static final Pattern JUMP_URL = Pattern.compile(
            "https?://(?:(?:ptb|canary)\\.)?discord(?:app)?\\.com/channels/"
                    + ID + "/" + ID + "/" + ID + "(?![\\w/])");

    private DiscordMessageLinkRewriter() {}

    interface Resolver {
        String jumpUrl(ChatChannel channel, long messageId);

        String gameLink(String guildId, String channelId, String discordMessageId);
    }

    // A bare jump URL, since Discord shows it as a message link. A masked link would show as plain
    // text.
    static String outbound(String text, Resolver resolver) {
        if (text == null || resolver == null || text.indexOf('#') < 0) {
            return text == null ? "" : text;
        }
        StringBuilder result = new StringBuilder(text.length() + 64);
        int literalStart = 0;
        int cursor = 0;
        while (cursor < text.length()) {
            int hash = text.indexOf('#', cursor);
            if (hash < 0) {
                break;
            }
            boolean opensWord = hash == 0
                    || Character.isWhitespace(text.charAt(hash - 1));
            ChatChannelSuggester.Link link = opensWord
                    ? ChatChannelSuggester.linkAt(text, hash) : null;
            if (link == null || link.messageId == ChatMessageIds.NONE) {
                cursor = hash + 1;
                continue;
            }
            ChatChannel named = link.channel;
            int linkEnd = link.end;
            long messageId = link.messageId;
            String url = ChatMessageIds.isServerId(messageId)
                    ? resolver.jumpUrl(named, messageId) : "";
            if (url == null || url.length() == 0) {
                cursor = linkEnd;
                continue;
            }
            result.append(text, literalStart, hash);
            result.append(url);
            literalStart = linkEnd;
            cursor = linkEnd;
        }
        if (literalStart == 0) {
            return text;
        }
        result.append(text, literalStart, text.length());
        return result.toString();
    }

    static String inbound(String text, Resolver resolver) {
        if (text == null || resolver == null
                || text.indexOf("/channels/") < 0) {
            return text == null ? "" : text;
        }
        Matcher matcher = JUMP_URL.matcher(text);
        StringBuffer result = new StringBuffer(text.length());
        boolean changed = false;
        while (matcher.find()) {
            String link = resolver.gameLink(matcher.group(1), matcher.group(2),
                    matcher.group(3));
            if (link == null || link.length() == 0) {
                matcher.appendReplacement(result,
                        Matcher.quoteReplacement(matcher.group()));
            } else {
                matcher.appendReplacement(result, Matcher.quoteReplacement(link));
                changed = true;
            }
        }
        if (!changed) {
            return text;
        }
        matcher.appendTail(result);
        return result.toString();
    }

    static String jumpUrl(String guildId, String channelId, String discordMessageId) {
        return "https://discord.com/channels/" + guildId + "/" + channelId
                + "/" + discordMessageId;
    }
}
