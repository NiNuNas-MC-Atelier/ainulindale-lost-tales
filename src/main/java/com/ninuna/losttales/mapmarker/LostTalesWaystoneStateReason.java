package com.ninuna.losttales.mapmarker;

public enum LostTalesWaystoneStateReason {
    OPENED(0, ""),
    SAVED(1, "chat.losttales.waystone.saved"),
    STALE(2, "chat.losttales.waystone.stale"),
    DENIED(3, "chat.losttales.waystone.denied"),
    INVALID_SETTINGS(4, "chat.losttales.waystone.invalid_settings"),
    PUBLIC_DENIED(5, "chat.losttales.waystone.public_denied"),
    CHARACTER_NOT_FOUND(6, "chat.losttales.waystone.character_not_found"),
    ALREADY_SHARED(7, "chat.losttales.waystone.already_shared"),
    SHARE_LIMIT(8, "chat.losttales.waystone.share_limit"),
    FELLOWSHIP_NOT_FOUND(9,
            "chat.losttales.waystone.fellowship_not_found"),
    SAVE_FAILED(10, "chat.losttales.waystone.save_failed"),
    NOT_SHARED(11, "chat.losttales.waystone.not_shared"),
    HAND_OVER_DENIED(12, "chat.losttales.waystone.hand_over_denied"),
    DESTINATIONS(13, ""),
    NO_FAST_TRAVEL(14, "chat.losttales.waystone.no_fast_travel");

    private final int networkId;
    private final String messageKey;

    LostTalesWaystoneStateReason(int networkId, String messageKey) {
        this.networkId = networkId;
        this.messageKey = messageKey;
    }

    public int getNetworkId() { return this.networkId; }

    public String getMessageKey() { return this.messageKey; }

    public boolean isRefusal() {
        return this != OPENED && this != SAVED && this != DESTINATIONS;
    }

    public static LostTalesWaystoneStateReason fromNetworkId(int id) {
        for (LostTalesWaystoneStateReason reason : values()) {
            if (reason.networkId == id) {
                return reason;
            }
        }
        return null;
    }
}
