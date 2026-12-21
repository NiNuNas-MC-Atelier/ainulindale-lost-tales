package com.ninuna.losttales.chat;

import java.nio.charset.Charset;
import java.util.UUID;

public final class ChatBroadcastMarkers {
    public static final String PREFIX = "losttales-chat-msgid:";
    public static final String NAMED_PREFIX = "losttales-chat-named:";
    private static final char SEPARATOR = '|';
    private static final Charset UTF_8 = Charset.forName("UTF-8");

    private ChatBroadcastMarkers() {}

    public static String value(long messageId) {
        return PREFIX + messageId;
    }

    public static long decode(String value) {
        if (value == null || !value.startsWith(PREFIX)) {
            return ChatMessageIds.NONE;
        }
        try {
            long id = Long.parseLong(value.substring(PREFIX.length()));
            return ChatMessageIds.isServerId(id) ? id : ChatMessageIds.NONE;
        } catch (NumberFormatException ignored) {
            return ChatMessageIds.NONE;
        }
    }

    public static String namedValue(ChatNamedPlayer player) {
        if (player == null || player.getPlayerId() == null
                || !player.isValid()) {
            return null;
        }
        return NAMED_PREFIX + player.getPlayerId() + SEPARATOR
                + player.getAccount() + SEPARATOR
                + (player.getCharacterId() == null ? ""
                        : player.getCharacterId().toString()) + SEPARATOR
                + player.getSkinId().replace(SEPARATOR, ' ') + SEPARATOR
                + player.getIdentityName();
    }

    public static ChatNamedPlayer decodeNamed(String value) {
        if (value == null || !value.startsWith(NAMED_PREFIX)) {
            return null;
        }
        String[] fields = value.substring(NAMED_PREFIX.length())
                .split("\\|", 5);
        if (fields.length != 5
                || bytes(fields[1]) > ChatNamedPlayer.MAX_ACCOUNT_BYTES
                || bytes(fields[3]) > ChatNamedPlayer.MAX_SKIN_ID_BYTES
                || bytes(fields[4]) > ChatNamedPlayer.MAX_IDENTITY_BYTES) {
            return null;
        }
        try {
            UUID playerId = UUID.fromString(fields[0]);
            UUID characterId = fields[2].length() == 0 ? null
                    : UUID.fromString(fields[2]);
            ChatNamedPlayer player = new ChatNamedPlayer(playerId, fields[1],
                    characterId, fields[4], fields[3]);
            return player.isValid() ? player : null;
        } catch (IllegalArgumentException malformed) {
            return null;
        }
    }

    private static int bytes(String text) {
        return text.getBytes(UTF_8).length;
    }
}
