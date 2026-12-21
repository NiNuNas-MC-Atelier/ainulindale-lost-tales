package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.client.motion.MotionIds;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.util.IChatComponent;

public final class ChatRowGlide {
    private static final int KIND_WORDS = 0;
    private static final int KIND_SPEAKER = 1;
    private static final int KIND_QUOTE = 2;
    private static final int KIND_CHIPS = 3;
    private static final int KIND_DAY = 4;
    private static final int KIND_FOLD = 5;
    private static final int KIND_NOTICE = 6;
    private static final int KINDS = 7;
    private static final float ARRIVED = 0.01F;

    private Key[] keys = new Key[0];
    private int[] places = new int[0];
    private long[] messages = new long[0];
    private Map<Key, Trip> trips = new HashMap<Key, Trip>();
    private float[] lifts = new float[0];
    private float[] shows = new float[0];
    private float deepestDrop;
    private boolean moving;
    private Set<Key> added = new HashSet<Key>();
    private boolean glided;
    private boolean carried;

    public void relaid(List<ChatLine> lines, ChatStackRows rows, int dividerIndex,
                long now) {
        int count = lines == null ? 0 : lines.size();
        Key[] nextKeys = new Key[count];
        long[] nextMessages = keysOf(lines, nextKeys);
        int[] nextPlaces = new int[count];
        for (int index = 0; index < count; index++) {
            nextPlaces[index] = rows.top(LostTalesChatOverlayRenderer
                    .rowOfLine(index, dividerIndex));
        }
        boolean glides = Motions.travelNanos(MotionIds.CHAT_ROW_MOVE) > 0L
                && this.messages.length > 0
                && Arrays.equals(this.messages, nextMessages);
        Map<Key, Integer> before = new HashMap<Key, Integer>();
        if (glides) {
            for (int index = 0; index < this.keys.length; index++) {
                if (this.keys[index] != null) {
                    before.put(this.keys[index], Integer.valueOf(index));
                }
            }
        }
        Map<Key, Trip> next = new HashMap<Key, Trip>();
        Set<Key> nextAdded = new HashSet<Key>();
        for (int index = 0; index < count; index++) {
            Key key = nextKeys[index];
            if (key == null) {
                continue;
            }
            Trip trip = this.trips.get(key);
            Integer old = glides ? before.get(key) : null;
            if (glides && old == null) {
                next.put(key, new Trip(0.0F, now, now));
                nextAdded.add(key);
                continue;
            }
            if (old == null || nextPlaces[index] == this.places[old.intValue()]) {
                if (trip != null) {
                    next.put(key, trip);
                }
                continue;
            }
            float from = this.places[old.intValue()]
                    + (trip == null ? 0.0F : trip.liftAt(now))
                    - nextPlaces[index];
            long fading = trip == null ? Trip.NOT_FADING : trip.fadeStarted;
            if (Math.abs(from) >= ARRIVED || fading != Trip.NOT_FADING) {
                next.put(key, new Trip(from, now, fading));
            }
        }
        this.trips = next;
        this.keys = nextKeys;
        this.places = nextPlaces;
        this.messages = nextMessages;
        this.added = nextAdded;
        this.glided = glides;
        this.carried = false;
        this.moving = false;
    }

    void shifted(float pixels, long now) {
        if (!this.glided) {
            return;
        }
        this.carried = true;
        if (Math.abs(pixels) < ARRIVED) {
            return;
        }
        Map<Key, Trip> next = new HashMap<Key, Trip>();
        for (int index = 0; index < this.keys.length; index++) {
            Key key = this.keys[index];
            if (key == null) {
                continue;
            }
            Trip trip = this.trips.get(key);
            if (this.added.contains(key)) {
                if (trip != null) {
                    next.put(key, trip);
                }
                continue;
            }
            float from = (trip == null ? 0.0F : trip.liftAt(now)) + pixels;
            long fading = trip == null ? Trip.NOT_FADING : trip.fadeStarted;
            if (Math.abs(from) >= ARRIVED || fading != Trip.NOT_FADING) {
                next.put(key, new Trip(from, now, fading));
            }
        }
        this.trips = next;
    }

    boolean isCarried() {
        return this.carried;
    }

    void advance(long now, float pixelsPerUnit) {
        this.deepestDrop = 0.0F;
        if (this.trips.isEmpty()) {
            this.moving = false;
            this.carried = false;
            return;
        }
        int count = this.keys.length;
        if (this.lifts.length < count) {
            this.lifts = new float[count];
            this.shows = new float[count];
        }
        for (int index = 0; index < count; index++) {
            Key key = this.keys[index];
            Trip trip = key == null ? null : this.trips.get(key);
            float lift = trip == null ? 0.0F
                    : onGrid(trip.liftAt(now), pixelsPerUnit);
            this.lifts[index] = lift;
            this.shows[index] = trip == null ? 1.0F : trip.shownAt(now);
            this.deepestDrop = Math.max(this.deepestDrop, -lift);
        }
        Iterator<Trip> iterator = this.trips.values().iterator();
        while (iterator.hasNext()) {
            if (iterator.next().isOver(now)) {
                iterator.remove();
            }
        }
        if (this.trips.isEmpty()) {
            this.carried = false;
        }
        this.moving = true;
    }

    float lift(int lineIndex) {
        return this.moving && lineIndex >= 0 && lineIndex < this.keys.length
                ? this.lifts[lineIndex] : 0.0F;
    }

