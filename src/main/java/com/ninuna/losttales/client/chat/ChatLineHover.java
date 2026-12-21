package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.motion.Motion;
import com.ninuna.losttales.client.motion.MotionBeat;
import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.MotionPart;
import com.ninuna.losttales.client.motion.MotionPlayer;
import com.ninuna.losttales.client.motion.Motions;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

final class ChatLineHover {
    static final String CHEVRON = "chevron";
    static final String WORDS = "words";
    private static final int MAX_PLAYERS = 16;

    private static final Map<Integer, MotionPlayer> PLAYERS =
            new HashMap<Integer, MotionPlayer>();
    private static int onLineId;

    private ChatLineHover() {}

    static void advance(int hoveredLineId, long nowNanos) {
        if (hoveredLineId != onLineId) {
            MotionPlayer leaving = PLAYERS.get(Integer.valueOf(onLineId));
            if (leaving != null) {
                leaving.play(Motion.OFF, nowNanos);
            }
            if (hoveredLineId != 0) {
                Integer key = Integer.valueOf(hoveredLineId);
                MotionPlayer arriving = PLAYERS.get(key);
                if (arriving == null) {
                    arriving = new MotionPlayer(MotionIds.CHAT_LINE_HOVER);
                    arriving.settle(Motion.REST);
                    PLAYERS.put(key, arriving);
                }
                arriving.play(Motion.ON, nowNanos);
            }
            onLineId = hoveredLineId;
        }
        float lastWord = lastStaggerIndex();
        Iterator<Map.Entry<Integer, MotionPlayer>> players =
                PLAYERS.entrySet().iterator();
        while (players.hasNext()) {
            Map.Entry<Integer, MotionPlayer> entry = players.next();
            if (entry.getKey().intValue() != onLineId
                    && (entry.getValue().isSettled(nowNanos, lastWord)
                            || PLAYERS.size() > MAX_PLAYERS)) {
                players.remove();
            }
        }
    }

    static ChatRowMotion rowMotion(int chatLineId, long nowNanos) {
        MotionPlayer player = PLAYERS.get(Integer.valueOf(chatLineId));
        if (player == null || !Motions.enabled()) {
            return null;
        }
        return new ChatRowMotion(player, nowNanos, staggerMillis(),
                Motions.param(MotionIds.CHAT_LINE_HOVER, "stagger_span", 0.0F));
    }

    static void clear() {
        PLAYERS.clear();
        onLineId = 0;
    }

    private static int staggerMillis() {
        MotionPart words = Motions.get(MotionIds.CHAT_LINE_HOVER).part(WORDS);
        MotionBeat on = words == null ? null : words.beat(Motion.ON);
        return on == null ? 0 : on.staggerMillis();
    }

    private static float lastStaggerIndex() {
        int stagger = staggerMillis();
        return stagger <= 0 ? 0.0F
                : Motions.param(MotionIds.CHAT_LINE_HOVER, "stagger_span",
                        0.0F) / stagger;
    }
}
