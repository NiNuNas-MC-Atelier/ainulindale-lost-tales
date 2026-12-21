package com.ninuna.losttales.compat.discord;

import java.util.concurrent.atomic.AtomicLong;

final class DiscordTopicPacing {
    static final int EDITS_PER_WINDOW = 2;
    static final long WINDOW_MILLIS = 600000L;
    private static final long NEVER = Long.MIN_VALUE;

    private final AtomicLong revision;
    private String wanted = "";
    private String posted = "";
    private long lastWrite = NEVER;
    private long writeBefore = NEVER;
    private long lastWriteThisRun = NEVER;
    private long limitedUntil = NEVER;
    private boolean writing;

    DiscordTopicPacing() {
        this(new AtomicLong());
    }

    DiscordTopicPacing(AtomicLong revision) {
        this.revision = revision == null ? new AtomicLong() : revision;
    }

    synchronized void want(String topic) {
        this.wanted = topic == null ? "" : topic;
    }

    synchronized String posted() {
        return this.posted;
    }

    synchronized String take(long nowMillis, long intervalMillis, boolean finalAttempt) {
        if (this.writing || this.wanted.length() == 0
                || this.wanted.equals(this.posted)
                || nowMillis < nextTurn(intervalMillis, finalAttempt)) {
            return null;
        }
        this.writing = true;
        return this.wanted;
    }

    synchronized long nextTurn(long intervalMillis, boolean finalAttempt) {
        long turn = this.limitedUntil;
        if (this.writeBefore != NEVER) {
            turn = Math.max(turn, this.writeBefore + WINDOW_MILLIS);
        }
        if (!finalAttempt && this.lastWrite != NEVER) {
            turn = Math.max(turn, this.lastWrite + WINDOW_MILLIS);
        }
        if (!finalAttempt && this.lastWriteThisRun != NEVER) {
            turn = Math.max(turn, this.lastWriteThisRun + intervalMillis);
        }
        return turn;
    }

    synchronized boolean hasChange() {
        return this.wanted.length() > 0 && !this.wanted.equals(this.posted);
    }

    synchronized void posted(String topic, long nowMillis) {
        this.posted = topic == null ? "" : topic;
        this.writeBefore = this.lastWrite;
        this.lastWrite = nowMillis;
        this.lastWriteThisRun = nowMillis;
        this.writing = false;
        this.revision.incrementAndGet();
    }

    synchronized void limited(long nowMillis, long pauseMillis) {
        this.limitedUntil = Math.max(this.limitedUntil,
                nowMillis + Math.max(0L, pauseMillis));
        this.writing = false;
    }

    synchronized void released() {
        this.writing = false;
    }

    synchronized DiscordTopicMemory.SavedTopic saved(String channelId) {
        if (this.lastWrite == NEVER) {
            return null;
        }
        return new DiscordTopicMemory.SavedTopic(channelId, this.posted,
                this.lastWrite, this.writeBefore == NEVER
                        ? DiscordTopicMemory.SavedTopic.NO_WRITE : this.writeBefore);
    }

    synchronized void restore(DiscordTopicMemory.SavedTopic saved, long nowMillis) {
        if (saved == null) {
            return;
        }
        this.posted = saved.words;
        this.lastWrite = Math.min(saved.lastWrite, nowMillis);
        this.writeBefore = saved.writeBefore == DiscordTopicMemory.SavedTopic.NO_WRITE
                ? NEVER : Math.min(saved.writeBefore, this.lastWrite);
    }
}
