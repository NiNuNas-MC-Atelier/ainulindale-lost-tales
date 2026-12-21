package com.ninuna.losttales.compat.discord;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

// While the live connection is up nothing re-reads a channel. Once it drops, the sweep watches
// these lines.
final class DiscordHeardLines {
    static final int MAX_PER_CHANNEL = DiscordMessageSweep.MAX_TRACKED;
    static final int MAX_CHANNELS = 256;

    private final Map<String, LinkedHashMap<String, String>> byChannel =
            new HashMap<String, LinkedHashMap<String, String>>();

    synchronized void heard(String channelId, String messageId, String editedTimestamp) {
        if (channelId == null || channelId.length() == 0 || messageId == null
                || messageId.length() == 0) {
            return;
        }
        LinkedHashMap<String, String> lines = this.byChannel.get(channelId);
        if (lines == null) {
            if (this.byChannel.size() >= MAX_CHANNELS) {
                return;
            }
            lines = new LinkedHashMap<String, String>();
            this.byChannel.put(channelId, lines);
        }
        String stamp = editedTimestamp == null ? "" : editedTimestamp;
        String held = lines.get(messageId);
        if (held != null && !DiscordMessageSweep.isNewer(stamp, held)) {
            return;
        }
        lines.put(messageId, stamp);
        Iterator<String> oldest = lines.keySet().iterator();
        while (lines.size() > MAX_PER_CHANNEL) {
            oldest.next();
            oldest.remove();
        }
    }

    synchronized void forget(String channelId, String messageId) {
        LinkedHashMap<String, String> lines = channelId == null ? null
                : this.byChannel.get(channelId);
        if (lines != null && messageId != null) {
            lines.remove(messageId);
            if (lines.isEmpty()) {
                this.byChannel.remove(channelId);
            }
        }
    }

    synchronized Map<String, String> linesIn(String channelId) {
        LinkedHashMap<String, String> lines = channelId == null ? null
                : this.byChannel.get(channelId);
        return lines == null ? Collections.<String, String>emptyMap()
                : new LinkedHashMap<String, String>(lines);
    }

    synchronized void keepOnly(Collection<String> channelIds) {
        Set<String> kept = channelIds == null ? Collections.<String>emptySet()
                : new HashSet<String>(channelIds);
        this.byChannel.keySet().retainAll(kept);
    }

    synchronized void clear() {
        this.byChannel.clear();
    }
}
