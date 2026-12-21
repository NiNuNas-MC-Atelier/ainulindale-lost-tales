package com.ninuna.losttales.chat;

// A scoped channel is one conversation per scope value, so an account with characters in two
// factions has two faction conversations.
public enum ChatChannelScope {
    NONE,
    FACTION,
    FELLOWSHIP;

    public boolean isScoped() {
        return this != NONE;
    }
}
