package com.ninuna.losttales.chat;

import java.util.Locale;
import java.util.UUID;

public final class ChatPageIds {
    public static final String WHISPER_PREFIX = "whisper:";
    public static final String NPC_PREFIX = "npc:";
    public static final char SEPARATOR = '|';
    public static final String OWNER_MARK = "own:";
    public static final String SCOPE_MARK = "in:";

    private ChatPageIds() {}

    public static String scopeOf(String pageId) {
        String trimmed = pageId == null ? "" : pageId.trim();
        if (channelOf(trimmed) == null) {
            return "";
        }
        int separator = trimmed.indexOf(SEPARATOR);
        String rest = separator < 0 ? "" : trimmed.substring(separator + 1);
        return rest.toLowerCase(Locale.ROOT).startsWith(SCOPE_MARK)
                ? rest.substring(SCOPE_MARK.length()) : "";
    }

    public static String whisperConversationId(String partner, String identity,
                                               String ownerKey) {
        String account = partner == null ? "" : partner.trim();
        String named = identity == null ? "" : identity.trim();
        if (named.length() == 0) {
            named = account;
        }
        String owner = ownerKey == null ? "" : ownerKey.trim().toLowerCase(Locale.ROOT);
        StringBuilder id = new StringBuilder(WHISPER_PREFIX).append(account);
        if (!named.equalsIgnoreCase(account) || owner.length() > 0) {
            id.append(SEPARATOR).append(named);
        }
        if (owner.length() > 0) {
            id.append(SEPARATOR).append(OWNER_MARK).append(owner);
        }
        return id.toString();
    }

    public static String whisperConversationId(String partner, String identity,
                                               UUID ownCharacterId) {
        return whisperConversationId(partner, identity,
                ownCharacterId == null ? "" : ownCharacterId.toString());
    }

    public static ChatChannel channelOf(String pageId) {
        if (pageId == null) {
            return null;
        }
        String trimmed = pageId.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith(WHISPER_PREFIX) || lower.startsWith(NPC_PREFIX)) {
            return null;
        }
        int separator = trimmed.indexOf(SEPARATOR);
        String channelPart = separator < 0 ? trimmed
                : trimmed.substring(0, separator);
        ChatChannel channel = ChatChannel.fromId(channelPart);
        return channel == ChatChannel.WHISPER ? null : channel;
    }
}
