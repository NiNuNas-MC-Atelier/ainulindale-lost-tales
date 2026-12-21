package com.ninuna.losttales.client.chat;

enum ChatBodyKind {
    MESSAGE,
    COMMAND,
    ANSWER;

    boolean parsesBody() {
        return this == MESSAGE;
    }
}
