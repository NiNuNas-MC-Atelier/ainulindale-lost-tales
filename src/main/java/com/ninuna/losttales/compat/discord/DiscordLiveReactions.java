package com.ninuna.losttales.compat.discord;

import java.util.ArrayDeque;
import java.util.Map;

// A read from Discord can be older than a reaction we heard in the meantime, so the heard one wins.
// One lock covers noting and queueing, so nothing heard gets lost.
final class DiscordLiveReactions {
    static final int MAX_HEARD = 256;

    enum Change { ADDED, REMOVED, EMOJI_CLEARED, ALL_CLEARED }

    private static final class Heard {
        final long number;
        final Change change;
        final String messageId;
        final String key;
        final String customId;
        final String userId;
        final String name;

        Heard(long number, Change change, String messageId, String key,
              String customId, String userId, String name) {
            this.number = number;
            this.change = change;
            this.messageId = messageId == null ? "" : messageId;
            this.key = key == null ? "" : key;
            this.customId = customId == null ? "" : customId;
            this.userId = userId == null ? "" : userId;
            this.name = name == null ? "" : name;
        }
    }

    private final ArrayDeque<Heard> heard = new ArrayDeque<Heard>();
    private long count;

    synchronized long mark() {
        return this.count;
    }

    synchronized void heard(Change change, String messageId, String key,
                            String customId, String userId, String name) {
        if (change == null) {
            return;
        }
        this.count++;
        this.heard.addLast(new Heard(this.count, change, messageId, key, customId,
                userId, name));
        while (this.heard.size() > MAX_HEARD) {
            this.heard.removeFirst();
        }
    }

    synchronized boolean overlay(long mark, String messageId, String key,
                                 String customId, Map<String, String> listed) {
        long oldest = this.heard.isEmpty() ? this.count + 1L
                : this.heard.peekFirst().number;
        if (mark < this.count && mark + 1L < oldest) {
            return false;
        }
        String wantedKey = key == null ? "" : key;
        String wantedId = customId == null ? "" : customId;
        for (Heard reaction : this.heard) {
            if (reaction.number <= mark || !reaction.messageId.equals(messageId)) {
                continue;
            }
            if (reaction.change == Change.ALL_CLEARED) {
                listed.clear();
                continue;
            }
            boolean same = wantedId.length() > 0 ? wantedId.equals(reaction.customId)
                    : wantedKey.length() > 0 && wantedKey.equals(reaction.key);
            if (!same) {
                continue;
            }
            if (reaction.change == Change.EMOJI_CLEARED) {
                listed.clear();
            } else if (reaction.change == Change.ADDED) {
                listed.put(reaction.userId, reaction.name);
            } else {
                listed.remove(reaction.userId);
            }
        }
        return true;
    }

    synchronized void clear() {
        this.heard.clear();
    }
}
