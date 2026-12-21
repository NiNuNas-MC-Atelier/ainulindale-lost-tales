package com.ninuna.losttales.chat.emoji;

import com.ninuna.losttales.util.LostTalesLog;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

// Discord's names for Unicode emoji, from emojibase's JoyPixels shortcodes. Each line is a hexcode,
// a space and the name.
// The hexcode is the code points in upper case hex, at least four digits each, joined by -, without
// U+FE0F. Blank lines and # lines are skipped.
public final class ChatEmojiShortcodes {
    static final String RESOURCE = "assets/losttales/chat/emoji/shortcodes.txt";
    static final int MAX_BYTES = 256 * 1024;
    static final int MAX_LINE_LENGTH = 192;
    static final int MAX_ENTRIES = 8192;
    static final int MAX_NAME_LENGTH = 64;

    private static final char KEYCAP = '\u20E3';
    private static final int MIN_HEX_DIGITS = 4;
    private static final int MAX_HEX_DIGITS = 6;

    private ChatEmojiShortcodes() {}

    public static String nameOf(String hexcode) {
        return hexcode == null ? null : Holder.NAMES.get(hexcode);
    }

    public static String hexcode(String unicode) {
        StringBuilder hexcode = new StringBuilder();
        if (unicode == null) {
            return "";
        }
        for (int index = 0; index < unicode.length(); ) {
            int codePoint = unicode.codePointAt(index);
            index += Character.charCount(codePoint);
            if (codePoint == ChatEmoji.VARIATION_SELECTOR) {
                continue;
            }
            if (hexcode.length() > 0) {
                hexcode.append('-');
            }
            String hex = Integer.toHexString(codePoint).toUpperCase(Locale.ROOT);
            for (int pad = hex.length(); pad < MIN_HEX_DIGITS; pad++) {
                hexcode.append('0');
            }
            hexcode.append(hex);
        }
        return hexcode.toString();
    }

    // Only a pictograph outside the basic plane, or a character that a variation selector or keycap
    // turns into an emoji, starts an emoji. Letters and signs like the copyright sign stay text.
    public static Named namedAt(String text, int index) {
        if (text == null || index < 0 || index >= text.length()
                || !startsEmoji(text, index)) {
            return null;
        }
        Named longest = null;
        int end = index;
        for (int points = 0; points < ChatForeignEmoji.MAX_UNICODE_CODE_POINTS
                && end < text.length(); points++) {
            end += Character.charCount(text.codePointAt(end));
            String name = nameOf(hexcode(text.substring(index, end)));
            if (name != null) {
                longest = new Named(name, end - index);
            }
        }
        return longest;
    }

    private static boolean startsEmoji(String text, int index) {
        if (Character.isSupplementaryCodePoint(text.codePointAt(index))) {
            return true;
        }
        int next = index + 1;
        return next < text.length() && (text.charAt(next) == ChatEmoji.VARIATION_SELECTOR
                || text.charAt(next) == KEYCAP);
    }

    public static final class Named {
        public final String name;
        public final int length;

        Named(String name, int length) {
            this.name = name;
            this.length = length;
        }
    }

    static Map<String, String> load(String resource) {
        InputStream input = null;
        try {
            input = ChatEmojiShortcodes.class.getClassLoader()
                    .getResourceAsStream(resource);
            if (input == null) {
                LostTalesLog.warning("Emoji name list %s is missing, so emoji the game lacks"
                        + " are named by their code points",
                        resource);
                return Collections.emptyMap();
            }
            return Collections.unmodifiableMap(read(input));
        } catch (IOException e) {
            LostTalesLog.warning("Could not read emoji name list %s, so emoji the game lacks"
                    + " are named by their code points: %s",
                    resource, e);
        } catch (RuntimeException e) {
            LostTalesLog.warning("Could not read emoji name list %s, so emoji the game lacks"
                    + " are named by their code points: %s",
                    resource, e);
        } finally {
            closeAfterReading(input);
        }
        return Collections.emptyMap();
    }

    static Map<String, String> read(InputStream input) throws IOException {
        Map<String, String> names = new HashMap<String, String>();
        InputStream buffered = new BufferedInputStream(input);
        StringBuilder line = new StringBuilder(MAX_LINE_LENGTH);
        boolean overlong = false;
        int bytes = 0;
        while (names.size() < MAX_ENTRIES) {
            int next = buffered.read();
            if (next >= 0 && ++bytes > MAX_BYTES) {
                break;
            }
            if (next < 0 || next == '\n') {
                if (!overlong) {
                    addEntry(line.toString(), names);
                }
                if (next < 0) {
                    break;
                }
                line.setLength(0);
                overlong = false;
            } else if (next != '\r') {
                if (line.length() < MAX_LINE_LENGTH) {
                    line.append((char)next);
                } else {
                    overlong = true;
                }
            }
        }
        return names;
    }

    private static void addEntry(String line, Map<String, String> names) {
        if (line.length() == 0 || line.charAt(0) == '#') {
            return;
        }
        int space = line.indexOf(' ');
        if (space <= 0 || line.indexOf(' ', space + 1) >= 0) {
            return;
        }
        String hexcode = line.substring(0, space);
        String name = line.substring(space + 1);
        if (isName(name) && isHexcode(hexcode) && !names.containsKey(hexcode)) {
            names.put(hexcode, name);
        }
    }

    private static boolean isName(String name) {
        if (name.length() == 0 || name.length() > MAX_NAME_LENGTH) {
            return false;
        }
        for (int index = 0; index < name.length(); index++) {
            char character = name.charAt(index);
            if (!(character >= 'a' && character <= 'z')
                    && !(character >= '0' && character <= '9')
                    && character != '_' && character != '-') {
                return false;
            }
        }
        return true;
    }

    private static boolean isHexcode(String hexcode) {
        int[] codePoints = new int[ChatForeignEmoji.MAX_UNICODE_CODE_POINTS];
        int count = 0;
        int start = 0;
        while (true) {
            int end = hexcode.indexOf('-', start);
            if (end < 0) {
                end = hexcode.length();
            }
            int codePoint = parseCodePoint(hexcode, start, end);
            if (codePoint < 0 || count == codePoints.length) {
                return false;
            }
            codePoints[count++] = codePoint;
            if (end == hexcode.length()) {
                break;
            }
            start = end + 1;
        }
        return hexcode.equals(hexcode(new String(codePoints, 0, count)));
    }

    private static int parseCodePoint(String text, int start, int end) {
        if (end - start < MIN_HEX_DIGITS || end - start > MAX_HEX_DIGITS) {
            return -1;
        }
        int value = 0;
        for (int index = start; index < end; index++) {
            char character = text.charAt(index);
            int digit;
            if (character >= '0' && character <= '9') {
                digit = character - '0';
            } else if (character >= 'A' && character <= 'F') {
                digit = character - 'A' + 10;
            } else {
                return -1;
            }
            value = value * 16 + digit;
        }
        if (value > Character.MAX_CODE_POINT
                || (value >= Character.MIN_SURROGATE
                        && value <= Character.MAX_SURROGATE)) {
            return -1;
        }
        return value;
    }

    private static void closeAfterReading(InputStream input) {
        if (input == null) {
            return;
        }
        try {
            input.close();
        } catch (IOException ignored) {
            // The list is already read, so a failed close loses nothing.
        }
    }

    private static final class Holder {
        static final Map<String, String> NAMES = load(RESOURCE);
    }
}
