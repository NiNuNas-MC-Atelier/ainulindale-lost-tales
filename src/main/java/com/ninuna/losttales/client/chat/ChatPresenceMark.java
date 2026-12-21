package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatPresence;
import com.ninuna.losttales.chat.ChatPresenceIdentity;
import com.ninuna.losttales.client.render.player.LostTalesCharacterHeadIconRenderer;
import com.ninuna.losttales.gui.style.LostTalesUiCornerCut;
import com.ninuna.losttales.gui.style.LostTalesUiCornerMark;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import java.util.UUID;
import net.minecraft.util.StatCollector;

public final class ChatPresenceMark {

    private ChatPresenceMark() {}

    public static LostTalesUiCornerCut cutFor(float headX, float headY,
                                              float headSize) {
        return LostTalesUiCornerCut.around(headX + headSize - LostTalesUiCornerMark.INSET_X,
                headY + headSize - LostTalesUiCornerMark.INSET_Y, LostTalesUiCornerMark.SPHERE_INK_LEFT);
    }

    public static void beginHeadCut(float headX, float headY,
                                    float headSize) {
        LostTalesCharacterHeadIconRenderer.beginCorner(
                cutFor(headX, headY, headSize));
    }

    public static void beginShadowCut(float headX, float headY,
                                      float headSize) {
        beginHeadCut(headX + LostTalesUiInk.SHADOW_OFFSET,
                headY + LostTalesUiInk.SHADOW_OFFSET, headSize);
    }

    public static void endHeadCut() {
        LostTalesCharacterHeadIconRenderer.endCorner();
    }

    public static void draw(float headX, float headY, float headSize,
                            ChatPresence presence, int alpha) {
        if (alpha <= 0) {
            return;
        }
        markOf(presence).drawWithShadow(headX + headSize - LostTalesUiCornerMark.INSET_X,
                headY + headSize - LostTalesUiCornerMark.INSET_Y, alpha);
    }

    public static LostTalesUiSheet markOf(ChatPresence presence) {
        if (presence == ChatPresence.ONLINE) {
            return LostTalesUiSheet.PRESENCE_ONLINE;
        }
        if (presence == ChatPresence.AWAY) {
            return LostTalesUiSheet.PRESENCE_AWAY;
        }
        return presence == ChatPresence.DO_NOT_DISTURB
                ? LostTalesUiSheet.PRESENCE_BUSY
                : LostTalesUiSheet.PRESENCE_OFFLINE;
    }

    public static boolean wears(ChatHeadMarker.Data head) {
        return head != null && !head.quoted && hasStatus(head.senderId,
                head.npcIdentity, head.isNarrator());
    }

    public static boolean hasStatus(UUID senderId, boolean npc,
                                    boolean narrator) {
        if (senderId == null || npc || narrator
                || LostTalesChatMessagePacket.isClientSender(senderId)
                || LostTalesChatMessagePacket.DISCORD_SENDER_ID.equals(senderId)) {
            return false;
        }
        return !LostTalesChatMessagePacket.isDiscordSender(senderId)
                || ClientChatPresence.showsDiscordStatuses();
    }

    public static ChatPresence statusOf(UUID senderId, boolean accountIdentity,
                                        UUID characterId) {
        if (LostTalesChatMessagePacket.isServerSender(senderId)) {
            return ChatPresence.ONLINE;
        }
        if (!accountIdentity && characterId == null) {
            return ChatPresence.OFFLINE;
        }
        return ClientChatPresence.presenceOf(senderId, accountIdentity
                ? ChatPresenceIdentity.ACCOUNT
                : ChatPresenceIdentity.character(characterId));
    }

    public static ChatPresence presenceOf(ChatHeadMarker.Data head) {
        return head == null ? ChatPresence.OFFLINE
                : statusOf(head.senderId, head.accountIdentity,
                        head.characterId);
    }

    public static String label(ChatPresence presence) {
        return presence == null || presence == ChatPresence.ONLINE ? ""
                : StatCollector.translateToLocal(presence.labelKey());
    }
}
