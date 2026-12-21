package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.SubWindowKind;

public final class ChatSubWindows {
    public static final SubWindowKind EMOJI = kind("emoji");
    public static final SubWindowKind REACTIONS = kind("reactions");
    public static final SubWindowKind ITEMS = kind("items");
    public static final SubWindowKind MARKERS = kind("markers");
    public static final SubWindowKind QUESTS = kind("quests");
    public static final SubWindowKind CARD = kind("card");
    public static final SubWindowKind MESSAGE = kind("message");
    public static final SubWindowKind PERSON = kind("person");
    public static final SubWindowKind CHARACTERS = kind("characters");
    public static final SubWindowKind STATUS_LINE = kind("status_line");
    public static final SubWindowKind REPORT = kind("report");
    public static final SubWindowKind FORWARD = kind("forward");
    public static final SubWindowKind INBOX = kind("inbox");

    private ChatSubWindows() {}

    private static SubWindowKind kind(String id) {
        return SubWindowKind.register(id, "gui.losttales.chat.sub." + id);
    }

    static void install() {
        EMOJI.toString();
    }
}
