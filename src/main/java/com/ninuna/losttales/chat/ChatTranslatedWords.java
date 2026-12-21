package com.ninuna.losttales.chat;

import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;

public final class ChatTranslatedWords {
    public static final String PREFIX = "chat.losttales.words.";

    private static final int MAX_DEPTH = 4;

    private ChatTranslatedWords() {}

    public static boolean isWords(String key) {
        return key != null && key.startsWith(PREFIX)
                && key.length() > PREFIX.length();
    }

    public static boolean isWordsComponent(IChatComponent component) {
        int[] translations = new int[1];
        return holdsOnlyWords(component, 0, translations) && translations[0] > 0;
    }

    private static boolean holdsOnlyWords(IChatComponent component, int depth,
                                          int[] translations) {
        if (component == null || depth > MAX_DEPTH
                || !component.getChatStyle().isEmpty()) {
            return false;
        }
        if (component instanceof ChatComponentTranslation) {
            ChatComponentTranslation translation = (ChatComponentTranslation)component;
            if (!isWords(translation.getKey())) {
                return false;
            }
            translations[0]++;
            Object[] arguments = translation.getFormatArgs();
            for (int index = 0; arguments != null && index < arguments.length; index++) {
                Object argument = arguments[index];
                if (!(argument instanceof String)
                        && !(argument instanceof IChatComponent
                                && holdsOnlyWords((IChatComponent)argument,
                                        depth + 1, translations))) {
                    return false;
                }
            }
        } else if (!(component instanceof ChatComponentText)) {
            return false;
        }
        for (Object sibling : component.getSiblings()) {
            if (!(sibling instanceof IChatComponent)
                    || !holdsOnlyWords((IChatComponent)sibling, depth + 1,
                            translations)) {
                return false;
            }
        }
        return true;
    }
}
