package com.ninuna.losttales.fellowship.sync;

public enum FellowshipMemberPresence {
    AWAY(0),
    HERE(1),
    ELSEWHERE(2),
    GHOST(3);

    private final int networkId;

    FellowshipMemberPresence(int networkId) {
        this.networkId = networkId;
    }

    public int getNetworkId() {
        return this.networkId;
    }

    public static FellowshipMemberPresence fromNetworkId(int networkId) {
        for (FellowshipMemberPresence value : values()) {
            if (value.networkId == networkId) {
                return value;
            }
        }
        return null;
    }
}
