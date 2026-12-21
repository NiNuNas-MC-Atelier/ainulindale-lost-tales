package com.ninuna.losttales.chat.emoji;

import com.ninuna.losttales.chat.ChatReactionSummary;
import java.nio.charset.Charset;
import java.util.Locale;

public final class ChatForeignEmoji {
    public static final int MIN_CUSTOM_NAME_LENGTH = 2;
    public static final int MAX_CUSTOM_NAME_LENGTH = 32;
    public static final int MAX_CUSTOM_ID_DIGITS = 20;
    public static final int MAX_UNICODE_CODE_POINTS = 16;

    private static final Charset UTF_8 = Charset.forName("UTF-8");
    private static final int ZERO_WIDTH_JOINER = 0x200D;
    private static final int KEYCAP = 0x20E3;

    private ChatForeignEmoji() {}

    public static boolean isReactionKey(String key) {
        return ChatEmoji.fromName(key) != null || isForeign(key);
    }

    public static boolean isForeign(String key) {
        return isCustom(key) || isUnicode(key);
    }

    public static boolean isCustom(String key) {
        if (key == null) {
            return false;
        }
        int colon = key.indexOf(':');
        return colon > 0 && key.equals(customKey(key.substring(0, colon),
                key.substring(colon + 1)));
    }

    public static boolean isUnicode(String key) {
        return key != null && key.equals(unicodeKey(key));
    }

    public static String customKey(String name, String id) {
        if (!isCustomName(name) || !isSnowflake(id)
                || ChatEmoji.fromInputName(name.toLowerCase(Locale.ROOT)) != null) {
            return null;
        }
        return name + ':' + id;
    }

    public static String unicodeKey(String unicode) {
        if (unicode == null || unicode.length() == 0
                || unicode.getBytes(UTF_8).length
                        > ChatReactionSummary.MAX_EMOJI_BYTES
                || !isEmojiSequence(unicode)
                || registryEmojiOf(unicode) != null) {
            return null;
        }
        return unicode;
    }

    public static String restoredKey(String key) {
        if (key == null || key.length() == 0) {
            return null;
        }
        if (isReactionKey(key)) {
            return key;
        }
        ChatEmoji known;
        int colon = key.indexOf(':');
        if (colon > 0) {
            String name = key.substring(0, colon);
            if (!isCustomName(name) || !isSnowflake(key.substring(colon + 1))) {
                return null;
            }
            known = ChatEmoji.fromInputName(name.toLowerCase(Locale.ROOT));
        } else {
            if (key.getBytes(UTF_8).length > ChatReactionSummary.MAX_EMOJI_BYTES
                    || !isEmojiSequence(key)) {
                return null;
            }
            known = registryEmojiOf(key);
        }
        return known == null ? null : known.getName();
    }

    public static boolean isCustomId(String id) {
        return isSnowflake(id);
    }

    // Ignores trailing variation selectors, since Discord only adds them to some emoji.
    public static ChatEmoji registryEmojiOf(String unicode) {
        ChatEmoji.UnicodeMatch match = ChatEmoji.matchUnicode(unicode, 0);
        if (match == null) {
            return null;
        }
        int end = match.length;
        while (end < unicode.length()
                && unicode.charAt(end) == ChatEmoji.VARIATION_SELECTOR) {
            end++;
        }
        return end == unicode.length() ? match.emoji : null;
    }

    public static String label(String key) {
        ChatEmoji known = ChatEmoji.fromName(key);
        if (known != null) {
            return known.getShortcode();
        }
        if (isCustom(key)) {
            return ':' + key.substring(0, key.indexOf(':')) + ':';
        }
        if (!isUnicode(key)) {
            return "";
        }
        String hexcode = ChatEmojiShortcodes.hexcode(key);
        String name = ChatEmojiShortcodes.nameOf(hexcode);
        return name != null ? ':' + name + ':' : ":U+" + hexcode + ':';
    }

    public static String discordForm(String key) {
        ChatEmoji known = ChatEmoji.fromName(key);
        if (known != null) {
            return known.getUnicode();
        }
        return isForeign(key) ? key : "";
    }

    private static boolean isCustomName(String name) {
        if (name == null || name.length() < MIN_CUSTOM_NAME_LENGTH
                || name.length() > MAX_CUSTOM_NAME_LENGTH) {
            return false;
        }
        for (int index = 0; index < name.length(); index++) {
            char character = name.charAt(index);
            if (!(character >= 'a' && character <= 'z')
                    && !(character >= 'A' && character <= 'Z')
                    && !(character >= '0' && character <= '9')
                    && character != '_') {
                return false;
            }
        }
        return true;
    }

    private static boolean isSnowflake(String id) {
        if (id == null || id.length() == 0
                || id.length() > MAX_CUSTOM_ID_DIGITS || id.charAt(0) == '0') {
            return false;
        }
        for (int index = 0; index < id.length(); index++) {
            char character = id.charAt(index);
            if (character < '0' || character > '9') {
                return false;
            }
        }
        return true;
    }

    private static boolean isEmojiSequence(String text) {
        boolean keycap = text.indexOf(KEYCAP) >= 0;
        int count = 0;
        for (int index = 0; index < text.length(); ) {
            int codePoint = text.codePointAt(index);
            index += Character.charCount(codePoint);
            count++;
            if (count > MAX_UNICODE_CODE_POINTS) {
                return false;
            }
            if (count == 1) {
                if (!isPictograph(codePoint)
                        && !(keycap && isKeycapBase(codePoint))) {
                    return false;
                }
            } else if (!isPictograph(codePoint) && !isJoining(codePoint)) {
                return false;
            }
        }
        return count > 0;
    }

    private static boolean isPictograph(int codePoint) {
        return codePoint == 0x00A9 || codePoint == 0x00AE
                || codePoint == 0x203C || codePoint == 0x2049
                || codePoint == 0x2122 || codePoint == 0x2139
                || (codePoint >= 0x2194 && codePoint <= 0x21AA)
                || (codePoint >= 0x231A && codePoint <= 0x23FF)
                || codePoint == 0x24C2
                || (codePoint >= 0x25AA && codePoint <= 0x27BF)
                || (codePoint >= 0x2934 && codePoint <= 0x2935)
                || (codePoint >= 0x2B05 && codePoint <= 0x2B55)
                || codePoint == 0x3030 || codePoint == 0x303D
                || codePoint == 0x3297 || codePoint == 0x3299
                || (codePoint >= 0x1F000 && codePoint <= 0x1FAFF);
    }

    private static boolean isJoining(int codePoint) {
        return codePoint == ZERO_WIDTH_JOINER
                || codePoint == ChatEmoji.VARIATION_SELECTOR
                || codePoint == KEYCAP
                || (codePoint >= 0xE0020 && codePoint <= 0xE007F);
    }

    private static boolean isKeycapBase(int codePoint) {
        return (codePoint >= '0' && codePoint <= '9')
                || codePoint == '#' || codePoint == '*';
    }
}
