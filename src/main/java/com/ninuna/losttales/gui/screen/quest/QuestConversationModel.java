package com.ninuna.losttales.gui.screen.quest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// Nothing here draws or decides if a reply is allowed. The server does that. Free of Minecraft, so
// a test can hold the whole conversation.
public final class QuestConversationModel {

    public enum Mood {
        OFFER,
        PROGRESS,
        HAND_IN,
        CHOICE
    }

    public enum Reply {
        ACCEPT,
        MORE,
        HAND_OVER,
        DECLINE,
        LEAVE,
        CHOOSE
    }

    private final String speaker;
    private final String subtitle;
    private final String questTitle;
    private final String objective;
    private final Mood mood;
    private final String opening;
    private final String more;
    private final List<String> labels;
    private final List<String> choices;
    private final boolean toldMore;

    public static final class Option {
        private final Reply reply;
        private final int choice;
        private final String label;

        Option(Reply reply, int choice, String label) {
            this.reply = reply;
            this.choice = choice;
            this.label = label;
        }

        public Reply getReply() { return this.reply; }
        public int getChoice() { return this.choice; }
        public String getLabel() { return this.label; }
    }

    private QuestConversationModel(String speaker, String subtitle,
                               String questTitle, String objective,
                               Mood mood, String opening,
                               String more, List<String> labels,
                               List<String> choices, boolean toldMore) {
        this.speaker = safe(speaker);
        this.subtitle = safe(subtitle);
        this.questTitle = safe(questTitle);
        this.objective = safe(objective);
        this.mood = mood == null ? Mood.OFFER : mood;
        this.opening = safe(opening);
        this.more = safe(more);
        this.labels = labels;
        this.choices = choices;
        this.toldMore = toldMore;
    }

    // An empty label means the reply isn't offered, except leaving, which is always offered.
    public static QuestConversationModel of(String speaker, String subtitle,
                                        String questTitle, String objective,
                                        Mood mood, String opening, String more,
                                        String[] labels) {
        List<String> words = new ArrayList<String>();
        Reply[] replies = Reply.values();
        for (int index = 0; index < replies.length - 1; index++) {
            words.add(labels != null && index < labels.length
                    && labels[index] != null ? labels[index].trim() : "");
        }
        return new QuestConversationModel(speaker, subtitle, questTitle,
                objective, mood, opening, more,
                Collections.unmodifiableList(words),
                Collections.<String>emptyList(), false);
    }

    public QuestConversationModel withChoices(List<String> choices) {
        List<String> words = new ArrayList<String>();
        if (choices != null) {
            for (String choice : choices) {
                words.add(choice == null ? "" : choice.trim());
            }
        }
        return new QuestConversationModel(this.speaker, this.subtitle,
                this.questTitle, this.objective, this.mood, this.opening,
                this.more, this.labels, Collections.unmodifiableList(words),
                this.toldMore);
    }

    public String getSpeaker() { return this.speaker; }
    public String getSubtitle() { return this.subtitle; }
    public String getQuestTitle() { return this.questTitle; }
    public String getObjective() { return this.objective; }

    public String getSaid() {
        return this.toldMore && this.more.length() > 0
                ? this.more : this.opening;
    }

    public QuestConversationModel told() {
        if (this.toldMore || this.more.length() == 0) {
            return this;
        }
        return new QuestConversationModel(this.speaker, this.subtitle,
                this.questTitle, this.objective, this.mood,
                this.opening, this.more, this.labels, this.choices, true);
    }

    public List<Option> getReplies() {
        List<Option> offered = new ArrayList<Option>();
        if (this.mood == Mood.OFFER && labelOf(Reply.ACCEPT).length() > 0) {
            offered.add(option(Reply.ACCEPT));
        }
        if (this.mood == Mood.CHOICE) {
            for (int index = 0; index < this.choices.size(); index++) {
                offered.add(new Option(Reply.CHOOSE, index, this.choices.get(index)));
            }
        } else if (this.mood == Mood.HAND_IN && !this.choices.isEmpty()) {
            for (int index = 0; index < this.choices.size(); index++) {
                offered.add(new Option(Reply.HAND_OVER, index,
                        this.choices.get(index)));
            }
        } else if (this.mood == Mood.HAND_IN
                && labelOf(Reply.HAND_OVER).length() > 0) {
            offered.add(option(Reply.HAND_OVER));
        }
        if (!this.toldMore && this.more.length() > 0
                && labelOf(Reply.MORE).length() > 0) {
            offered.add(option(Reply.MORE));
        }
        offered.add(option(this.mood == Mood.OFFER
                && labelOf(Reply.DECLINE).length() > 0
                ? Reply.DECLINE : Reply.LEAVE));
        return Collections.unmodifiableList(offered);
    }

    private Option option(Reply reply) {
        return new Option(reply, -1, labelOf(reply));
    }

    public String labelOf(Reply reply) {
        return reply == null || reply.ordinal() >= this.labels.size() ? ""
                : this.labels.get(reply.ordinal());
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
