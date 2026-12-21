package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.chat.ChatChannel;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;

final class ChatHistoryRequesters {
    private ChatHistoryRequesters() {}

    static ChatHistory.Requester reader(UUID accountId) {
        return new ChatHistory.Requester(accountId,
                Collections.<String, Long>emptyMap(), null,
                java.util.Arrays.asList(ChatChannel.values()), null);
    }

    static ChatHistory.Requester oneFaction(UUID accountId, String factionId,
                                            long characterCreatedAt,
                                            UUID fellowshipId,
                                            Collection<ChatChannel> readable) {
        Map<String, Long> owned = factionId == null || factionId.length() == 0
                ? Collections.<String, Long>emptyMap()
                : Collections.singletonMap(factionId,
                        Long.valueOf(characterCreatedAt));
        return new ChatHistory.Requester(accountId, owned, fellowshipId == null
                ? Collections.<UUID, Long>emptyMap()
                : Collections.singletonMap(fellowshipId, Long.valueOf(0L)),
                readable, null);
    }
}
