package com.ninuna.losttales.chat;

import java.util.UUID;

// The server sends the quote with the reply, since only it knows what the replier could see.
public final class ChatReplyReference {
    public static final int NO_COLOR = -1;
    public static final ChatReplyReference NONE =
            new ChatReplyReference(ChatMessageIds.NONE, "", "", NO_COLOR);
    public static final ChatReplyReference UNKEPT = new ChatReplyReference();
    public static final String UNKEPT_KEY = "gui.losttales.chat.message.no_longer_kept";
    public static final int MAX_AUTHOR_BYTES = 256;
    public static final int MAX_EXCERPT_CHARACTERS = 96;
    public static final int MAX_EXCERPT_BYTES = MAX_EXCERPT_CHARACTERS * 3;
    public static final int MAX_SKIN_ID_BYTES = 128;
    public static final int MAX_LINK_BYTES = 128;

    private final long messageId;
    private final String author;
    private final String excerpt;
    private final int authorColor;
    private final UUID senderId;
    private final boolean accountLine;
    private final String skinId;
    private final boolean npcLine;
    private final String forwardedFrom;
    private final boolean action;
    private final boolean unkept;
    private final boolean unseen;

    private ChatReplyReference() {
        this.messageId = ChatMessageIds.NONE;
        this.author = "";
        this.excerpt = "";
        this.authorColor = NO_COLOR;
        this.senderId = null;
        this.accountLine = false;
        this.skinId = "";
        this.npcLine = false;
        this.forwardedFrom = "";
        this.action = false;
        this.unkept = true;
        this.unseen = false;
    }

    private ChatReplyReference(long messageId, String author,
                               String excerpt, int authorColor) {
        this(messageId, author, excerpt, authorColor, null, false, "",
                false, "", false, false);
    }

    private ChatReplyReference(long messageId, String author,
                               String excerpt, int authorColor,
                               UUID senderId, boolean accountLine,
                               String skinId, boolean npcLine,
                               String forwardedFrom, boolean action,
                               boolean unseen) {
        this.messageId = messageId;
        this.author = author == null ? "" : author;
        this.excerpt = excerpt == null ? "" : excerpt;
        this.authorColor = authorColor;
        this.senderId = senderId;
        this.accountLine = accountLine;
        this.skinId = skinId == null ? "" : skinId;
        this.npcLine = npcLine;
        this.forwardedFrom = forwardedFrom == null ? "" : forwardedFrom;
        this.action = action;
        this.unkept = false;
        this.unseen = unseen;
    }

    public ChatReplyReference withHead(UUID senderId, boolean accountLine,
                                       String skinId) {
        if (!exists() || this.unkept || senderId == null) {
            return this;
        }
        return new ChatReplyReference(this.messageId, this.author,
                this.excerpt, this.authorColor, senderId, accountLine,
                skinId, false, this.forwardedFrom, this.action, this.unseen);
    }

    public ChatReplyReference asAction(boolean action) {
        if (action == this.action
                || (action && (!exists() || this.unkept || isForward()))) {
            return this;
        }
        return new ChatReplyReference(this.messageId, this.author,
                this.excerpt, this.authorColor, this.senderId,
                this.accountLine, this.skinId, this.npcLine,
                this.forwardedFrom, action, this.unseen);
    }

    public boolean isAction() {
        return this.action;
    }

    public ChatReplyReference asUnseen(boolean unseen) {
        if (unseen == this.unseen || (unseen && !isAnchored())) {
            return this;
        }
        return new ChatReplyReference(this.messageId, this.author,
                this.excerpt, this.authorColor, this.senderId,
                this.accountLine, this.skinId, this.npcLine,
                this.forwardedFrom, this.action, unseen);
    }

    public boolean isUnseen() {
        return this.unseen;
    }

    public ChatReplyReference unseenVoice() {
        if (!this.unseen || isUnseenVoice()) {
            return this;
        }
        return new ChatReplyReference(this.messageId, ChatUnseenVoice.NAME,
                this.excerpt, ChatUnseenVoice.color(),
                ChatUnseenVoice.SENDER_ID, false, ChatUnseenVoice.SKIN_ID,
                false, this.forwardedFrom, this.action, true);
    }

    public boolean isUnseenVoice() {
        return this.unseen && ChatUnseenVoice.SENDER_ID.equals(this.senderId);
    }

    public ChatReplyReference withNpcHead(UUID npcId, String texturePath) {
        if (!exists() || this.unkept || npcId == null) {
            return this;
        }
        return new ChatReplyReference(this.messageId, this.author,
                this.excerpt, this.authorColor, npcId, false, texturePath,
                true, this.forwardedFrom, this.action, this.unseen);
    }

    public ChatReplyReference withHeadOf(ChatReplyReference other) {
        if (other == null || !other.hasHead()) {
            return this;
        }
        return other.npcLine
                ? withNpcHead(other.senderId, other.skinId)
                : withHead(other.senderId, other.accountLine, other.skinId);
    }

    public boolean hasHead() {
        return this.senderId != null;
    }

    public boolean isNpcLine() {
        return this.npcLine;
    }

    public UUID getSenderId() {
        return this.senderId;
    }

    public boolean isAccountLine() {
        return this.accountLine;
    }

    public String getSkinId() {
        return this.skinId;
    }

    public static ChatReplyReference of(long messageId, String author,
                                        String message) {
        return of(messageId, author, message, NO_COLOR);
    }

    public static ChatReplyReference of(long messageId, String author,
                                        String message, int authorColor) {
        String name = author == null ? "" : author.trim();
        if (messageId == ChatMessageIds.NONE || name.length() == 0) {
            return NONE;
        }
        return new ChatReplyReference(messageId, name, excerptOf(message),
                authorColor);
    }

    public static ChatReplyReference unanchored(String author,
                                                String message,
                                                int authorColor) {
        String name = author == null ? "" : author.trim();
        if (name.length() == 0) {
            return NONE;
        }
        return new ChatReplyReference(ChatMessageIds.NONE, name,
                excerptOf(message), authorColor);
    }

    public static ChatReplyReference forward(long messageId, String author,
                                             int authorColor, String link) {
        String name = author == null ? "" : author.trim();
        if (messageId == ChatMessageIds.NONE || name.length() == 0
                || link == null || link.length() == 0) {
            return NONE;
        }
        return new ChatReplyReference(messageId, name, "", authorColor, null,
                false, "", false, link, false, false);
    }

    public boolean isForward() {
        return this.forwardedFrom.length() > 0;
    }

    public String getForwardedFrom() {
        return this.forwardedFrom;
    }

    public static String excerptOf(String message) {
        String text = ChatMessageValidator.oneLine(message).trim();
        if (text.length() <= MAX_EXCERPT_CHARACTERS) {
            return text;
        }
        int end = MAX_EXCERPT_CHARACTERS;
        if (Character.isHighSurrogate(text.charAt(end - 1))) {
            end--;
        }
        return text.substring(0, end).trim();
    }

    public int getAuthorColor() {
        return this.authorColor;
    }

    public boolean exists() {
        return this.author.length() > 0 || this.unkept;
    }

    public boolean isUnkept() {
        return this.unkept;
    }

    public boolean isAnchored() {
        return this.messageId != ChatMessageIds.NONE;
    }

    public long getMessageId() {
        return this.messageId;
    }

    public String getAuthor() {
        return this.author;
    }

    public String getExcerpt() {
        return this.excerpt;
    }
}
