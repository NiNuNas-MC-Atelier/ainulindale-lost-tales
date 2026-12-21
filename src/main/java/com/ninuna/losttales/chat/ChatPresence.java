package com.ninuna.losttales.chat;

public enum ChatPresence {
    ONLINE("online"),
    AWAY("away"),
    DO_NOT_DISTURB("do_not_disturb"),
    INVISIBLE("invisible"),
    OFFLINE("offline");

    private final String id;

    ChatPresence(String id) {
        this.id = id;
    }

    public String getId() {
        return this.id;
    }

    public int code() {
        return ordinal();
    }

    public static ChatPresence fromCode(int code) {
        ChatPresence[] all = values();
        return code < 0 || code >= all.length ? null : all[code];
    }

    public static ChatPresence fromId(String id) {
        for (ChatPresence presence : values()) {
            if (presence.id.equals(id)) {
                return presence;
            }
        }
        return null;
    }

    public boolean isChoosable() {
        return this != OFFLINE;
    }

    public ChatPresence shownToOthers() {
        return this == INVISIBLE ? OFFLINE : this;
    }

    public String labelKey() {
        return "gui.losttales.chat.status." + this.id;
    }
}
