package com.ninuna.losttales.chat;

public final class ChatConsoleEvent {

    public enum Kind {
        COMMAND,
        MODERATION,
        CONFIG,
        SERVER,
        WARNING,
        REPORT;

        public static Kind fromOrdinal(int ordinal) {
            Kind[] kinds = values();
            return ordinal < 0 || ordinal >= kinds.length ? null : kinds[ordinal];
        }
    }

    public enum Severity {
        INFO,
        NOTICE,
        WARNING;

        public static Severity fromOrdinal(int ordinal) {
            Severity[] severities = values();
            return ordinal < 0 || ordinal >= severities.length ? null
                    : severities[ordinal];
        }
    }

    public static final int MAX_ACTOR_LENGTH = 64;
    public static final int MAX_TEXT_LENGTH = 512;
    public static final int MAX_CONTEXT_LENGTH = 384;

    private final long id;
    private final long timestampMillis;
    private final Kind kind;
    private final Severity severity;
    private final String actor;
    private final ChatNamedPlayer actorIdentity;
    private final String text;
    private final String context;
    private final Report report;
    private final String staffText;

    public ChatConsoleEvent(long id, long timestampMillis, Kind kind,
                            Severity severity, String actor, String text,
                            String context, ChatNamedPlayer actorIdentity,
                            Report report) {
        if (kind == null || severity == null) {
            throw new IllegalArgumentException("a console event needs a kind and a severity");
        }
        if ((kind == Kind.REPORT) != (report != null)) {
            throw new IllegalArgumentException("only a report entry can carry a report");
        }
        this.report = report;
        this.id = id;
        this.timestampMillis = timestampMillis;
        this.kind = kind;
        this.severity = severity;
        this.actor = clip(actor, MAX_ACTOR_LENGTH);
        this.actorIdentity = actorIdentity != null
                && actorIdentity.getPlayerId() != null
                && this.actor.length() > 0
                && actorIdentity.getAccount().equalsIgnoreCase(this.actor)
                ? actorIdentity : null;
        this.text = clip(text, MAX_TEXT_LENGTH);
        if (this.text.length() == 0) {
            throw new IllegalArgumentException("a console event needs a message");
        }
        String where = context == null ? "" : context.trim();
        this.context = kind == Kind.COMMAND && isContext(where)
                && where.length() <= MAX_CONTEXT_LENGTH ? where : "";
        this.staffText = "";
    }

    private ChatConsoleEvent(ChatConsoleEvent from, String text,
                             String staffText, Report report) {
        this.id = from.id;
        this.timestampMillis = from.timestampMillis;
        this.kind = from.kind;
        this.severity = from.severity;
        this.actor = from.actor;
        this.actorIdentity = from.actorIdentity;
        this.context = from.context;
        this.text = text;
        String staff = clip(staffText, MAX_TEXT_LENGTH);
        this.staffText = staff.equals(text) ? "" : staff;
        this.report = report;
    }

    public ChatConsoleEvent withStaffText(String staffText) {
        return new ChatConsoleEvent(this, this.text, staffText, this.report);
    }

    public String getStaffText() { return this.staffText; }

    public ChatConsoleEvent forReader(boolean moderates) {
        boolean staffReport = this.report != null
                && this.report.getStaffAuthor().length() > 0;
        if (this.staffText.length() == 0 && !staffReport) {
            return this;
        }
        return new ChatConsoleEvent(this,
                moderates && this.staffText.length() > 0 ? this.staffText
                        : this.text, "",
                this.report == null ? null : this.report.forReader(moderates));
    }

    public static boolean isContext(String value) {
        if (value == null) {
            return false;
        }
        for (int index = 0; index < value.length(); index++) {
            if (value.charAt(index) < ' ') {
                return false;
            }
        }
        return true;
    }

    public long getId() { return this.id; }
    public long getTimestampMillis() { return this.timestampMillis; }
    public Kind getKind() { return this.kind; }
    public Severity getSeverity() { return this.severity; }
    public String getActor() { return this.actor; }
    public ChatNamedPlayer getActorIdentity() { return this.actorIdentity; }
    public String getText() { return this.text; }
    public String getContext() { return this.context; }
    public Report getReport() { return this.report; }

    private static String clip(String value, int maximum) {
        String text = value == null ? "" : value.trim();
        return text.length() > maximum ? text.substring(0, maximum) : text;
    }

    public static final class Report {
        public static final int MAX_NOTE_LENGTH = 64;
        public static final int MAX_AUTHOR_LENGTH = 64;
        public static final int MAX_LINK_LENGTH = 44;
        private static final char FORMATTING_MARK = '\u00a7';

        private final ChatReportReason reason;
        private final String note;
        private final long messageId;
        private final String author;
        private final int authorColor;
        private final String excerpt;
        private final String link;
        private final String staffAuthor;

        public Report(ChatReportReason reason, String note, long messageId,
                      String author, int authorColor, String excerpt,
                      String link) {
            this(reason, note, messageId, author, authorColor, excerpt, link,
                    "");
        }

        private Report(ChatReportReason reason, String note, long messageId,
                       String author, int authorColor, String excerpt,
                       String link, String staffAuthor) {
            if (reason == null || !ChatMessageIds.isServerId(messageId)) {
                throw new IllegalArgumentException("a report needs a reason and a message");
            }
            this.reason = reason;
            this.note = printable(clip(note, MAX_NOTE_LENGTH));
            this.messageId = messageId;
            this.author = printable(clip(author, MAX_AUTHOR_LENGTH));
            this.authorColor = authorColor;
            this.excerpt = printable(clip(excerpt,
                    ChatReplyReference.MAX_EXCERPT_CHARACTERS));
            this.link = clip(link, MAX_LINK_LENGTH);
            if (this.author.length() == 0 || !isContext(this.link)) {
                throw new IllegalArgumentException("a report needs who said it and where");
            }
            String staff = printable(clip(staffAuthor, MAX_AUTHOR_LENGTH));
            this.staffAuthor = staff.equals(this.author) ? "" : staff;
        }

        public Report withStaffAuthor(String staffAuthor) {
            return new Report(this.reason, this.note, this.messageId,
                    this.author, this.authorColor, this.excerpt, this.link,
                    staffAuthor);
        }

        public String getStaffAuthor() { return this.staffAuthor; }

        Report forReader(boolean moderates) {
            return new Report(this.reason, this.note, this.messageId,
                    moderates && this.staffAuthor.length() > 0
                            ? this.staffAuthor : this.author,
                    this.authorColor, this.excerpt, this.link, "");
        }

        public ChatReportReason getReason() { return this.reason; }
        public String getNote() { return this.note; }
        public long getMessageId() { return this.messageId; }
        public String getAuthor() { return this.author; }
        public int getAuthorColor() { return this.authorColor; }
        public String getExcerpt() { return this.excerpt; }
        public String getLink() { return this.link; }

        public ChatReplyReference quote() {
            return ChatReplyReference.of(this.messageId, this.author,
                    this.excerpt, this.authorColor);
        }

        private static String printable(String value) {
            StringBuilder kept = new StringBuilder(value.length());
            for (int index = 0; index < value.length(); index++) {
                char character = value.charAt(index);
                kept.append(character < ' ' || character == FORMATTING_MARK
                        ? ' ' : character);
            }
            return kept.toString();
        }
    }

    @Override
    public String toString() {
        return this.kind + "/" + this.severity + " " + this.actor + ": " + this.text;
    }
}
