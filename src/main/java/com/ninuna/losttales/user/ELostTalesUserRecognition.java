package com.ninuna.losttales.user;

import com.ninuna.losttales.chat.ChatAccountRole;

public enum ELostTalesUserRecognition {
    NONE(ChatAccountRole.NONE),
    TEAM(ChatAccountRole.TEAM);

    private final ChatAccountRole chatRole;

    ELostTalesUserRecognition(ChatAccountRole chatRole) {
        this.chatRole = chatRole;
    }

    public ChatAccountRole getChatRole() {
        return this.chatRole;
    }
}
