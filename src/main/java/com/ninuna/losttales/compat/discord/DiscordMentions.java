package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.chat.ChatMentions;
import com.ninuna.losttales.chat.ChatNamedPlayer;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

// Every mention a player types is broken with a zero-width space, so it pings nobody. Only members
// the server resolved get pinged, not roles, @everyone or @here.
final class DiscordMentions {
    static final int MOST_PINGS = 5;
    static final char BREAK = '​';

    static final class Post {
        final String content;
        final List<String> pinged;

        Post(String content, List<String> pinged) {
            this.content = content;
            this.pinged = Collections.unmodifiableList(pinged);
        }
    }

    private DiscordMentions() {}

    static Post rewrite(String text, List<ChatNamedPlayer> named,
                        Set<String> visible) {
        String line = DiscordMessageSanitizer.breakDiscordOnlyMarkup(text);
        List<ChatNamedPlayer> members = discordMembers(named, visible);
        List<String> pinged = new ArrayList<String>();
        if (members.isEmpty()) {
            return new Post(defused(line), pinged);
        }
        StringBuilder out = new StringBuilder(line.length() + 16);
        int copied = 0;
        int at = line.indexOf('@');
        while (at >= 0) {
            ChatMentions.Hit hit = pinged.size() < MOST_PINGS
                    ? ChatMentions.nameAt(line, at, members) : null;
            if (hit == null) {
                at = line.indexOf('@', at + 1);
                continue;
            }
            String userId = LostTalesChatMessagePacket.discordUserIdOf(
                    hit.player.getPlayerId());
            out.append(defused(line.substring(copied, at)))
                    .append("<@").append(userId).append('>');
            if (!pinged.contains(userId)) {
                pinged.add(userId);
            }
            copied = hit.end;
            at = line.indexOf('@', hit.end);
        }
        out.append(defused(line.substring(copied)));
        return new Post(out.toString(), pinged);
    }

    static String defused(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder out = null;
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            char next = index + 1 < text.length() ? text.charAt(index + 1) : 0;
            boolean breaks = (character == '<'
                    && (next == '@' || next == '#' || next == '/'))
                    || (character == '@' && (text.regionMatches(true,
                            index + 1, "everyone", 0, 8)
                            || text.regionMatches(true, index + 1, "here", 0, 4)));
            if (breaks && out == null) {
                out = new StringBuilder(text.length() + 8);
                out.append(text, 0, index);
            }
            if (out != null) {
                out.append(character);
                if (breaks) {
                    out.append(BREAK);
                }
            }
        }
        return out == null ? text : out.toString();
    }

    private static List<ChatNamedPlayer> discordMembers(List<ChatNamedPlayer> named,
                                                        Set<String> visible) {
        List<ChatNamedPlayer> members = new ArrayList<ChatNamedPlayer>();
        if (named == null || visible == null || visible.isEmpty()) {
            return members;
        }
        for (ChatNamedPlayer player : named) {
            String userId = player == null ? ""
                    : LostTalesChatMessagePacket.discordUserIdOf(player.getPlayerId());
            if (userId.length() > 0 && visible.contains(userId)) {
                members.add(player);
            }
        }
        return members;
    }
}
