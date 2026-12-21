package com.ninuna.losttales.chat;

import com.ninuna.losttales.chat.emoji.ChatForeignEmoji;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

public final class ChatReactionSummary {
    public static final int MAX_KINDS = 20;
    public static final int MAX_NAMES = 5;
    public static final int MAX_NAME_CHARS = 32;
    public static final int MAX_NAME_BYTES = MAX_NAME_CHARS * 3;
    public static final int MAX_EMOJI_BYTES = 64;
    public static final int MAX_COUNT = 100000;
    public static final int MAX_MINE = 32;

    public static final ChatReactionSummary EMPTY =
            new ChatReactionSummary(Collections.<Reaction>emptyList());

    private final List<Reaction> reactions;

    public ChatReactionSummary(List<Reaction> reactions) {
        List<Reaction> kept = new ArrayList<Reaction>();
        if (reactions != null) {
            for (Reaction reaction : reactions) {
                if (reaction != null) {
                    kept.add(reaction);
                }
            }
        }
        if (kept.size() > MAX_KINDS) {
            throw new IllegalArgumentException("too many reactions");
        }
        this.reactions = Collections.unmodifiableList(kept);
    }

    public List<Reaction> getReactions() {
        return this.reactions;
    }

    public boolean isEmpty() {
        return this.reactions.isEmpty();
    }

    public Reaction find(String emoji) {
        for (int index = 0; index < this.reactions.size(); index++) {
            Reaction reaction = this.reactions.get(index);
            if (reaction.emoji.equals(emoji)) {
                return reaction;
            }
        }
        return null;
    }

    public static final class Reaction {
        public final String emoji;
        public final int count;
        public final List<UUID> mineAs;
        public final List<String> names;

        public Reaction(String emoji, int count, List<UUID> mineAs,
                        List<String> names) {
            if (!ChatForeignEmoji.isReactionKey(emoji)
                    || count < 1 || count > MAX_COUNT) {
                throw new IllegalArgumentException("invalid reaction");
            }
            List<UUID> mine = mineAs == null ? Collections.<UUID>emptyList()
                    : new ArrayList<UUID>(mineAs);
            if (mine.size() > MAX_MINE || mine.size() > count
                    || mine.contains(null)
                    || new HashSet<UUID>(mine).size() != mine.size()) {
                throw new IllegalArgumentException("invalid reaction identities");
            }
            List<String> kept = new ArrayList<String>();
            if (names != null) {
                for (String name : names) {
                    if (name != null && name.trim().length() > 0) {
                        kept.add(name.trim());
                    }
                }
            }
            if (kept.size() > MAX_NAMES || kept.size() > count) {
                throw new IllegalArgumentException("invalid reaction names");
            }
            this.emoji = emoji;
            this.count = count;
            this.mineAs = Collections.unmodifiableList(mine);
            this.names = Collections.unmodifiableList(kept);
        }

        public int others() {
            return Math.max(0, this.count - this.names.size());
        }
    }
}
