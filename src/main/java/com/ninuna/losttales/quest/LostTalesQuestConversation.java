package com.ninuna.losttales.quest;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// A quest without a conversation starts by touching its trigger. Writing one makes it a quest
// that's talked about.
public final class LostTalesQuestConversation {

    public static final String OFFER = "offer";
    public static final String MORE = "more";
    public static final String ACCEPT = "accept";
    public static final String DECLINE = "decline";
    public static final String PROGRESS = "progress";
    public static final String HAND_IN = "handIn";
    public static final String HAND_OVER = "handOver";
    public static final String LEAVE = "leave";

    public static final List<String> LINES = Collections.unmodifiableList(
            Arrays.asList(OFFER, MORE, ACCEPT, DECLINE, PROGRESS, HAND_IN,
                    HAND_OVER, LEAVE));

    public static final int MAX_LINE = 512;

    private static final LostTalesQuestConversation NONE =
            new LostTalesQuestConversation(
                    Collections.<String, String>emptyMap());

    private final Map<String, String> lines;

    private LostTalesQuestConversation(Map<String, String> lines) {
        this.lines = lines;
    }

    public static LostTalesQuestConversation of(LostTalesQuestDefinition quest) {
        if (quest == null) {
            return NONE;
        }
        if (!quest.isBundled()) {
            return of(quest.getConversation());
        }
        Map<String, String> spoken = new LinkedHashMap<String, String>();
        for (Map.Entry<String, String> entry : quest.getConversation().entrySet()) {
            String name = entry.getKey() == null ? "" : entry.getKey().trim();
            spoken.put(entry.getKey(), LostTalesQuestWords.line(
                    LostTalesQuestWords.conversationKey(quest.getId(), name),
                    entry.getValue()));
        }
        return of(spoken);
    }

    public static LostTalesQuestConversation of(Map<String, String> block) {
        if (block == null || block.isEmpty()) {
            return NONE;
        }
        Map<String, String> lines = new LinkedHashMap<String, String>();
        for (Map.Entry<String, String> entry : block.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                continue;
            }
            String line = entry.getValue().trim();
            if (line.length() == 0) {
                continue;
            }
            lines.put(entry.getKey().trim(),
                    line.length() > MAX_LINE
                            ? line.substring(0, MAX_LINE) : line);
        }
        return lines.isEmpty() ? NONE
                : new LostTalesQuestConversation(
                        Collections.unmodifiableMap(lines));
    }

    public boolean exists() {
        return !this.lines.isEmpty();
    }

    public boolean isOffered() {
        return line(OFFER).length() > 0;
    }

    public boolean isHandedIn() {
        return line(HAND_IN).length() > 0;
    }

    public String line(String name) {
        String line = name == null ? null : this.lines.get(name);
        return line == null ? "" : line;
    }

    public String lineOr(String name, String fallback) {
        String line = line(name);
        return line.length() > 0 ? line : fallback == null ? "" : fallback;
    }
}
