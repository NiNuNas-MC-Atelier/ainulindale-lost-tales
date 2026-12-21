package com.ninuna.losttales.chat;

import com.ninuna.losttales.config.LostTalesConfig;
import java.util.Locale;

public enum ChatSpeechRange {
    WHISPER("whisper"),
    TALK("talk"),
    SHOUT("shout");

    public static final int NEAR_STEP = 1;
    public static final int USUAL_STEP = 0;
    public static final int FAR_STEP = -1;

    public final String id;

    ChatSpeechRange(String id) {
        this.id = id;
    }

    public static ChatSpeechRange fromCode(int code) {
        ChatSpeechRange[] all = values();
        return code >= 0 && code < all.length ? all[code] : null;
    }

    public int code() {
        return ordinal();
    }

    public static ChatSpeechRange of(String id, ChatSpeechRange fallback) {
        String wanted = id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
        for (ChatSpeechRange range : values()) {
            if (range.id.equals(wanted)) {
                return range;
            }
        }
        return fallback;
    }

    public static String[] ids() {
        ChatSpeechRange[] all = values();
        String[] ids = new String[all.length];
        for (int index = 0; index < all.length; index++) {
            ids[index] = all[index].id;
        }
        return ids;
    }

    public ChatSpeechRange next() {
        ChatSpeechRange[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    public ChatSpeechRange previous() {
        ChatSpeechRange[] all = values();
        return all[(ordinal() + all.length - 1) % all.length];
    }

    public static boolean appliesTo(ChatChannel channel) {
        return channel != null
                && channel.getRecipientRule() == ChatRecipientRule.PROXIMITY;
    }

    public static ChatSpeechRange forChannel(ChatChannel channel,
                                             ChatSpeechRange asked) {
        return appliesTo(channel) && asked != null ? asked : TALK;
    }

    public int blocks() {
        return blocks(LostTalesConfig.chatProximityWhisperRange,
                LostTalesConfig.chatProximityTalkRange,
                LostTalesConfig.chatProximityShoutRange);
    }

    int blocks(int whisper, int talk, int shout) {
        int blocks = this == WHISPER ? whisper : this == SHOUT ? shout : talk;
        return Math.max(1, blocks);
    }

    public static int stepFor(double distance, int rangeBlocks) {
        double range = Math.max(1.0D, rangeBlocks);
        double away = Math.max(0.0D, distance);
        if (away <= range / 3.0D) {
            return NEAR_STEP;
        }
        return away <= range * 2.0D / 3.0D ? USUAL_STEP : FAR_STEP;
    }

    public static boolean isStep(int step) {
        return step >= FAR_STEP && step <= NEAR_STEP;
    }
}
