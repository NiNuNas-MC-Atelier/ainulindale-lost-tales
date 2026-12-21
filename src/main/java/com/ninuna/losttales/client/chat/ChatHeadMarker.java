package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatColorMarkers;
import com.ninuna.losttales.chat.emoji.ChatEmoji;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import com.ninuna.losttales.chat.ChatNarrator;
import com.ninuna.losttales.chat.ChatUnseenVoice;
import java.nio.charset.Charset;
import java.util.Base64;
import java.util.UUID;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.IChatComponent;

final class ChatHeadMarker {
    static final ChatEmoji NARRATOR_MARK = ChatEmoji.INDEX_POINTING_AT_THE_VIEWER;

    private static final String PREFIX = "losttales-chat-head:";
    private static final String AVATAR_PREFIX = "losttales-chat-avatar:";
    private static final Charset UTF_8 = Charset.forName("UTF-8");

    private ChatHeadMarker() {}

    static String encode(UUID senderId, boolean accountLine,
                         UUID characterId, String skinId, String copyText,
                         int titleColor, int nameColor) {
        return PREFIX + senderId + ':'
                + (accountLine ? 'A' : 'C')
                + ':' + (accountLine || characterId == null ? ""
                        : characterId.toString())
                + ':' + encodeText(skinId)
                + ':' + encodeText(copyText)
                + ':' + ChatColorMarkers.hex(titleColor)
                + ':' + ChatColorMarkers.hex(nameColor);
    }

    static String encodeVoiced(UUID senderId, UUID characterId,
                               String skinId, String copyText,
                               int titleColor, int nameColor) {
        return PREFIX + senderId + ":V:"
                + (characterId == null ? "" : characterId.toString())
                + ':' + encodeText(skinId)
                + ':' + encodeText(copyText)
                + ':' + ChatColorMarkers.hex(titleColor)
                + ':' + ChatColorMarkers.hex(nameColor);
    }

    static String encodeNpc(UUID npcId, String texturePath,
                            String copyText, int titleColor,
                            int nameColor) {
        return PREFIX + npcId + ":N::" + encodeText(texturePath)
                + ':' + encodeText(copyText)
                + ':' + ChatColorMarkers.hex(titleColor)
                + ':' + ChatColorMarkers.hex(nameColor);
    }

