package com.ninuna.losttales.fellowship.model;

public enum FellowshipMarkKind {
    GO_HERE(0, "go_here"),
    FELLOWSHIP(1, "fellowship");

    private final int networkId;
    private final String id;

    FellowshipMarkKind(int networkId, String id) {
        this.networkId = networkId;
        this.id = id;
    }

    public int getNetworkId() {
        return this.networkId;
    }

    public String getId() {
        return this.id;
    }

    public static FellowshipMarkKind fromNetworkId(int networkId) {
        for (FellowshipMarkKind kind : values()) {
            if (kind.networkId == networkId) {
                return kind;
            }
        }
        return null;
    }

    public static FellowshipMarkKind fromId(String id) {
        for (FellowshipMarkKind kind : values()) {
            if (kind.id.equals(id)) {
                return kind;
            }
        }
        return null;
    }
}
