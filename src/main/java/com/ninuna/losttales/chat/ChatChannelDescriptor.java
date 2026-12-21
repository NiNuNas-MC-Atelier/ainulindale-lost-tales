package com.ninuna.losttales.chat;

public final class ChatChannelDescriptor {
    private final String id;
    private final String nameKey;
    private final String displayName;
    private final ChatPresentationMode presentation;
    private final ChatRecipientRule recipientRule;
    private final ChatChannelAccess access;
    private final int displayColor;
    private final boolean bridgeable;
    private final ChatChannelScope scope;

    public ChatChannelDescriptor(String id, String displayName,
                                 ChatPresentationMode presentation,
                                 ChatRecipientRule recipientRule,
                                 ChatChannelAccess access,
                                 int displayColor,
                                 boolean bridgeable,
                                 ChatChannelScope scope) {
        this(id, "", displayName, presentation, recipientRule, access,
                displayColor, bridgeable, scope);
    }

    ChatChannelDescriptor(String id, String nameKey, String displayName,
                          ChatPresentationMode presentation,
                          ChatRecipientRule recipientRule,
                          ChatChannelAccess access,
                          int displayColor,
                          boolean bridgeable,
                          ChatChannelScope scope) {
        if (id == null || id.trim().length() == 0) {
            throw new IllegalArgumentException("id must not be empty");
        }
        if (displayName == null || presentation == null
                || recipientRule == null || access == null) {
            throw new IllegalArgumentException(
                    "channel " + id + " is missing a field");
        }
        this.id = id.trim();
        this.nameKey = nameKey == null ? "" : nameKey;
        this.displayName = clipDisplayName(displayName);
        this.presentation = presentation;
        this.recipientRule = recipientRule;
        this.access = access;
        this.displayColor = displayColor;
        this.bridgeable = bridgeable;
        this.scope = scope == null ? ChatChannelScope.NONE : scope;
    }

    public static final int MAX_DISPLAY_NAME_LENGTH = 16;

    public static String clipDisplayName(String displayName) {
        String trimmed = displayName == null ? "" : displayName.trim();
        return trimmed.length() <= MAX_DISPLAY_NAME_LENGTH
                ? trimmed
                : trimmed.substring(0, MAX_DISPLAY_NAME_LENGTH).trim();
    }

    public String getId() { return this.id; }
    public String getNameKey() { return this.nameKey; }
    public String getDisplayName() { return this.displayName; }
    public ChatPresentationMode getPresentation() { return this.presentation; }
    public ChatRecipientRule getRecipientRule() { return this.recipientRule; }
    public ChatChannelAccess getAccess() { return this.access; }
    public int getDisplayColor() { return this.displayColor; }
    public boolean isBridgeable() { return this.bridgeable; }

    public ChatChannelScope getScope() { return this.scope; }

    @Override
    public String toString() {
        return this.id;
    }
}
