package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.LostTalesMetaData;
import cpw.mods.fml.common.FMLLog;
import java.io.IOException;

// Discord allows two topic edits per channel in ten minutes, so this writes at most once every ten
// minutes and keeps the second edit for when the server stops. A refused write turns the writer off
// until a reload.
final class DiscordChannelStatus {
    private static final long MIN_BACKOFF_MILLIS = 5000L;
    private static final long MAX_BACKOFF_MILLIS = 60000L;

    private final String channelId;
    private final DiscordTopicPacing pacing;
    private long failedUntilMillis;
    private long backoffMillis = MIN_BACKOFF_MILLIS;
    private boolean disabled;
    private boolean healthy = true;
    private volatile boolean last;

    DiscordChannelStatus(String channelId, DiscordTopicPacing pacing) {
        this.channelId = channelId == null ? "" : channelId;
        this.pacing = pacing == null ? new DiscordTopicPacing() : pacing;
    }

    void request(String topic) {
        this.pacing.want(topic);
    }

    void requestLast(String topic) {
        this.last = true;
        this.pacing.want(topic);
    }

    synchronized long nextDueMillis(long intervalMillis) {
        if (this.disabled || !this.pacing.hasChange()) {
            return Long.MAX_VALUE;
        }
        return Math.max(this.failedUntilMillis,
                this.pacing.nextTurn(intervalMillis, false));
    }

    void flush(String botToken, long intervalMillis, boolean finalAttempt) {
        long now = System.currentTimeMillis();
        synchronized (this) {
            if (this.disabled || (now < this.failedUntilMillis && !finalAttempt)) {
                return;
            }
        }
        String topic = this.pacing.take(now, intervalMillis, finalAttempt && this.last);
        if (topic == null) {
            return;
        }
        DiscordHttp.Reply reply = null;
        try {
            reply = DiscordHttp.patchChannel(botToken, this.channelId,
                    DiscordJson.channelTopicBody(topic));
        } catch (DiscordHttp.PatchUnsupportedException unsupported) {
            disable("this Java runtime cannot send the request: "
                    + DiscordHttp.describe(unsupported));
            return;
        } catch (IOException exception) {
            failed(now, DiscordHttp.describe(exception));
            return;
        } catch (RuntimeException exception) {
            failed(now, DiscordHttp.describe(exception));
            return;
        } finally {
            if (reply == null) {
                this.pacing.released();
            }
        }
        long answered = System.currentTimeMillis();
        if (reply.status == 429) {
            // Discord's own pause. A shorter one would only be refused again.
            long retryAfter = Math.max(MIN_BACKOFF_MILLIS, DiscordJson.retryAfterMillis(
                    reply.body, DiscordTopicPacing.WINDOW_MILLIS));
            this.pacing.limited(answered, retryAfter);
            FMLLog.info("[%s] Discord rate-limited the topic update of channel %s, retrying in"
                    + " %d s", LostTalesMetaData.MOD_ID,
                    this.channelId, Long.valueOf(retryAfter / 1000L));
            return;
        }
        if (reply.status == 401 || reply.status == 403) {
            this.pacing.released();
            disable("Discord refused it (HTTP " + reply.status + "): the bot "
                    + "needs the Manage Channels permission in the channel "
                    + "and a valid token");
            return;
        }
        if (!reply.isSuccess()) {
            this.pacing.released();
            failed(now, "Discord replied HTTP " + reply.status);
            return;
        }
        this.pacing.posted(topic, answered);
        synchronized (this) {
            this.backoffMillis = MIN_BACKOFF_MILLIS;
            if (!this.healthy) {
                this.healthy = true;
                FMLLog.info("[%s] Discord topic updates of channel %s work again",
                        LostTalesMetaData.MOD_ID, this.channelId);
            }
        }
    }

    private synchronized void failed(long now, String reason) {
        this.failedUntilMillis = now + this.backoffMillis;
        this.backoffMillis = Math.min(MAX_BACKOFF_MILLIS,
                this.backoffMillis * 2L);
        if (this.healthy) {
            this.healthy = false;
            FMLLog.warning("[%s] Discord topic update of channel %s is failing, retrying with"
                    + " backoff: %s", LostTalesMetaData.MOD_ID,
                    this.channelId, reason);
        }
    }

    private synchronized void disable(String reason) {
        if (this.disabled) {
            return;
        }
        this.disabled = true;
        FMLLog.severe("[%s] Discord topic updates of channel %s are off until "
                + "the bridge is reloaded: %s", LostTalesMetaData.MOD_ID,
                this.channelId, reason);
    }
}
