package com.ninuna.losttales.chat;

public final class ChatAction {
    private ChatAction() {}

    public static String sentence(String words) {
        String text = ChatMessageValidator.oneLine(words).trim();
        if (text.length() == 0) {
            return "";
        }
        if (Character.isLetterOrDigit(text.charAt(text.length() - 1))) {
            String closed = text + ".";
            if (ChatMessageValidator.isValid(closed)) {
                return closed;
            }
        }
        return text;
    }

    public static boolean takesActions(ChatChannel channel) {
        return channel != null && channel != ChatChannel.CONSOLE
                && channel != ChatChannel.SERVER_LOG;
    }

    public static boolean isValid(String words) {
        return ChatMessageValidator.isValid(sentence(words));
    }
}
