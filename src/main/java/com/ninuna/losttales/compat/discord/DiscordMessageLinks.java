package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.chat.server.ChatHistory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Bounded like ChatHistory. Webhooks aren't saved, so a restored copy finds its webhook again in
// its channel's links. Used by the server thread and the worker, so everything is synchronized.
final class DiscordMessageLinks {
    static final int MAX_LINKS = ChatHistory.MAX_TOTAL;

    private final LinkedHashMap<Long, List<Copy>> copiesByMessage =
            new LinkedHashMap<Long, List<Copy>>();
    private final LinkedHashMap<String, Long> messageIdByDiscord =
            new LinkedHashMap<String, Long>();
    private long revision;

    static final class Copy {
        final String discordId;
        final String destination;
        final String webhookUrl;
        final String header;
        final String channelLinkId;

        Copy(String discordId, String destination, String webhookUrl,
             String header, String channelLinkId) {
            this.discordId = discordId;
            this.destination = destination == null ? "" : destination;
            this.webhookUrl = webhookUrl == null ? "" : webhookUrl;
            this.header = header == null ? "" : header;
            this.channelLinkId = channelLinkId == null ? "" : channelLinkId;
        }
    }

    static final class SavedLink {
        final long messageId;
        final List<SavedCopy> copies;

        SavedLink(long messageId, List<SavedCopy> copies) {
            this.messageId = messageId;
            this.copies = copies == null ? Collections.<SavedCopy>emptyList()
                    : Collections.unmodifiableList(new ArrayList<SavedCopy>(copies));
        }
    }

    // Holds no webhook URL, since that's a credential.
    static final class SavedCopy {
        final String discordId;
        final String destination;
        final String channelLinkId;
        final String header;

        SavedCopy(String discordId, String destination, String channelLinkId,
                  String header) {
            this.discordId = discordId == null ? "" : discordId;
            this.destination = destination == null ? "" : destination;
            this.channelLinkId = channelLinkId == null ? "" : channelLinkId;
            this.header = header == null ? "" : header;
        }
    }

    static final class Snapshot {
        final List<SavedLink> links;
        final long revision;

        Snapshot(List<SavedLink> links, long revision) {
            this.links = Collections.unmodifiableList(links);
            this.revision = revision;
        }
    }

    interface MessageIndex {
        boolean holds(long messageId);
    }

    synchronized void link(long messageId, String discordId, String header,
                           String destination, String webhookUrl) {
        link(messageId, discordId, header, destination, webhookUrl, "");
    }

    synchronized void link(long messageId, String discordId, String header,
                           String destination, String webhookUrl,
                           String channelLinkId) {
        if (!ChatMessageIds.isServerId(messageId) || discordId == null
                || discordId.length() == 0) {
            return;
        }
        Long key = Long.valueOf(messageId);
        List<Copy> copies = this.copiesByMessage.remove(key);
        if (copies == null) {
            copies = new ArrayList<Copy>(2);
        }
        Copy replacement = new Copy(discordId, destination, webhookUrl, header,
                channelLinkId);
        for (Iterator<Copy> held = copies.iterator(); held.hasNext();) {
            Copy copy = held.next();
            if (copy.destination.equals(replacement.destination)) {
                held.remove();
                this.messageIdByDiscord.remove(copy.discordId);
            }
        }
        copies.add(replacement);
        this.copiesByMessage.put(key, copies);
        this.messageIdByDiscord.put(discordId, key);
        this.revision++;
        trimToBound();
    }

    private void trimToBound() {
        while (this.copiesByMessage.size() > MAX_LINKS) {
            Iterator<Map.Entry<Long, List<Copy>>> oldest =
                    this.copiesByMessage.entrySet().iterator();
            Map.Entry<Long, List<Copy>> entry = oldest.next();
            oldest.remove();
            for (Copy copy : entry.getValue()) {
                this.messageIdByDiscord.remove(copy.discordId);
            }
        }
    }

    synchronized String discordIdOf(long messageId, String destination) {
        List<Copy> copies = this.copiesByMessage.get(Long.valueOf(messageId));
        if (copies == null || destination == null) {
            return "";
        }
        for (Copy copy : copies) {
            if (copy.destination.equals(destination)) {
                return copy.discordId;
            }
        }
        return "";
    }

    synchronized boolean hasCopyIn(long messageId, String destination) {
        return discordIdOf(messageId, destination).length() > 0;
    }

    synchronized List<Copy> copiesOf(long messageId) {
        List<Copy> copies = this.copiesByMessage.get(Long.valueOf(messageId));
        return copies == null ? Collections.<Copy>emptyList()
                : Collections.unmodifiableList(new ArrayList<Copy>(copies));
    }

    synchronized long messageIdOf(String discordId) {
        Long messageId = discordId == null ? null
                : this.messageIdByDiscord.get(discordId);
        return messageId == null ? ChatMessageIds.NONE
                : messageId.longValue();
    }

    synchronized long revision() {
        return this.revision;
    }

    synchronized Snapshot snapshot() {
        List<SavedLink> saved = new ArrayList<SavedLink>(this.copiesByMessage.size());
        for (Map.Entry<Long, List<Copy>> entry : this.copiesByMessage.entrySet()) {
            List<SavedCopy> copies = new ArrayList<SavedCopy>(entry.getValue().size());
            for (Copy copy : entry.getValue()) {
                if (copy.destination.startsWith(DiscordMessageLinkNbtCodec.CHANNEL_PREFIX)) {
                    copies.add(new SavedCopy(copy.discordId, copy.destination,
                            copy.channelLinkId, copy.header));
                }
            }
            if (!copies.isEmpty()) {
                saved.add(new SavedLink(entry.getKey().longValue(), copies));
            }
        }
        return new Snapshot(saved, this.revision);
    }

    synchronized int restore(List<SavedLink> saved, MessageIndex index) {
        this.copiesByMessage.clear();
        this.messageIdByDiscord.clear();
        this.revision++;
        if (saved == null || index == null) {
            return 0;
        }
        for (SavedLink link : saved) {
            if (link == null || !ChatMessageIds.isServerId(link.messageId)
                    || !index.holds(link.messageId)) {
                continue;
            }
            Long key = Long.valueOf(link.messageId);
            if (this.copiesByMessage.containsKey(key)) {
                continue;
            }
            List<Copy> copies = new ArrayList<Copy>(link.copies.size());
            for (SavedCopy copy : link.copies) {
                if (copy.discordId.length() == 0
                        || this.messageIdByDiscord.containsKey(copy.discordId)
                        || holdsDestination(copies, copy.destination)) {
                    continue;
                }
                copies.add(new Copy(copy.discordId, copy.destination, "",
                        copy.header, copy.channelLinkId));
                this.messageIdByDiscord.put(copy.discordId, key);
            }
            if (!copies.isEmpty()) {
                this.copiesByMessage.put(key, copies);
            }
        }
        trimToBound();
        return this.copiesByMessage.size();
    }

    private static boolean holdsDestination(List<Copy> copies, String destination) {
        for (Copy copy : copies) {
            if (copy.destination.equals(destination)) {
                return true;
            }
        }
        return false;
    }

    synchronized List<String> discordLinesIn(String destination) {
        List<String> ids = new ArrayList<String>();
        if (destination == null) {
            return ids;
        }
        for (List<Copy> copies : this.copiesByMessage.values()) {
            for (Copy copy : copies) {
                if (copy.channelLinkId.length() == 0 && copy.webhookUrl.length() == 0
                        && copy.destination.equals(destination)) {
                    ids.add(copy.discordId);
                }
            }
        }
        return ids;
    }
}
