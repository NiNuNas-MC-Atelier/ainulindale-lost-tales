package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.chat.ChatConsoleEvent;
import com.ninuna.losttales.chat.ChatReactionSummary;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ChatConsoleStream {
    public static final int MAX_EVENTS = 500;
    public static final int MAX_REPLAY = 200;

    private static final LinkedHashMap<Long, ChatConsoleEvent> EVENTS =
            new LinkedHashMap<Long, ChatConsoleEvent>();
    private static final Map<Long, ChatReactions> REACTIONS =
            new HashMap<Long, ChatReactions>();

    private ChatConsoleStream() {}

    public static synchronized void record(ChatConsoleEvent event) {
        if (event == null) {
            return;
        }
        EVENTS.put(Long.valueOf(event.getId()), event);
        trim();
        ChatHistory.changed();
    }

    public static synchronized int restore(Collection<ChatConsoleEvent> events,
                                           Map<Long, ChatReactions> reactions) {
        int kept = 0;
        long newest = 0L;
        if (events != null) {
            List<ChatConsoleEvent> ordered = new ArrayList<ChatConsoleEvent>();
            for (ChatConsoleEvent event : events) {
                if (event != null && event.getId() > 0L) {
                    ordered.add(event);
                }
            }
            Collections.sort(ordered, BY_ID);
            for (ChatConsoleEvent event : ordered) {
                Long id = Long.valueOf(event.getId());
                if (EVENTS.containsKey(id)) {
                    continue;
                }
                EVENTS.put(id, event);
                ChatReactions saved = reactions == null ? null : reactions.get(id);
                if (saved != null && !saved.isEmpty()) {
                    REACTIONS.put(id, saved);
                }
                kept++;
                newest = Math.max(newest, id.longValue());
            }
            trim();
        }
        ChatMessageIdAllocator.seed(newest);
        return kept;
    }

    public static synchronized List<ChatConsoleEvent> snapshot() {
        return new ArrayList<ChatConsoleEvent>(EVENTS.values());
    }

    public static synchronized Map<Long, ChatReactions> reactionsSnapshot() {
        Map<Long, ChatReactions> copies = new HashMap<Long, ChatReactions>();
        for (Map.Entry<Long, ChatReactions> kept : REACTIONS.entrySet()) {
            ChatReactions copy = new ChatReactions();
            for (Map.Entry<String, Map<UUID, String>> kind
                    : kept.getValue().snapshot().entrySet()) {
                for (Map.Entry<UUID, String> reactor : kind.getValue().entrySet()) {
                    copy.restore(kind.getKey(), reactor.getKey(), reactor.getValue(),
                            kept.getValue().originOf(kind.getKey(), reactor.getKey()));
                }
            }
            copies.put(kept.getKey(), copy);
        }
        return copies;
    }

    public static synchronized ChatConsoleEvent find(long id) {
        return EVENTS.get(Long.valueOf(id));
    }

    public static synchronized boolean react(long id, UUID reactor, String name,
                                             String emoji, boolean add) {
        Long key = Long.valueOf(id);
        if (!EVENTS.containsKey(key)) {
            return false;
        }
        ChatReactions reactions = REACTIONS.get(key);
        if (reactions == null) {
            reactions = new ChatReactions();
        }
        if (!reactions.set(emoji, reactor, name, add)) {
            return false;
        }
        if (reactions.isEmpty()) {
            REACTIONS.remove(key);
        } else {
            REACTIONS.put(key, reactions);
        }
        ChatHistory.changed();
        return true;
    }

    public static synchronized ChatReactionSummary reactionsFor(long id, UUID viewer) {
        ChatReactions reactions = REACTIONS.get(Long.valueOf(id));
        return reactions == null ? ChatReactionSummary.EMPTY
                : reactions.summaryFor(viewer == null ? Collections.<UUID>emptySet()
                        : Collections.singleton(viewer));
    }

    private static void trim() {
        while (EVENTS.size() > MAX_EVENTS) {
            Iterator<Long> oldest = EVENTS.keySet().iterator();
            REACTIONS.remove(oldest.next());
            oldest.remove();
        }
    }

    private static final Comparator<ChatConsoleEvent> BY_ID =
            new Comparator<ChatConsoleEvent>() {
                @Override
                public int compare(ChatConsoleEvent left, ChatConsoleEvent right) {
                    return left.getId() < right.getId() ? -1
                            : left.getId() > right.getId() ? 1 : 0;
                }
            };

    public static synchronized List<ChatConsoleEvent> replay(long sinceId) {
        List<ChatConsoleEvent> all = new ArrayList<ChatConsoleEvent>(EVENTS.values());
        List<ChatConsoleEvent> newest = new ArrayList<ChatConsoleEvent>();
        for (int index = all.size() - 1; index >= 0
                && newest.size() < MAX_REPLAY; index--) {
            if (all.get(index).getId() > sinceId) {
                newest.add(all.get(index));
            }
        }
        Collections.reverse(newest);
        return newest;
    }

    public static synchronized void clear() {
        EVENTS.clear();
        REACTIONS.clear();
    }
}
