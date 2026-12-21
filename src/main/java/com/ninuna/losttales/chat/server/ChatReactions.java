package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.chat.ChatReactionSummary;
import com.ninuna.losttales.chat.ChatUnseenVoice;
import com.ninuna.losttales.chat.emoji.ChatForeignEmoji;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class ChatReactions {
    public static final int MAX_KINDS = ChatReactionSummary.MAX_KINDS;
    public static final int MAX_REACTORS = 100;
    public static final int MAX_PER_PLAYER = MAX_KINDS;

    private final LinkedHashMap<String, LinkedHashMap<UUID, String>> byEmoji =
            new LinkedHashMap<String, LinkedHashMap<UUID, String>>();
    private final Map<String, Map<UUID, String>> origins =
            new HashMap<String, Map<UUID, String>>();
    private Set<String> renamedOnRestore;
    private final Map<String, Set<UUID>> unseen = new HashMap<String, Set<UUID>>();

    public boolean set(String emoji, UUID reactor, String name, boolean add) {
        return set(emoji, reactor, name, "", add);
    }

    public boolean set(String emoji, UUID reactor, String name, String origin,
                       boolean add) {
        return set(emoji, reactor, name, origin, add, false);
    }

    public boolean set(String emoji, UUID reactor, String name, String origin,
                       boolean add, boolean asUnseenVoice) {
        if (emoji == null || reactor == null
                || !ChatForeignEmoji.isReactionKey(emoji)) {
            return false;
        }
        LinkedHashMap<UUID, String> reactors = this.byEmoji.get(emoji);
        if (!add) {
            if (reactors == null || reactors.remove(reactor) == null) {
                return false;
            }
            forgetOrigin(emoji, reactor);
            forgetUnseen(emoji, reactor);
            if (reactors.isEmpty()) {
                this.byEmoji.remove(emoji);
            }
            return true;
        }
        if (reactors == null && ChatForeignEmoji.isForeign(emoji)
                && !LostTalesChatMessagePacket.isDiscordSender(reactor)) {
            return false;
        }
        if (!put(emoji, reactors, reactor, name, origin)) {
            return false;
        }
        if (asUnseenVoice) {
            markUnseen(emoji, reactor);
        }
        return true;
    }

    private void markUnseen(String emoji, UUID reactor) {
        Set<UUID> reactors = this.unseen.get(emoji);
        if (reactors == null) {
            reactors = new HashSet<UUID>();
            this.unseen.put(emoji, reactors);
        }
        reactors.add(reactor);
    }

    private void forgetUnseen(String emoji, UUID reactor) {
        Set<UUID> reactors = this.unseen.get(emoji);
        if (reactors != null) {
            reactors.remove(reactor);
            if (reactors.isEmpty()) {
                this.unseen.remove(emoji);
            }
        }
    }

    public boolean isUnseen(String emoji, UUID reactor) {
        Set<UUID> reactors = this.unseen.get(emoji);
        return reactors != null && reactors.contains(reactor);
    }

    boolean restoreUnseen(String emoji, UUID reactor) {
        String key = ChatForeignEmoji.restoredKey(emoji);
        LinkedHashMap<UUID, String> reactors = key == null ? null
                : this.byEmoji.get(key);
        if (reactors == null || !reactors.containsKey(reactor)) {
            return false;
        }
        markUnseen(key, reactor);
        return true;
    }

    boolean restore(String emoji, UUID reactor, String name, String origin) {
        String key = ChatForeignEmoji.restoredKey(emoji);
        if (key == null || reactor == null) {
            return false;
        }
        LinkedHashMap<UUID, String> reactors = this.byEmoji.get(key);
        if (!key.equals(emoji)) {
            if (this.renamedOnRestore == null) {
                this.renamedOnRestore = new HashSet<String>();
            }
            this.renamedOnRestore.add(key);
        }
        if (reactors != null && reactors.containsKey(reactor)
                && this.renamedOnRestore != null
                && this.renamedOnRestore.contains(key)) {
            return true;
        }
        return put(key, reactors, reactor, name, origin);
    }

    boolean renamedOnRestore() {
        return this.renamedOnRestore != null;
    }

    public List<String> customKeysOf(String id) {
        if (!ChatForeignEmoji.isCustomId(id)) {
            return Collections.emptyList();
        }
        String suffix = ":" + id;
        List<String> keys = null;
        for (String emoji : this.byEmoji.keySet()) {
            if (emoji.endsWith(suffix) && ChatForeignEmoji.isCustom(emoji)) {
                if (keys == null) {
                    keys = new ArrayList<String>(1);
                }
                keys.add(emoji);
            }
        }
        return keys == null ? Collections.<String>emptyList() : keys;
    }

    public String discordKeyOf(String emoji, String customId, UUID reactor,
                               boolean add) {
        String first = null;
        for (String key : customKeysOf(customId)) {
            if (reactor != null && this.byEmoji.get(key).containsKey(reactor)) {
                return key;
            }
            if (first == null) {
                first = key;
            }
        }
        return add && first != null ? first : emoji;
    }

    private static String customIdOf(String key) {
        return ChatForeignEmoji.isCustom(key)
                ? key.substring(key.indexOf(':') + 1) : null;
    }

    private boolean put(String emoji, LinkedHashMap<UUID, String> reactors,
                        UUID reactor, String name, String origin) {
        if (reactors != null && reactors.containsKey(reactor)) {
            return false;
        }
        if (total() >= MAX_REACTORS
                || (reactors == null && this.byEmoji.size() >= MAX_KINDS)) {
            return false;
        }
        if (reactors == null) {
            reactors = new LinkedHashMap<UUID, String>();
            this.byEmoji.put(emoji, reactors);
        }
        reactors.put(reactor, shown(name));
        if (origin != null && origin.length() > 0) {
            Map<UUID, String> byReactor = this.origins.get(emoji);
            if (byReactor == null) {
                byReactor = new HashMap<UUID, String>();
                this.origins.put(emoji, byReactor);
            }
            byReactor.put(reactor, origin);
        }
        return true;
    }

    private boolean clearKey(String emoji, String channel) {
        boolean changed = false;
        Iterator<Map.Entry<String, LinkedHashMap<UUID, String>>> kinds =
                this.byEmoji.entrySet().iterator();
        while (kinds.hasNext()) {
            Map.Entry<String, LinkedHashMap<UUID, String>> kind = kinds.next();
            if (emoji != null && !emoji.equals(kind.getKey())) {
                continue;
            }
            Iterator<UUID> reactors = kind.getValue().keySet().iterator();
            while (reactors.hasNext()) {
                UUID reactor = reactors.next();
                if (LostTalesChatMessagePacket.isDiscordSender(reactor)
                        && madeIn(kind.getKey(), reactor, channel)) {
                    reactors.remove();
                    forgetOrigin(kind.getKey(), reactor);
                    changed = true;
                }
            }
            if (kind.getValue().isEmpty()) {
                kinds.remove();
            }
        }
        return changed;
    }

    public boolean clearDiscord(String emoji, String customId, String channel) {
        List<String> keys = customKeysOf(customId);
        if (keys.isEmpty()) {
            if (emoji == null && ChatForeignEmoji.isCustomId(customId)) {
                return false;
            }
            return clearKey(emoji, channel);
        }
        boolean changed = false;
        for (String key : keys) {
            if (clearKey(key, channel)) {
                changed = true;
            }
        }
        return changed;
    }

    public boolean setDiscord(String emoji, String customId, String channel,
                              Map<UUID, String> listed, Set<UUID> refused,
                              boolean complete) {
        if (channel == null || channel.length() == 0 || listed == null) {
            return false;
        }
        boolean changed = false;
        for (Map.Entry<UUID, String> member : listed.entrySet()) {
            UUID reactor = member.getKey();
            if (reactor == null || !LostTalesChatMessagePacket.isDiscordSender(reactor)
                    || (refused != null && refused.contains(reactor))) {
                continue;
            }
            String key = discordKeyOf(emoji, customId, reactor, true);
            LinkedHashMap<UUID, String> reactors = key == null ? null
                    : this.byEmoji.get(key);
            if (key != null && (reactors == null || !reactors.containsKey(reactor))
                    && set(key, reactor, member.getValue(), channel, true)) {
                changed = true;
            }
        }
        if (!complete) {
            return changed;
        }
        List<String> keys = customKeysOf(customId);
        if (keys.isEmpty() && emoji != null) {
            keys = Collections.singletonList(emoji);
        }
        for (String key : keys) {
            LinkedHashMap<UUID, String> reactors = this.byEmoji.get(key);
            if (reactors == null) {
                continue;
            }
            for (UUID reactor : new ArrayList<UUID>(reactors.keySet())) {
                if (LostTalesChatMessagePacket.isDiscordSender(reactor)
                        && channel.equals(originOf(key, reactor))
                        && !listed.containsKey(reactor)
                        && set(key, reactor, "", channel, false)) {
                    changed = true;
                }
            }
        }
        return changed;
    }

    public Map<String, Integer> discordCountsIn(String channel) {
        Map<String, Integer> counts = new LinkedHashMap<String, Integer>();
        if (channel == null || channel.length() == 0) {
            return counts;
        }
        for (Map.Entry<String, LinkedHashMap<UUID, String>> kind
                : this.byEmoji.entrySet()) {
            int made = 0;
            for (UUID reactor : kind.getValue().keySet()) {
                if (LostTalesChatMessagePacket.isDiscordSender(reactor)
                        && channel.equals(originOf(kind.getKey(), reactor))) {
                    made++;
                }
            }
            if (made > 0) {
                counts.put(kind.getKey(), Integer.valueOf(made));
            }
        }
        return counts;
    }

    public Stand standOf(String emoji) {
        if (emoji == null) {
            return Stand.NOBODY;
        }
        String customId = customIdOf(emoji);
        List<String> keys = customId == null
                ? Collections.singletonList(emoji) : customKeysOf(customId);
        boolean players = false;
        Set<String> channels = new HashSet<String>();
        for (String key : keys) {
            LinkedHashMap<UUID, String> reactors = this.byEmoji.get(key);
            if (reactors == null) {
                continue;
            }
            for (UUID reactor : reactors.keySet()) {
                if (LostTalesChatMessagePacket.isDiscordSender(reactor)) {
                    channels.add(originOf(key, reactor));
                } else {
                    players = true;
                }
            }
        }
        return new Stand(players, channels);
    }

    public String originOf(String emoji, UUID reactor) {
        Map<UUID, String> byReactor = this.origins.get(emoji);
        String origin = byReactor == null ? null : byReactor.get(reactor);
        return origin == null ? "" : origin;
    }

    public List<String> emoji() {
        return new ArrayList<String>(this.byEmoji.keySet());
    }

    private boolean madeIn(String emoji, UUID reactor, String channel) {
        String origin = originOf(emoji, reactor);
        return origin.length() == 0 || origin.equals(channel);
    }

    private void forgetOrigin(String emoji, UUID reactor) {
        Map<UUID, String> byReactor = this.origins.get(emoji);
        if (byReactor != null && byReactor.remove(reactor) != null
                && byReactor.isEmpty()) {
            this.origins.remove(emoji);
        }
    }

    public static final class Stand {
        public static final Stand NOBODY =
                new Stand(false, Collections.<String>emptySet());

        private final boolean players;
        private final Set<String> channels;

        Stand(boolean players, Set<String> channels) {
            this.players = players;
            this.channels = Collections.unmodifiableSet(
                    new HashSet<String>(channels));
        }

        public boolean players() {
            return this.players;
        }

        public boolean standsFor(String discordChannelId) {
            if (this.players) {
                return true;
            }
            for (String channel : this.channels) {
                if (!channel.equals(discordChannelId)) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Stand)) {
                return false;
            }
            Stand stand = (Stand) other;
            return this.players == stand.players
                    && this.channels.equals(stand.channels);
        }

        @Override
        public int hashCode() {
            return (this.players ? 31 : 0) + this.channels.hashCode();
        }
    }

    public boolean isEmpty() {
        return this.byEmoji.isEmpty();
    }

    public int total() {
        int total = 0;
        for (LinkedHashMap<UUID, String> reactors : this.byEmoji.values()) {
            total += reactors.size();
        }
        return total;
    }

    public int countBy(Set<UUID> reactors) {
        int count = 0;
        for (LinkedHashMap<UUID, String> made : this.byEmoji.values()) {
            for (UUID reactor : made.keySet()) {
                if (reactors.contains(reactor)) {
                    count++;
                }
            }
        }
        return count;
    }

    public ChatReactionSummary summaryFor(Set<UUID> viewerIds) {
        return summaryFor(viewerIds, false);
    }

    public ChatReactionSummary summaryFor(Set<UUID> viewerIds,
                                          boolean revealsUnseen) {
        if (this.byEmoji.isEmpty()) {
            return ChatReactionSummary.EMPTY;
        }
        List<ChatReactionSummary.Reaction> reactions =
                new ArrayList<ChatReactionSummary.Reaction>(this.byEmoji.size());
        for (Map.Entry<String, LinkedHashMap<UUID, String>> kind
                : this.byEmoji.entrySet()) {
            List<String> names = new ArrayList<String>();
            for (Map.Entry<UUID, String> reactor : kind.getValue().entrySet()) {
                if (names.size() >= ChatReactionSummary.MAX_NAMES) {
                    break;
                }
                String name = reactor.getValue();
                if (!revealsUnseen && isUnseen(kind.getKey(), reactor.getKey())
                        && (viewerIds == null
                                || !viewerIds.contains(reactor.getKey()))) {
                    name = ChatUnseenVoice.NAME;
                }
                if (name.length() > 0) {
                    names.add(name);
                }
            }
            List<UUID> mine = new ArrayList<UUID>();
            for (UUID reactor : kind.getValue().keySet()) {
                if (viewerIds != null && viewerIds.contains(reactor)
                        && mine.size() < ChatReactionSummary.MAX_MINE) {
                    mine.add(reactor);
                }
            }
            reactions.add(new ChatReactionSummary.Reaction(kind.getKey(),
                    kind.getValue().size(), mine, names));
        }
        return new ChatReactionSummary(reactions);
    }

    public Map<String, Map<UUID, String>> snapshot() {
        Map<String, Map<UUID, String>> copy =
                new LinkedHashMap<String, Map<UUID, String>>();
        for (Map.Entry<String, LinkedHashMap<UUID, String>> kind
                : this.byEmoji.entrySet()) {
            copy.put(kind.getKey(), Collections.unmodifiableMap(
                    new LinkedHashMap<UUID, String>(kind.getValue())));
        }
        return Collections.unmodifiableMap(copy);
    }

    static String shown(String name) {
        String trimmed = name == null ? "" : name.trim();
        return trimmed.length() <= ChatReactionSummary.MAX_NAME_CHARS
                ? trimmed
                : trimmed.substring(0, ChatReactionSummary.MAX_NAME_CHARS);
    }
}
