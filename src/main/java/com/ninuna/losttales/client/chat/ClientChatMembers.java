package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatSpeechRange;
import com.ninuna.losttales.chat.ChatPageIds;
import com.ninuna.losttales.client.render.player.LostTalesCharacterHeadIconRenderer;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesChatMembersPacket;
import com.ninuna.losttales.network.packet.LostTalesChatMembersRequestPacket;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;

// Each ask carries the fingerprint of the list held, so the server only answers when something
// changed.
public final class ClientChatMembers {
    static final long REFRESH_MILLIS = 4000L;
    private static final long MIN_ASK_MILLIS = 1000L;
    static final int MAX_PREFETCH = 8;

    static final class Answer {
        final List<LostTalesChatMembersPacket.Member> members;
        final int unlisted;
        final long fingerprint;

        Answer(List<LostTalesChatMembersPacket.Member> members, int unlisted,
               long fingerprint) {
            this.members = members;
            this.unlisted = unlisted;
            this.fingerprint = fingerprint;
        }
    }

    private static final Map<String, Answer> BY_CONVERSATION =
            new HashMap<String, Answer>();
    private static final Map<String, Long> ASKED_AT = new HashMap<String, Long>();
    private static final Map<String, Long> ANSWERED_AT = new HashMap<String, Long>();
    private static final Map<String, String> ASKED_AS = new HashMap<String, String>();

    private ClientChatMembers() {}

    public static synchronized void accept(LostTalesChatMembersPacket packet) {
        if (packet == null || packet.getChannel() == null) {
            return;
        }
        String key = packet.getConversationKey();
        if (packet.isUnchanged()) {
            Answer held = BY_CONVERSATION.get(key);
            if (held != null && held.fingerprint == packet.getFingerprint()) {
                ANSWERED_AT.put(key, Long.valueOf(System.currentTimeMillis()));
            }
            return;
        }
        BY_CONVERSATION.put(key, new Answer(packet.getMembers(),
                packet.getUnlisted(), packet.getFingerprint()));
        ANSWERED_AT.put(key, Long.valueOf(System.currentTimeMillis()));
        Minecraft minecraft = Minecraft.getMinecraft();
        for (LostTalesChatMembersPacket.Member member : packet.getMembers()) {
            if (member.getCharacterId() == null) {
                LostTalesCharacterHeadIconRenderer.rememberAccountSkin(
                        minecraft, member.getPlayerId(), member.getAccount());
            }
        }
    }

    static synchronized Answer of(ConversationPage page) {
        return page == null ? null : BY_CONVERSATION.get(keyOf(page));
    }

    static void requestIfDue(ConversationPage page) {
        ConversationPage viewed = ConversationPage.viewedConversation(page);
        if (viewed == null || viewed.getChannel() == null) {
            return;
        }
        long now = System.currentTimeMillis();
        String asAs = ClientChatIdentities.inUseKey();
        String key = keyOf(page);
        synchronized (ClientChatMembers.class) {
            if (!isDue(now, ASKED_AT.get(key), ANSWERED_AT.get(key),
                    asAs.equals(ASKED_AS.get(key)))) {
                return;
            }
        }
        ask(viewed, key, ChatSpeechRanges.of(page), now, asAs,
                ClientChatIdentities.viewIdentityKey(page));
    }

    static void prefetch(List<ConversationPage> pages) {
        if (pages == null) {
            return;
        }
        long now = System.currentTimeMillis();
        String asAs = ClientChatIdentities.inUseKey();
        int asked = 0;
        for (ConversationPage page : pages) {
            if (asked >= MAX_PREFETCH) {
                return;
            }
            ConversationPage viewed = ConversationPage.viewedConversation(page);
            if (viewed == null || viewed.getChannel() == null) {
                continue;
            }
            String key = keyOf(page);
            synchronized (ClientChatMembers.class) {
                if (ASKED_AT.containsKey(key)) {
                    continue;
                }
            }
            ask(viewed, key, ChatSpeechRanges.of(page), now, asAs,
                    ClientChatIdentities.viewIdentityKey(page));
            asked++;
        }
    }

    static synchronized void askAgain() {
        ASKED_AT.clear();
    }

    private static void ask(ConversationPage viewed, String key,
                            ChatSpeechRange range, long now, String asAs,
                            String copyIdentity) {
        long held;
        synchronized (ClientChatMembers.class) {
            ASKED_AT.put(key, Long.valueOf(now));
            ASKED_AS.put(key, asAs);
            Answer answer = BY_CONVERSATION.get(key);
            held = answer == null ? 0L : answer.fingerprint;
        }
        boolean player = viewed.isWhisper() && !viewed.isNpc();
        LostTalesNetworkHandler.CHANNEL.sendToServer(
                new LostTalesChatMembersRequestPacket(viewed.getChannel(), key,
                        player ? viewed.getPartner() : "",
                        player ? viewed.getPartnerIdentity() : "",
                        player ? ClientChatChannelState.partnerCharacterIdOf(viewed)
                                : null,
                        viewed.isWhisper() ? heldCharacterOf(viewed, copyIdentity) : null,
                        held).range(range));
    }

    private static UUID heldCharacterOf(ConversationPage conversation, String readAs) {
        String owner = conversation.getOwnerKey().length() > 0
                ? conversation.getOwnerKey() : readAs;
        if (owner == null || owner.length() == 0) {
            return null;
        }
        try {
            return UUID.fromString(owner);
        } catch (IllegalArgumentException notAnId) {
            return null;
        }
    }

    private static String keyOf(ConversationPage page) {
        ConversationPage viewed = ConversationPage.viewedConversation(page);
        if (viewed == null) {
            return "";
        }
        return ChatSpeechRanges.hasRange(page)
                ? keyOf(viewed.id(), ChatSpeechRanges.of(page)) : viewed.id();
    }

    static String keyOf(String conversationId, ChatSpeechRange range) {
        return conversationId + ChatPageIds.SEPARATOR + RANGE_MARK + range.id;
    }

    static final String RANGE_MARK = "range:";

    static boolean isDue(long now, Long askedAt, Long answeredAt,
                         boolean sameIdentity) {
        if (askedAt != null && now - askedAt.longValue() < MIN_ASK_MILLIS) {
            return false;
        }
        if (askedAt == null || answeredAt == null || !sameIdentity) {
            return true;
        }
        return now - answeredAt.longValue() >= REFRESH_MILLIS;
    }

    public static synchronized void clear() {
        BY_CONVERSATION.clear();
        ASKED_AT.clear();
        ANSWERED_AT.clear();
        ASKED_AS.clear();
    }
}
