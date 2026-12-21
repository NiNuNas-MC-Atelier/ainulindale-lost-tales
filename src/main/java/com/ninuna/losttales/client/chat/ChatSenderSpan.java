package com.ninuna.losttales.client.chat;

import net.minecraft.event.ClickEvent;
import net.minecraft.util.IChatComponent;

// Finds the sender the way vanilla marks it. EntityPlayer.func_145748_c_ puts a /msg <name> click
// on every player name, and our lines copy that, so death messages and other mods' lines read the
// same way.
final class ChatSenderSpan {

    // Vanilla's own prefix.
    static final String WHISPER_PREFIX = "/msg ";

    private ChatSenderSpan() {}

    static boolean isSenderName(IChatComponent part) {
        return suggestionOf(part) != null;
    }

    static ClickEvent suggestionOf(IChatComponent part) {
        ClickEvent click = part == null || part.getChatStyle() == null
                ? null : part.getChatStyle().getChatClickEvent();
        return click != null
                && click.getAction() == ClickEvent.Action.SUGGEST_COMMAND
                && click.getValue() != null
                && click.getValue().startsWith(WHISPER_PREFIX)
                ? click : null;
    }

    static ClickEvent findSuggestion(IChatComponent line) {
        if (line == null) {
            return null;
        }
        for (Object value : line) {
            if (value instanceof IChatComponent) {
                ClickEvent found = suggestionOf((IChatComponent)value);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    static String accountOf(String suggestion) {
        if (suggestion == null || !suggestion.startsWith(WHISPER_PREFIX)) {
            return "";
        }
        String account = suggestion.substring(WHISPER_PREFIX.length()).trim();
        int space = account.indexOf(' ');
        return space < 0 ? account : account.substring(0, space);
    }

    static String accountOf(IChatComponent part) {
        ClickEvent click = suggestionOf(part);
        return click == null ? "" : accountOf(click.getValue());
    }

    static String suggestionFor(String accountName) {
        return WHISPER_PREFIX + (accountName == null ? "" : accountName) + " ";
    }
}
