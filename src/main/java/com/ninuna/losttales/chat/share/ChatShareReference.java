package com.ninuna.losttales.chat.share;

public final class ChatShareReference {
    public static final int MAX_ITEM_SLOT = 39;
    public static final int NO_SLOT = 255;
    public static final int MAX_MARKER_ID_BYTES = 256;
    public static final int MAX_QUEST_REFERENCE_BYTES = 256;

    private final ChatShareKind kind;
    private final int slot;
    private final String markerId;
    private final String questReference;

    private ChatShareReference(ChatShareKind kind, int slot,
                               String markerId, String questReference) {
        this.kind = kind;
        this.slot = slot;
        this.markerId = markerId == null ? "" : markerId;
        this.questReference = questReference == null ? "" : questReference;
    }

    public static ChatShareReference item(int slot) {
        if (!isValidItemSlot(slot) && slot != NO_SLOT) {
            throw new IllegalArgumentException("invalid item slot");
        }
        return new ChatShareReference(ChatShareKind.ITEM, slot, "", "");
    }

    public static ChatShareReference marker(String markerId) {
        String id = markerId == null ? "" : markerId.trim();
        if (id.length() > MAX_MARKER_ID_BYTES) {
            throw new IllegalArgumentException("invalid marker id");
        }
        return new ChatShareReference(ChatShareKind.MARKER, NO_SLOT, id, "");
    }

    public static ChatShareReference quest(String questReference) {
        String reference = questReference == null ? "" : questReference.trim();
        if (reference.length() > MAX_QUEST_REFERENCE_BYTES) {
            throw new IllegalArgumentException("invalid quest reference");
        }
        return new ChatShareReference(ChatShareKind.QUEST, NO_SLOT, "",
                reference);
    }

    public static ChatShareReference unresolved(ChatShareKind kind) {
        if (kind == ChatShareKind.MARKER) {
            return marker("");
        }
        return kind == ChatShareKind.QUEST ? quest("") : item(NO_SLOT);
    }

    public static boolean isValidItemSlot(int slot) {
        return slot >= 0 && slot <= MAX_ITEM_SLOT;
    }

    public ChatShareKind getKind() {
        return this.kind;
    }

    public int getSlot() {
        return this.slot;
    }

    public String getMarkerId() {
        return this.markerId;
    }

    public String getQuestReference() {
        return this.questReference;
    }

    public boolean isResolved() {
        if (this.kind == ChatShareKind.ITEM) {
            return isValidItemSlot(this.slot);
        }
        return this.kind == ChatShareKind.MARKER
                ? this.markerId.length() > 0
                : this.questReference.length() > 0;
    }
}