    static Data decode(IChatComponent component) {
        if (component == null || component.getChatStyle() == null) {
            return null;
        }
        ClickEvent event = component.getChatStyle().getChatClickEvent();
        if (event == null || event.getAction()
                != ClickEvent.Action.SUGGEST_COMMAND) {
            return null;
        }
        String value = event.getValue();
        boolean avatar = value != null && value.startsWith(AVATAR_PREFIX);
        if (value == null || (!avatar && !value.startsWith(PREFIX))) {
            return null;
        }
        int start = avatar ? AVATAR_PREFIX.length() : PREFIX.length();
        int separator = value.indexOf(':', start);
        if (separator <= start
                || separator + 2 >= value.length()
                || value.charAt(separator + 2) != ':') {
            return null;
        }
        try {
            UUID senderId = UUID.fromString(
                    value.substring(start, separator));
            char identity = value.charAt(separator + 1);
            if (identity != 'A' && identity != 'C' && identity != 'N'
                    && identity != 'V') {
                return null;
            }
            String[] fields = value.substring(separator + 3)
                    .split(":", -1);
            if (fields.length != 5) {
                return null;
            }
            UUID characterId = (identity != 'C' && identity != 'V')
                    || fields[0].length() == 0
                    ? null : UUID.fromString(fields[0]);
            return new Data(senderId, identity == 'A', identity == 'N',
                    characterId, decodeText(fields[1]),
                    decodeText(fields[2]), parseColor(fields[3]),
                    parseColor(fields[4]), false, avatar, identity == 'V');
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    static boolean isMarker(IChatComponent component) {
        return decode(component) != null;
    }

    static IChatComponent asAvatar(IChatComponent head) {
        ClickEvent event = head == null || head.getChatStyle() == null
                ? null : head.getChatStyle().getChatClickEvent();
        String value = event == null ? null : event.getValue();
        if (value == null || !value.startsWith(PREFIX)) {
            return head;
        }
        net.minecraft.util.ChatComponentText avatar =
                new net.minecraft.util.ChatComponentText(
                        head.getUnformattedTextForChat());
        avatar.setChatStyle(head.getChatStyle().createShallowCopy()
                .setChatClickEvent(new ClickEvent(
                        ClickEvent.Action.SUGGEST_COMMAND, AVATAR_PREFIX
                                + value.substring(PREFIX.length()))));
        return avatar;
    }

    static Data of(IChatComponent line) {
        if (line == null) {
            return null;
        }
        for (Object value : line) {
            if (value instanceof IChatComponent) {
                Data head = decode((IChatComponent)value);
                if (head != null) {
                    return head;
                }
            }
        }
        return null;
    }

    private static String encodeText(String value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(
                (value == null ? "" : value).getBytes(UTF_8));
    }

    private static String decodeText(String value) {
        return new String(Base64.getUrlDecoder().decode(value), UTF_8);
    }

    private static int parseColor(String value) {
        if (value == null || value.length() != 6) {
            throw new IllegalArgumentException("invalid chat marker color");
        }
        return Integer.parseInt(value, 16) & 0xFFFFFF;
    }

    static Data colorsOnly(int nameColor, int titleColor) {
        return new Data(null, false, false, null, "", "", titleColor,
                nameColor, false, false, false);
    }

    static Data headOf(IChatComponent component) {
        Data head = decode(component);
        return head != null ? head : ChatReplyMarker.headOf(component);
    }

    static final class Data {
        final UUID senderId;
        final boolean accountIdentity;
        final boolean npcIdentity;
        final UUID characterId;
        final boolean quoted;
        final boolean avatar;
        final boolean voiced;
        final String skinId;
        final String copyText;
        final int titleColor;
        final int nameColor;

        boolean isDiscordSender() {
            return this.accountIdentity
                    && LostTalesChatMessagePacket.isDiscordSender(
                            this.senderId);
        }

        boolean isSystemSender() {
            return this.accountIdentity
                    && LostTalesChatMessagePacket.isSystemSender(
                            this.senderId);
        }

        boolean isUnseenVoice() {
            return !this.accountIdentity
                    && ChatUnseenVoice.isUnseenSkin(this.skinId);
        }

        boolean isNarrator() {
            return this.voiced || (!this.accountIdentity
                    && ChatNarrator.isNarratorSkin(this.skinId));
        }

        ChatEmoji mark() {
            if (isNarrator()) {
                return NARRATOR_MARK;
            }
            if (isDiscordSender()) {
                return ChatEmoji.DISCORD;
            }
            return isSystemSender() ? ChatEmoji.CONSOLE : null;
        }

        static Data head(UUID senderId, boolean accountIdentity,
                         boolean npcIdentity, String skinId) {
            return new Data(senderId, accountIdentity, npcIdentity, null,
                    skinId, "", 0, 0, true, false, false);
        }

        static Data member(UUID senderId, boolean accountIdentity,
                           UUID characterId, String skinId) {
            return new Data(senderId, accountIdentity, false,
                    accountIdentity ? null : characterId, skinId, "", 0, 0,
                    false, false, false);
        }

        static Data npc(UUID npcId, String portrait) {
            return new Data(npcId, false, true, null, portrait, "", 0, 0,
                    false, false, false);
        }

        private Data(UUID senderId, boolean accountIdentity,
                     boolean npcIdentity, UUID characterId, String skinId,
                     String copyText, int titleColor, int nameColor,
                     boolean quoted, boolean avatar, boolean voiced) {
            this.senderId = senderId;
            this.accountIdentity = accountIdentity;
            this.npcIdentity = npcIdentity;
            this.characterId = characterId;
            this.quoted = quoted;
            this.avatar = avatar;
            this.voiced = voiced;
            this.skinId = skinId == null ? "" : skinId;
            this.copyText = copyText == null ? "" : copyText;
            this.titleColor = titleColor & 0xFFFFFF;
            this.nameColor = nameColor & 0xFFFFFF;
        }
    }
}
