package com.ninuna.losttales.compat.discord;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

// Kept in the world save, so a restart doesn't spend an edit Discord hasn't given back.
final class DiscordTopicMemory {
    static final int MAX_CHANNELS = 256;

    private final LinkedHashMap<String, DiscordTopicPacing> byChannel =
            new LinkedHashMap<String, DiscordTopicPacing>();
    private final AtomicLong revision = new AtomicLong();

    static final class SavedTopic {
        static final long NO_WRITE = 0L;

        final String channelId;
        final String words;
        final long lastWrite;
        final long writeBefore;

        SavedTopic(String channelId, String words, long lastWrite, long writeBefore) {
            this.channelId = channelId == null ? "" : channelId;
            this.words = words == null ? "" : words;
            this.lastWrite = lastWrite;
            this.writeBefore = writeBefore;
        }
    }

    static final class Snapshot {
        final List<SavedTopic> topics;
        final long revision;

        Snapshot(List<SavedTopic> topics, long revision) {
            this.topics = Collections.unmodifiableList(topics);
            this.revision = revision;
        }
    }

    synchronized DiscordTopicPacing pacingOf(String channelId) {
        String key = channelId == null ? "" : channelId;
        DiscordTopicPacing pacing = this.byChannel.get(key);
        if (pacing == null) {
            pacing = new DiscordTopicPacing(this.revision);
            this.byChannel.put(key, pacing);
        }
        return pacing;
    }

    long revision() {
        return this.revision.get();
    }

    synchronized int restore(List<SavedTopic> saved, long nowMillis) {
        if (saved == null) {
            return 0;
        }
        int taken = 0;
        for (SavedTopic topic : saved) {
            if (topic == null || topic.channelId.length() == 0) {
                continue;
            }
            pacingOf(topic.channelId).restore(topic, nowMillis);
            taken++;
        }
        return taken;
    }

    synchronized Snapshot snapshot() {
        long asOf = this.revision.get();
        List<SavedTopic> topics = new ArrayList<SavedTopic>();
        for (Map.Entry<String, DiscordTopicPacing> entry : this.byChannel.entrySet()) {
            SavedTopic saved = entry.getValue().saved(entry.getKey());
            if (saved != null) {
                topics.add(saved);
            }
        }
        if (topics.size() > MAX_CHANNELS) {
            List<SavedTopic> newest = new ArrayList<SavedTopic>(topics);
            Collections.sort(newest, new Comparator<SavedTopic>() {
                @Override
                public int compare(SavedTopic first, SavedTopic second) {
                    return first.lastWrite < second.lastWrite ? 1
                            : first.lastWrite > second.lastWrite ? -1 : 0;
                }
            });
            List<SavedTopic> kept = newest.subList(0, MAX_CHANNELS);
            topics.retainAll(kept);
        }
        return new Snapshot(topics, asOf);
    }
}
