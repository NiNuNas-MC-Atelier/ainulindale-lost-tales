package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.chat.ChatPresence;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// A player only hears about members who can see a channel linked to something they can read. At
// most #MAX_PER_STEP members per step, so a big server doesn't arrive all at once.
final class DiscordMemberStatuses {
    static final int MAX_PER_STEP = 512;

    interface Source {
        Set<String> usersSeeing(List<String> channelIds);

        ChatPresence statusOf(String userId);

        String lineOf(String userId);
    }

    static final class Shown {
        final ChatPresence status;
        final String line;

        Shown(ChatPresence status, String line) {
            this.status = status;
            this.line = line == null ? "" : line;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Shown)) {
                return false;
            }
            Shown shown = (Shown)other;
            return this.status == shown.status && this.line.equals(shown.line);
        }

        @Override
        public int hashCode() {
            return 31 * (this.status == null ? 0 : this.status.hashCode())
                    + this.line.hashCode();
        }
    }

    private static final class Told {
        List<String> channels;
        final Map<String, Shown> members = new HashMap<String, Shown>();
        boolean behind = true;
    }

    private final Map<UUID, Told> told = new HashMap<UUID, Told>();

    Map<UUID, Map<String, Shown>> step(Map<UUID, List<String>> players,
                                       Collection<String> changed,
                                       boolean seeingChanged, Source source) {
        this.told.keySet().retainAll(players.keySet());
        if (seeingChanged) {
            for (Told state : this.told.values()) {
                state.behind = true;
            }
        }
        Map<List<String>, Set<String>> seeingByChannels =
                new HashMap<List<String>, Set<String>>();
        Map<UUID, Map<String, Shown>> sends = new LinkedHashMap<UUID, Map<String, Shown>>();
        for (Map.Entry<UUID, List<String>> player : players.entrySet()) {
            Told state = this.told.get(player.getKey());
            if (state == null) {
                state = new Told();
                this.told.put(player.getKey(), state);
            }
            if (!player.getValue().equals(state.channels)) {
                state.channels = new ArrayList<String>(player.getValue());
                state.behind = true;
            }
            Set<String> seeing = seeingByChannels.get(state.channels);
            if (seeing == null) {
                seeing = source.usersSeeing(state.channels);
                seeingByChannels.put(state.channels, seeing);
            }
            Map<String, Shown> send = state.behind
                    ? everything(state, seeing, source)
                    : changes(state, seeing, changed, source);
            for (Map.Entry<String, Shown> entry : send.entrySet()) {
                if (entry.getValue() == null) {
                    state.members.remove(entry.getKey());
                } else {
                    state.members.put(entry.getKey(), entry.getValue());
                }
            }
            if (!send.isEmpty()) {
                sends.put(player.getKey(), send);
            }
        }
        return sends;
    }

    void forget(UUID playerId) {
        this.told.remove(playerId);
    }

    void clear() {
        this.told.clear();
    }

    private static Shown shownOf(String userId, Source source) {
        ChatPresence status = source.statusOf(userId);
        return status == null ? null : new Shown(status, source.lineOf(userId));
    }

    private static Map<String, Shown> everything(Told state, Set<String> seeing,
                                                 Source source) {
        Map<String, Shown> send = new LinkedHashMap<String, Shown>();
        for (String userId : seeing) {
            Shown shown = shownOf(userId, source);
            if (shown != null && !shown.equals(state.members.get(userId))
                    && !full(send, state)) {
                send.put(userId, shown);
            }
        }
        for (String userId : state.members.keySet()) {
            if ((!seeing.contains(userId) || source.statusOf(userId) == null)
                    && !full(send, state)) {
                send.put(userId, null);
            }
        }
        if (send.size() < MAX_PER_STEP) {
            state.behind = false;
        }
        return send;
    }

    private static Map<String, Shown> changes(Told state, Set<String> seeing,
                                              Collection<String> changed,
                                              Source source) {
        Map<String, Shown> send = new LinkedHashMap<String, Shown>();
        for (String userId : changed) {
            Shown shown = seeing.contains(userId) ? shownOf(userId, source) : null;
            Shown held = state.members.get(userId);
            boolean same = shown == null ? held == null : shown.equals(held);
            if (!same && !full(send, state)) {
                send.put(userId, shown);
            }
        }
        return send;
    }

    private static boolean full(Map<String, Shown> send, Told state) {
        if (send.size() < MAX_PER_STEP) {
            return false;
        }
        state.behind = true;
        return true;
    }
}
