package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.chat.emoji.ChatForeignEmoji;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Reactions made while the connection is down are missed, so the newest page of each channel is
// read once when it's back. Bounded to stay within Discord's rate limits.
final class DiscordReturnCheck {
    static final int MAX_FIXES = 20;

    static final class Fix {
        final String channelId;
        final String messageId;
        final String key;
        final String customId;
        final String pathForm;
        final boolean burst;
        final boolean alone;
        final long heardMark;

        Fix(String channelId, String messageId, String key, String customId,
            String pathForm, boolean burst, boolean alone, long heardMark) {
            this.channelId = channelId;
            this.messageId = messageId;
            this.key = key == null ? "" : key;
            this.customId = customId == null ? "" : customId;
            this.pathForm = pathForm == null ? "" : pathForm;
            this.burst = burst;
            this.alone = alone;
            this.heardMark = heardMark;
        }

        boolean reads() {
            return this.pathForm.length() > 0;
        }
    }

    private final Deque<String> channels;
    private final Deque<Fix> fixes = new ArrayDeque<Fix>();
    private int offered;

    DiscordReturnCheck(Collection<String> channelIds) {
        this.channels = new ArrayDeque<String>(channelIds == null
                ? Collections.<String>emptyList() : channelIds);
    }

    String nextChannel() {
        return this.channels.poll();
    }

    void readAgain(String channelId) {
        if (channelId != null) {
            this.channels.addFirst(channelId);
        }
    }

    boolean offer(Fix fix) {
        if (fix == null || this.offered >= MAX_FIXES) {
            return false;
        }
        this.offered++;
        this.fixes.add(fix);
        return true;
    }

    Fix peekFix() {
        return this.fixes.peek();
    }

    Fix pollFix() {
        return this.fixes.poll();
    }

    boolean isDone() {
        return this.fixes.isEmpty() && this.channels.isEmpty();
    }

    static List<Fix> fixesFor(String channelId, String messageId,
                              List<DiscordJson.ReactionCount> onDiscord,
                              Map<String, Integer> inGame, long heardMark) {
        List<DiscordJson.ReactionCount> counted = onDiscord == null
                ? Collections.<DiscordJson.ReactionCount>emptyList() : onDiscord;
        List<String> keyOf = new ArrayList<String>(counted.size());
        List<List<String>> heldUnder = new ArrayList<List<String>>(counted.size());
        Map<String, Integer> claims = new HashMap<String, Integer>();
        for (DiscordJson.ReactionCount count : counted) {
            String key = count.reactionKey();
            List<String> keys = keysOf(count.emojiId, key, inGame);
            keyOf.add(key);
            heldUnder.add(keys);
            Set<String> claimed = new HashSet<String>(keys);
            if (keys.isEmpty() && key != null) {
                claimed.add(key);
            }
            for (String each : claimed) {
                Integer before = claims.get(each);
                claims.put(each, Integer.valueOf(before == null ? 1 : before.intValue() + 1));
            }
        }
        List<Fix> fixes = new ArrayList<Fix>();
        for (int index = 0; index < counted.size(); index++) {
            DiscordJson.ReactionCount count = counted.get(index);
            String key = keyOf.get(index);
            List<String> keys = heldUnder.get(index);
            if (key == null && keys.isEmpty()) {
                continue;
            }
            boolean alone = true;
            for (String each : keys.isEmpty() ? Collections.singletonList(key) : keys) {
                if (claims.get(each).intValue() > 1) {
                    alone = false;
                }
            }
            int held = 0;
            for (String each : keys) {
                held += countOf(inGame, each);
            }
            int members = alone ? count.members : sharedMembers(counted, heldUnder,
                    keyOf, keys.isEmpty() ? Collections.singletonList(key) : keys);
            if (held == members) {
                continue;
            }
            String form = count.members > 0 ? count.pathForm() : "";
            if (form.length() == 0 && (count.members > 0 || !alone)) {
                continue;
            }
            fixes.add(new Fix(channelId, messageId,
                    key != null ? key : keys.get(0), count.emojiId, form,
                    count.burst, alone, heardMark));
        }
        if (inGame != null) {
            for (Map.Entry<String, Integer> kind : inGame.entrySet()) {
                if (!claims.containsKey(kind.getKey()) && kind.getValue() != null
                        && kind.getValue().intValue() > 0) {
                    fixes.add(new Fix(channelId, messageId, kind.getKey(),
                            customIdOf(kind.getKey()), "", false, true, heardMark));
                }
            }
        }
        return fixes;
    }

    private static int sharedMembers(List<DiscordJson.ReactionCount> counted,
                                     List<List<String>> heldUnder, List<String> keyOf,
                                     List<String> keys) {
        int members = 0;
        for (int index = 0; index < counted.size(); index++) {
            List<String> under = heldUnder.get(index).isEmpty() && keyOf.get(index) != null
                    ? Collections.singletonList(keyOf.get(index)) : heldUnder.get(index);
            for (String each : under) {
                if (keys.contains(each)) {
                    members += counted.get(index).members;
                    break;
                }
            }
        }
        return members;
    }

    private static List<String> keysOf(String customId, String key,
                                       Map<String, Integer> inGame) {
        List<String> keys = new ArrayList<String>(1);
        if (inGame != null && ChatForeignEmoji.isCustomId(customId)) {
            for (String held : inGame.keySet()) {
                if (customId.equals(customIdOf(held))) {
                    keys.add(held);
                }
            }
        }
        if (keys.isEmpty() && key != null && inGame != null && inGame.containsKey(key)) {
            keys.add(key);
        }
        return keys;
    }

    private static int countOf(Map<String, Integer> inGame, String key) {
        Integer count = inGame == null ? null : inGame.get(key);
        return count == null ? 0 : count.intValue();
    }

    private static String customIdOf(String key) {
        return ChatForeignEmoji.isCustom(key)
                ? key.substring(key.indexOf(':') + 1) : "";
    }
}
