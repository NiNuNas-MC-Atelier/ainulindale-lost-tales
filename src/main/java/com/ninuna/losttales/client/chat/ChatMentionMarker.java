package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatAccountRole;
import com.ninuna.losttales.chat.ChatColorMarkers;
import com.ninuna.losttales.chat.ChatNamedPlayer;
import java.nio.charset.Charset;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;

// Names are base64, so a Discord nickname with any character reads back whole.
final class ChatMentionMarker {
    private static final String PREFIX = "losttales-chat-mention:";
    private static final String PLAYER = "p";
    private static final String ROLE = "r";
    private static final Charset UTF_8 = Charset.forName("UTF-8");

    private ChatMentionMarker() {}

    static ChatComponentText apply(ChatComponentText component, int color,
                                   String account, ChatNamedPlayer recorded) {
        boolean placed = account != null && (account.length() > 0
                || (recorded != null && recorded.getCharacterId() != null
                        && recorded.getPlayerId() != null));
        if (component != null && placed) {
            component.setChatStyle(component.getChatStyle()
                    .setChatClickEvent(new ClickEvent(
                            ClickEvent.Action.SUGGEST_COMMAND,
                            PREFIX + ChatColorMarkers.hex(color) + ":" + PLAYER + ":"
                                    + encode(account) + recordOf(recorded))));
        }
        return component;
    }

    static ChatComponentText applyRole(ChatComponentText component,
                                       int color, ChatAccountRole role) {
        if (component != null && role != null && !role.isNone()) {
            component.setChatStyle(component.getChatStyle()
                    .setChatClickEvent(new ClickEvent(
                            ClickEvent.Action.SUGGEST_COMMAND,
                            PREFIX + ChatColorMarkers.hex(color) + ":" + ROLE + ":"
                                    + encode(role.getId()))));
        }
        return component;
    }

    static Data decode(IChatComponent component) {
        if (component == null || component.getChatStyle() == null) {
            return null;
        }
        ClickEvent event = component.getChatStyle().getChatClickEvent();
        String value = event == null ? null : event.getValue();
        if (event == null || event.getAction()
                != ClickEvent.Action.SUGGEST_COMMAND
                || value == null || !value.startsWith(PREFIX)) {
            return null;
        }
        String[] fields = value.substring(PREFIX.length()).split(":", -1);
        if (fields.length < 3 || fields[0].length() != 6) {
            return null;
        }
        try {
            int color = Integer.parseInt(fields[0], 16) & 0xFFFFFF;
            String target = decodeText(fields[2]);
            if (target.length() == 0 && fields.length != 7) {
                return null;
            }
            if (ROLE.equals(fields[1]) && fields.length == 3) {
                return new Data(color, target, null, true);
            }
            if (!PLAYER.equals(fields[1])) {
                return null;
            }
            if (fields.length == 3) {
                return new Data(color, target, null, false);
            }
            if (fields.length != 7) {
                return null;
            }
            UUID playerId = UUID.fromString(fields[3]);
            UUID characterId = fields[4].length() == 0 ? null
                    : UUID.fromString(fields[4]);
            return new Data(color, target, new ChatNamedPlayer(playerId,
                    target, characterId, decodeText(fields[6]),
                    decodeText(fields[5])), false);
        } catch (IllegalArgumentException malformed) {
            return null;
        }
    }

    private static String recordOf(ChatNamedPlayer recorded) {
        if (recorded == null || recorded.getPlayerId() == null) {
            return "";
        }
        return ":" + recorded.getPlayerId() + ":"
                + (recorded.getCharacterId() == null ? ""
                        : recorded.getCharacterId().toString())
                + ":" + encode(recorded.getSkinId())
                + ":" + encode(recorded.getIdentityName());
    }

    private static String encode(String text) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(text.getBytes(UTF_8));
    }

    private static String decodeText(String field) {
        return new String(Base64.getUrlDecoder().decode(field), UTF_8);
    }

    static final class Data {
        final int color;
        final String account;
        final ChatNamedPlayer recorded;
        private final boolean role;

        private Data(int color, String account, ChatNamedPlayer recorded,
                     boolean role) {
            this.color = color;
            this.account = account;
            this.recorded = recorded;
            this.role = role;
        }

        boolean isRole() {
            return this.role;
        }

        ChatAccountRole role() {
            if (!this.role) {
                return null;
            }
            ChatAccountRole found = ChatAccountRole.byId(
                    this.account.toLowerCase(Locale.ROOT));
            return found.isNone() ? null : found;
        }
    }
}
