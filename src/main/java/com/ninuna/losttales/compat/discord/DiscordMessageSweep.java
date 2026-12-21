package com.ninuna.losttales.compat.discord;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Polling only reports new messages, so the newest page is read again to catch edits and deletions.
// Discord ids are snowflakes ordered by time. One thread, no locks.
final class DiscordMessageSweep {
    static final int MAX_TRACKED = 128;

    private final LinkedHashMap<String, String> tracked =
            new LinkedHashMap<String, String>();

    static final class Changes {
        final List<DiscordJson.Message> edited;
        final List<String> deletedIds;

        Changes(List<DiscordJson.Message> edited, List<String> deletedIds) {
            this.edited = edited;
            this.deletedIds = deletedIds;
        }
    }

    boolean isEmpty() {
        return this.tracked.isEmpty();
    }

    void track(DiscordJson.Message message) {
        if (message == null || message.id == null
                || message.id.length() == 0) {
            return;
        }
        this.tracked.put(message.id, message.editedTimestamp);
        trim();
    }

    void track(String discordId, String editedTimestamp) {
        if (discordId == null || discordId.length() == 0) {
            return;
        }
        String stamp = editedTimestamp == null ? "" : editedTimestamp;
        String held = this.tracked.get(discordId);
        if (!this.tracked.containsKey(discordId) || held == null
                || isNewer(stamp, held)) {
            this.tracked.put(discordId, stamp);
            trim();
        }
    }

    static boolean isNewer(String stamp, String than) {
        String left = stamp == null ? "" : stamp;
        String right = than == null ? "" : than;
        return left.compareTo(right) > 0;
    }

    void watch(String discordId) {
        if (discordId == null || discordId.length() == 0
                || this.tracked.containsKey(discordId)) {
            return;
        }
        this.tracked.put(discordId, null);
        trim();
    }

    private void trim() {
        while (this.tracked.size() > MAX_TRACKED) {
            Iterator<String> oldest = this.tracked.keySet().iterator();
            oldest.next();
            oldest.remove();
        }
    }

    Changes apply(List<DiscordJson.Message> page) {
        List<DiscordJson.Message> edited =
                new ArrayList<DiscordJson.Message>();
        List<String> deletedIds = new ArrayList<String>();
        if (page == null || this.tracked.isEmpty()) {
            return new Changes(edited, deletedIds);
        }
        Map<String, DiscordJson.Message> byId =
                new HashMap<String, DiscordJson.Message>();
        for (int index = 0; index < page.size(); index++) {
            DiscordJson.Message message = page.get(index);
            if (message != null) {
                byId.put(message.id, message);
            }
        }
        long oldestId = page.isEmpty() ? 0L
                : snowflake(page.get(0).id);
        List<String> letGo = new ArrayList<String>();
        for (Map.Entry<String, String> entry : this.tracked.entrySet()) {
            DiscordJson.Message found = byId.get(entry.getKey());
            if (found != null) {
                if (entry.getValue() == null) {
                    entry.setValue(found.editedTimestamp);
                } else if (isNewer(found.editedTimestamp, entry.getValue())) {
                    edited.add(found);
                    entry.setValue(found.editedTimestamp);
                }
                continue;
            }
            if (page.isEmpty() || Long.compareUnsigned(
                    snowflake(entry.getKey()), oldestId) >= 0) {
                deletedIds.add(entry.getKey());
            }
            letGo.add(entry.getKey());
        }
        for (int index = 0; index < letGo.size(); index++) {
            this.tracked.remove(letGo.get(index));
        }
        return new Changes(Collections.unmodifiableList(edited),
                Collections.unmodifiableList(deletedIds));
    }

    private static long snowflake(String id) {
        try {
            return Long.parseUnsignedLong(id);
        } catch (NumberFormatException malformed) {
            return 0L;
        }
    }
}
