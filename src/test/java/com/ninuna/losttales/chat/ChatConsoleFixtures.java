package com.ninuna.losttales.chat;

public final class ChatConsoleFixtures {

    private ChatConsoleFixtures() {}

    public static ChatConsoleEvent entry(long id, long timestampMillis,
                                         ChatConsoleEvent.Kind kind,
                                         ChatConsoleEvent.Severity severity,
                                         String actor, String text) {
        return new ChatConsoleEvent(id, timestampMillis, kind, severity,
                actor, text, "", null, null);
    }

    public static ChatConsoleEvent command(long id, long timestampMillis,
                                           String actor, String text,
                                           String context) {
        return command(id, timestampMillis, actor, text, context, null);
    }

    public static ChatConsoleEvent command(long id, long timestampMillis,
                                           String actor, String text,
                                           String context,
                                           ChatNamedPlayer actorIdentity) {
        return new ChatConsoleEvent(id, timestampMillis,
                ChatConsoleEvent.Kind.COMMAND, ChatConsoleEvent.Severity.INFO,
                actor, text, context, actorIdentity, null);
    }
}
