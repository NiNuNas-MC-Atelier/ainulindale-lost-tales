package com.ninuna.losttales.fellowship.model;

import java.util.Locale;

// All on for a new fellowship. LOTR's fellowship behind ours handles the two on harm.
public enum FellowshipSwitch {
    NO_FIGHTING(0, "no_fighting", false),
    NO_HIRED_HARM(1, "no_hired_harm", false),
    // Never shows a member who hides on LOTR's map. The leader sets it.
    SHOWN_ON_MAP(2, "shown_on_map", true);

    private final int networkId;
    private final String id;
    private final boolean leaderOnly;

    FellowshipSwitch(int networkId, String id, boolean leaderOnly) {
        this.networkId = networkId;
        this.id = id;
        this.leaderOnly = leaderOnly;
    }

    public int getNetworkId() {
        return this.networkId;
    }

    public String getId() {
        return this.id;
    }

    public boolean isLeaderOnly() {
        return this.leaderOnly;
    }

    public static FellowshipSwitch fromNetworkId(int networkId) {
        for (FellowshipSwitch value : values()) {
            if (value.networkId == networkId) {
                return value;
            }
        }
        return null;
    }

    public static FellowshipSwitch fromId(String id) {
        String word = id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
        for (FellowshipSwitch value : values()) {
            if (value.id.equals(word)) {
                return value;
            }
        }
        return null;
    }
}
