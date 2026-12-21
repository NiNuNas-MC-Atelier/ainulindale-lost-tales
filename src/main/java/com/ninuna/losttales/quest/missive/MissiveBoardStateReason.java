package com.ninuna.losttales.quest.missive;

public enum MissiveBoardStateReason {
    OPENED(0, "", false),
    CHANGED(1, "", false),
    ACCEPTED(2, "gui.losttales.missive_board.said.accepted", false),
    TAKEN(3, "gui.losttales.missive_board.said.taken", false),
    PINNED(4, "gui.losttales.missive_board.said.pinned", false),
    GONE(5, "chat.losttales.missive.gone", true),
    NOTICE_CHANGED(6, "chat.losttales.missive.changed", true),
    DAMAGED(7, "chat.losttales.missive.damaged", true),
    INVENTORY_FULL(8, "chat.losttales.missive.inventory_full", true),
    BOARD_FULL(9, "chat.losttales.missive.board_full", true),
    LETTER_GONE(10, "chat.losttales.missive.letter_gone", true),
    ALREADY_ACTIVE(11, "chat.losttales.missive.already_active", false),
    ALREADY_COMPLETED(12, "chat.losttales.missive.already_completed", false),
    REFUSED(13, "chat.losttales.missive.refused", false),
    REQUIREMENTS(14, "gui.losttales.missive_board.said.requirements", false),
    NOT_NOW(15, "chat.losttales.missive.not_now", true),
    EXPIRED(16, "chat.losttales.missive.expired", true),
    TAKEN_BEFORE(17, "chat.losttales.missive.taken_before", true),
    HANDED_IN(18, "gui.losttales.missive_board.said.handed_in", false),
    NOTHING_TO_HAND_IN(19, "chat.losttales.missive.nothing_to_hand_in", true),
    CANNOT_PIN(20, "chat.losttales.missive.cannot_pin", true);

    private final int networkId;
    private final String messageKey;
    private final boolean saidInChat;

    MissiveBoardStateReason(int networkId, String messageKey,
                            boolean saidInChat) {
        this.networkId = networkId;
        this.messageKey = messageKey;
        this.saidInChat = saidInChat;
    }

    public int getNetworkId() {
        return this.networkId;
    }

    public String getMessageKey() {
        return this.messageKey;
    }

    public boolean isSaidInChat() {
        return this.saidInChat;
    }

    public boolean isAnswer() {
        return this != OPENED && this != CHANGED;
    }

    public boolean isRefusal() {
        return isAnswer() && this != ACCEPTED && this != TAKEN
                && this != PINNED && this != HANDED_IN;
    }

    public static MissiveBoardStateReason fromNetworkId(int id) {
        for (MissiveBoardStateReason reason : values()) {
            if (reason.networkId == id) {
                return reason;
            }
        }
        return null;
    }
}
