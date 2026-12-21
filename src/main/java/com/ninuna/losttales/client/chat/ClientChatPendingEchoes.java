package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class ClientChatPendingEchoes {
    // Well past any playable round trip. Waiting too little would call a delivered message lost.
    static final long TIMEOUT_MILLIS = 10L * 1000L;
    static final float PENDING_OPACITY = 0.55F;
    private static final int MAX_PENDING = 64;

    private static final LinkedHashMap<Long, Pending> BY_NONCE =
            new LinkedHashMap<Long, Pending>();
    private static final Map<Integer, Long> BY_LINE =
            new HashMap<Integer, Long>();
    private static long lastNonce;

    private ClientChatPendingEchoes() {}

    static synchronized long nextNonce() {
        lastNonce++;
        if (lastNonce == 0L) {
            lastNonce = 1L;
        }
        return lastNonce;
    }

    static synchronized void remember(long nonce, int chatLineId,
                                      LostTalesChatMessagePacket packet,
                                      ConversationPage page, int[] showcaseIds,
                                      long sentAtMillis) {
        if (nonce == 0L || packet == null || page == null) {
            return;
        }
        BY_NONCE.put(Long.valueOf(nonce), new Pending(nonce, chatLineId,
                packet, page, showcaseIds, sentAtMillis));
        BY_LINE.put(Integer.valueOf(chatLineId), Long.valueOf(nonce));
        while (BY_NONCE.size() > MAX_PENDING) {
            Iterator<Map.Entry<Long, Pending>> oldest =
                    BY_NONCE.entrySet().iterator();
            Map.Entry<Long, Pending> entry = oldest.next();
            oldest.remove();
            forgetLine(entry.getValue());
        }
    }

    static synchronized Pending take(long nonce) {
        Pending pending = BY_NONCE.remove(Long.valueOf(nonce));
        if (pending != null) {
            forgetLine(pending);
        }
        return pending;
    }

    static synchronized boolean isPending(int chatLineId) {
        return BY_LINE.containsKey(Integer.valueOf(chatLineId));
    }

    static synchronized List<Pending> expired(long nowMillis) {
        List<Pending> gone = null;
        Iterator<Map.Entry<Long, Pending>> entries =
                BY_NONCE.entrySet().iterator();
        while (entries.hasNext()) {
            Pending pending = entries.next().getValue();
            if (nowMillis - pending.sentAtMillis < TIMEOUT_MILLIS) {
                break;
            }
            entries.remove();
            forgetLine(pending);
            if (gone == null) {
                gone = new ArrayList<Pending>();
            }
            gone.add(pending);
        }
        return gone == null
                ? java.util.Collections.<Pending>emptyList() : gone;
    }

    private static void forgetLine(Pending pending) {
        Long nonce = BY_LINE.get(Integer.valueOf(pending.chatLineId));
        if (nonce != null && nonce.longValue() == pending.nonce) {
            BY_LINE.remove(Integer.valueOf(pending.chatLineId));
        }
    }

    static synchronized void clear() {
        BY_NONCE.clear();
        BY_LINE.clear();
        lastNonce = 0L;
    }

    static final class Pending {
        final long nonce;
        final int chatLineId;
        final LostTalesChatMessagePacket packet;
        final ConversationPage page;
        final int[] showcaseIds;
        final long sentAtMillis;

        private Pending(long nonce, int chatLineId,
                        LostTalesChatMessagePacket packet, ConversationPage page,
                        int[] showcaseIds, long sentAtMillis) {
            this.nonce = nonce;
            this.chatLineId = chatLineId;
            this.packet = packet;
            this.page = page;
            this.showcaseIds = showcaseIds;
            this.sentAtMillis = sentAtMillis;
        }
    }
}
