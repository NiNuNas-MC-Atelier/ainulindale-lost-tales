package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatAction;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatCommandText;
import com.ninuna.losttales.chat.ChatMessageValidator;
import com.ninuna.losttales.chat.ChatRolePresentation;
import com.ninuna.losttales.chat.emoji.ChatEmoji;
import com.ninuna.losttales.chat.emoji.ChatEmoticonConverter;
import com.ninuna.losttales.config.LostTalesConfig;
import java.util.Locale;

final class ChatInputRules {
    static final String ACTION_VERB = "/me";

    private ChatInputRules() {}

    static boolean isCommand(String text) {
        return text != null && text.trim().startsWith("/");
    }

    static boolean isServerCommand(String text) {
        return isCommand(text) && !isWhisperCommand(text);
    }

    static boolean isServerCommand(String text, ChatChannel channel) {
        return isServerCommand(text) && !isAction(text, channel);
    }

    static boolean isActionCommand(String text) {
        if (text == null) {
            return false;
        }
        String verb = text.trim().split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        return ACTION_VERB.equals(verb);
    }

    static boolean isAction(String text, ChatChannel channel) {
        return isActionCommand(text) && ChatAction.takesActions(channel);
    }

    static String actionWords(String command) {
        String[] parts = (command == null ? "" : command.trim())
                .split("\\s+", 2);
        return parts.length < 2 ? "" : parts[1].trim();
    }

    static boolean isWhisperCommand(String text) {
        if (text == null) {
            return false;
        }
        String verb = text.trim().split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        return verb.startsWith("/") && ChatCommandText.PRIVATE_MESSAGE_NAMES
                .contains(verb.substring(1));
    }

    static String[] whisperParts(String command) {
        return (command == null ? "" : command.trim()).split("\\s+", 3);
    }

    static int whisperMessageStart(String command) {
        String text = command == null ? "" : command;
        int index = 0;
        for (int part = 0; part < 2; part++) {
            while (index < text.length()
                    && Character.isWhitespace(text.charAt(index))) {
                index++;
            }
            while (index < text.length()
                    && !Character.isWhitespace(text.charAt(index))) {
                index++;
            }
        }
        while (index < text.length()
                && Character.isWhitespace(text.charAt(index))) {
            index++;
        }
        return index;
    }

    static boolean atMessageLimit(String text) {
        return ChatMessageValidator.visibleLength(text)
                >= ChatMessageValidator.MAX_CHARACTERS;
    }

    static String trimToLimit(String text) {
        if (text == null) {
            return "";
        }
        if (isCommand(text)) {
            return text;
        }
        String trimmed = text;
        while (trimmed.length() > 0 && ChatMessageValidator.visibleLength(
                trimmed) > ChatMessageValidator.MAX_CHARACTERS) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }

    static boolean shortcodeJustClosed(String text, int cursor) {
        if (text == null || cursor < 3 || cursor > text.length()
                || text.charAt(cursor - 1) != ':'
                || (cursor < text.length() && text.charAt(cursor) == ' ')) {
            return false;
        }
        int open = cursor - 2;
        while (open > 0 && isShortcodeNameCharacter(text.charAt(open))) {
            open--;
        }
        if (text.charAt(open) != ':' || open >= cursor - 2) {
            return false;
        }
        return ChatEmoji.fromName(text.substring(open + 1, cursor - 1)) != null;
    }

    static boolean isShortcodeNameCharacter(char character) {
        return (character >= 'a' && character <= 'z')
                || (character >= '0' && character <= '9')
                || character == '_';
    }

    static String outgoingMessage(String message) {
        if (!LostTalesConfig.enableChatEmojis
                || !LostTalesConfig.convertChatEmoticons) {
            return message;
        }
        String converted = ChatEmoticonConverter.convert(message);
        return ChatMessageValidator.isValid(converted) ? converted : message;
    }
}