    float shown(int lineIndex) {
        return this.moving && lineIndex >= 0 && lineIndex < this.keys.length
                ? this.shows[lineIndex] : 1.0F;
    }

    float deepestDrop() {
        return this.moving ? this.deepestDrop : 0.0F;
    }

    void halt() {
        this.trips.clear();
        this.moving = false;
        this.carried = false;
    }

    public void clear() {
        this.keys = new Key[0];
        this.places = new int[0];
        this.messages = new long[0];
        halt();
    }

    static long[] keysOf(List<ChatLine> lines, Key[] keys) {
        int count = lines == null ? 0 : lines.size();
        long[] messages = new long[count];
        int found = 0;
        Map<Integer, Integer> seen = new HashMap<Integer, Integer>();
        int[] ordinals = new int[KINDS];
        boolean inMessage = false;
        int messageId = 0;
        int occurrence = 0;
        for (int index = count - 1; index >= 0; index--) {
            ChatLine line = lines.get(index);
            if (line == null || ChatWindowLines.isSpacer(line)) {
                inMessage = false;
                continue;
            }
            String day = ChatWindowLines.dateDividerLabel(line);
            if (day != null) {
                keys[index] = new Key(0, 0, KIND_DAY, 0, day);
                inMessage = false;
                continue;
            }
            String notice = ChatWindowLines.noticeKey(line);
            if (notice != null) {
                keys[index] = new Key(0, 0, KIND_NOTICE, 0, notice);
                inMessage = false;
                continue;
            }
            int id = line.getChatLineID();
            if (!inMessage || id != messageId) {
                inMessage = true;
                messageId = id;
                Integer above = seen.get(Integer.valueOf(id));
                occurrence = above == null ? 0 : above.intValue();
                seen.put(Integer.valueOf(id), Integer.valueOf(occurrence + 1));
                Arrays.fill(ordinals, 0);
                messages[found++] = ((long)id << 32)
                        | (occurrence & 0xFFFFFFFFL);
            }
            int kind = kindOf(line.func_151461_a());
            keys[index] = new Key(id, occurrence, kind, ordinals[kind]++,
                    null);
        }
        return Arrays.copyOf(messages, found);
    }

    private static int kindOf(IChatComponent row) {
        if (ChatLayoutMarker.isHeaderRow(row)) {
            return KIND_SPEAKER;
        }
        for (Object part : row) {
            if (ChatFoldMarker.isMarker((IChatComponent)part)) {
                return KIND_FOLD;
            }
        }
        if (ChatReactionMarker.isReactionRow(row)) {
            return KIND_CHIPS;
        }
        return ChatReplyMarker.isQuoteRow(row) ? KIND_QUOTE : KIND_WORDS;
    }

    private static float onGrid(float distance, float pixelsPerUnit) {
        return pixelsPerUnit > 0.0F
                ? Math.round(distance * pixelsPerUnit) / pixelsPerUnit
                : distance;
    }

    private static float progress(long started, long now, long duration) {
        if (duration <= 0L) {
            return 1.0F;
        }
        return Math.max(0.0F, Math.min(1.0F,
                (now - started) / (float)duration));
    }

    static final class Key {
        private final int message;
        private final int occurrence;
        private final int kind;
        private final int ordinal;
        private final String day;

        Key(int message, int occurrence, int kind, int ordinal, String day) {
            this.message = message;
            this.occurrence = occurrence;
            this.kind = kind;
            this.ordinal = ordinal;
            this.day = day;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Key)) {
                return false;
            }
            Key key = (Key)other;
            return this.message == key.message
                    && this.occurrence == key.occurrence
                    && this.kind == key.kind && this.ordinal == key.ordinal
                    && (this.day == null ? key.day == null
                            : this.day.equals(key.day));
        }

        @Override
        public int hashCode() {
            int hash = this.message;
            hash = hash * 31 + this.occurrence;
            hash = hash * 31 + this.kind;
            hash = hash * 31 + this.ordinal;
            return hash * 31 + (this.day == null ? 0 : this.day.hashCode());
        }
    }

    private static final class Trip {
        static final long NOT_FADING = Long.MIN_VALUE;
        final float from;
        final long started;
        final long fadeStarted;

        Trip(float from, long started, long fadeStarted) {
            this.from = from;
            this.started = started;
            this.fadeStarted = fadeStarted;
        }

        float liftAt(long now) {
            return this.from * (1.0F - Motions.curve(MotionIds.CHAT_ROW_MOVE)
                    .apply(progress(this.started, now,
                            Motions.travelNanos(MotionIds.CHAT_ROW_MOVE))));
        }

        float shownAt(long now) {
            return this.fadeStarted == NOT_FADING ? 1.0F
                    : Motions.curve(MotionIds.CHAT_ROW_APPEAR).apply(
                            progress(this.fadeStarted, now,
                                    Motions.nanos(MotionIds.CHAT_ROW_APPEAR)));
        }

        boolean isOver(long now) {
            return progress(this.started, now, Motions.travelNanos(
                    MotionIds.CHAT_ROW_MOVE)) >= 1.0F
                    && (this.fadeStarted == NOT_FADING
                            || progress(this.fadeStarted, now, Motions.nanos(
                                    MotionIds.CHAT_ROW_APPEAR)) >= 1.0F);
        }
    }
}
