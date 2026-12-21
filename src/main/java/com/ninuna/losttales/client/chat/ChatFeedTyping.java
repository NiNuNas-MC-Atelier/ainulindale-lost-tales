package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.MotionTransition;
import com.ninuna.losttales.config.LostTalesConfig;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class ChatFeedTyping {
    static final class Segment {
        final ConversationPage page;
        final List<String> names;

        Segment(ConversationPage page, List<String> names) {
            this.page = page;
            this.names = Collections.unmodifiableList(
                    new ArrayList<String>(names));
        }
    }

    private static final MotionTransition RISE =
            new MotionTransition(MotionIds.CHAT_FEED_TYPING, true);
    private static List<Segment> shown = Collections.emptyList();

    private ChatFeedTyping() {}

    static List<Segment> segments(List<ConversationPage> pages) {
        List<Segment> segments = new ArrayList<Segment>();
        if (!LostTalesConfig.showChatTypingIndicators) {
            return segments;
        }
        for (ConversationPage page : pages) {
            List<String> names = ClientChatTypingState.namesTyping(page);
            if (!names.isEmpty()) {
                segments.add(new Segment(page, names));
            }
        }
        return segments;
    }

    static float advance(List<Segment> typing, long nowNanos) {
        if (!typing.isEmpty()) {
            shown = typing;
        }
        float share = RISE.advance(nowNanos, !typing.isEmpty());
        if (share <= 0.0F) {
            shown = Collections.emptyList();
        }
        return share;
    }

    static List<Segment> shown() {
        return shown;
    }

    static void clear() {
        RISE.settle(false);
        shown = Collections.emptyList();
    }
}
