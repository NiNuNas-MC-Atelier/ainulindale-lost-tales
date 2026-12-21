package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatMessageValidator;
import com.ninuna.losttales.chat.ChatNamedPlayer;
import com.ninuna.losttales.chat.ChatSpeechRange;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import com.ninuna.losttales.client.motion.Motions;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ChatSpeechBubbles {
    static final int MAX_LINES = 2;
    private static final int MAX_SPEAKERS = 32;
    static final long HOLD_NANOS = 6000000000L;
    static final int FADE_MILLIS = 1200;
    static final int MAX_CHARACTERS = 160;

    private static final Map<UUID, Speech> SPOKEN =
            new LinkedHashMap<UUID, Speech>();

    private ChatSpeechBubbles() {}

    public static synchronized void receive(
            LostTalesChatMessagePacket packet) {
        if (packet == null || packet.isMalformed()) {
            return;
        }
        ChatChannel channel = packet.getChannel();
        UUID speaker = packet.getSenderId();
        if (speaker == null || !ChatSpeechRange.appliesTo(channel)
                || packet.isNarrator() || packet.isNotInWorld()
                || packet.isUnseen()
                || !ClientChatChannelState.isAvailable(LostTalesChatPresentation.fileUnder(packet))) {
            return;
        }
        // Lines spoken as a character that isn't in the world stay in chat, since the body they'd
        // float over belongs to someone else.
        file(speaker, packet.getIdentityName(), packet.getNameColor(),
                packet.getMessage(), packet.isAction(), packet.getNamedPlayers(),
                packet.getSpeechRange());
    }

    public static synchronized void receiveNpc(UUID speaker, String name,
                                               int nameColor, String body) {
        file(speaker, name, nameColor, body, false,
                Collections.<ChatNamedPlayer>emptyList(), ChatSpeechRange.TALK);
    }

    private static void file(UUID speaker, String name, int nameColor,
                             String body, boolean action,
                             List<ChatNamedPlayer> named,
                             ChatSpeechRange range) {
        if (speaker == null || body == null) {
            return;
        }
        String spoken = ClientChatProfanity.filterMessage(
                LostTalesChatVisualStyle.removeColorCodes(
                        ChatMessageValidator.oneLine(body)).trim(), named);
        if (spoken.length() == 0) {
            return;
        }
        boolean cut = spoken.length() > MAX_CHARACTERS;
        if (cut) {
            spoken = spoken.substring(0, MAX_CHARACTERS);
        }
        Speech speech = SPOKEN.remove(speaker);
        if (speech == null) {
            speech = new Speech();
        }
        speech.name = name == null ? "" : name;
        speech.nameColor = nameColor & 0xFFFFFF;
        speech.lines.add(new Line(spoken, System.nanoTime(), action,
                range == null ? ChatSpeechRange.TALK : range, cut));
        while (speech.lines.size() > MAX_LINES) {
            speech.lines.remove(0);
        }
        SPOKEN.put(speaker, speech);
        while (SPOKEN.size() > MAX_SPEAKERS) {
            Iterator<UUID> oldest = SPOKEN.keySet().iterator();
            oldest.next();
            oldest.remove();
        }
    }

    static synchronized Speech speechOf(UUID speaker, long nowNanos) {
        if (speaker == null) {
            return null;
        }
        Speech speech = SPOKEN.get(speaker);
        if (speech == null) {
            return null;
        }
        long fadeNanos = Motions.beatNanos(FADE_MILLIS);
        while (!speech.lines.isEmpty()
                && nowNanos - speech.lines.get(0).spokenNanos > HOLD_NANOS
                        + fadeNanos) {
            speech.lines.remove(0);
        }
        if (speech.lines.isEmpty()) {
            SPOKEN.remove(speaker);
            return null;
        }
        return speech;
    }

    public static synchronized boolean isEmpty() {
        return SPOKEN.isEmpty();
    }

    public static synchronized void clear() {
        SPOKEN.clear();
    }

    static final class Speech {
        String name = "";
        int nameColor;
        final List<Line> lines = new ArrayList<Line>(MAX_LINES);
    }

    static final class Line {
        final String text;
        final long spokenNanos;
        final boolean action;
        final ChatSpeechRange range;
        final boolean cut;

        private Line(String text, long spokenNanos, boolean action,
                     ChatSpeechRange range, boolean cut) {
            this.text = text;
            this.spokenNanos = spokenNanos;
            this.action = action;
            this.range = range;
            this.cut = cut;
        }

        float opacity(long nowNanos) {
            long age = nowNanos - this.spokenNanos;
            if (age <= HOLD_NANOS) {
                return 1.0F;
            }
            long fadeNanos = Motions.beatNanos(FADE_MILLIS);
            if (fadeNanos <= 0L) {
                return 0.0F;
            }
            float faded = (float)(age - HOLD_NANOS) / (float)fadeNanos;
            return Math.max(0.0F, Math.min(1.0F, 1.0F - faded));
        }
    }
}
