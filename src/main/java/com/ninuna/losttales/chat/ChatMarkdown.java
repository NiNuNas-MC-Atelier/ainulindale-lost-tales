package com.ninuna.losttales.chat;

import java.util.ArrayList;
import java.util.List;

public final class ChatMarkdown {
    private static final int MAX_DEPTH = 8;
    private static final String[] DELIMITERS = {
            "**", "__", "~~", "||", "*", "_", "`" };

    private ChatMarkdown() {}

    public static List<Span> parse(String message) {
        List<Span> spans = new ArrayList<Span>();
        if (message == null || message.length() == 0) {
            return spans;
        }
        scan(message, 0, Span.PLAIN, 0, spans, null);
        return spans;
    }

    public static int[] layout(String message) {
        int[] styles = new int[message == null ? 0 : message.length()];
        if (styles.length > 0) {
            scan(message, 0, Span.PLAIN, 0, null, styles);
        }
        return styles;
    }

    public static boolean hasMarkup(String message) {
        if (message == null) {
            return false;
        }
        for (int index = 0; index < DELIMITERS.length; index++) {
            if (message.indexOf(DELIMITERS[index]) >= 0) {
                return true;
            }
        }
        return false;
    }

    private static void scan(String text, int base, int style, int depth,
                             List<Span> spans, int[] styles) {
        int literalStart = 0;
        int cursor = 0;
        while (cursor < text.length()) {
            String delimiter = depth >= MAX_DEPTH ? null
                    : openerAt(text, cursor, style);
            int close = delimiter == null ? -1
                    : closerOf(text, cursor + delimiter.length(),
                            delimiter);
            if (close < 0) {
                cursor++;
                continue;
            }
            if (literalStart < cursor) {
                add(spans, styles, text, literalStart, cursor, base, style);
            }
            int innerStart = cursor + delimiter.length();
            mark(styles, base + cursor, delimiter.length(), style);
            mark(styles, base + close, delimiter.length(), style);
            String inner = text.substring(innerStart, close);
            int nested = style | styleOf(delimiter);
            if ((nested & Span.CODE) != 0) {
                add(spans, styles, text, innerStart, close, base, nested);
            } else {
                scan(inner, base + innerStart, nested, depth + 1, spans,
                        styles);
            }
            cursor = close + delimiter.length();
            literalStart = cursor;
        }
        if (literalStart < text.length()) {
            add(spans, styles, text, literalStart, text.length(), base,
                    style);
        }
    }

    private static void mark(int[] styles, int at, int length, int style) {
        if (styles == null) {
            return;
        }
        for (int index = at; index < at + length && index < styles.length;
                index++) {
            styles[index] = style | Span.MARK;
        }
    }

    private static String openerAt(String text, int index, int style) {
        for (int which = 0; which < DELIMITERS.length; which++) {
            String delimiter = DELIMITERS[which];
            if (!text.startsWith(delimiter, index)
                    || (style & styleOf(delimiter)) != 0) {
                continue;
            }
            int after = index + delimiter.length();
            if (after < text.length()
                    && !Character.isWhitespace(text.charAt(after))
                    && (!"_".equals(delimiter)
                            || opensUnderscore(text, index))) {
                return delimiter;
            }
        }
        return null;
    }

    // A two-character marker closes at the end of its run, so ***x*** closes the italic before the
    // bold.
    private static int closerOf(String text, int from, String delimiter) {
        int at = from;
        while (at < text.length()) {
            at = text.indexOf(delimiter, at);
            if (at < 0) {
                return -1;
            }
            if (at > from && !Character.isWhitespace(text.charAt(at - 1))
                    && (!"_".equals(delimiter)
                            || closesUnderscore(text, at))) {
                if (delimiter.length() > 1) {
                    char mark = delimiter.charAt(0);
                    while (at + delimiter.length() < text.length()
                            && text.charAt(at + delimiter.length())
                                    == mark) {
                        at++;
                    }
                }
                return at;
            }
            at += delimiter.length();
        }
        return -1;
    }

    private static boolean opensUnderscore(String text, int index) {
        return (index == 0 || !isWordCharacter(text.charAt(index - 1)))
                && index + 1 < text.length()
                && text.charAt(index + 1) != '_';
    }

    private static boolean closesUnderscore(String text, int index) {
        return text.charAt(index - 1) != '_'
                && (index + 1 >= text.length()
                        || !isWordCharacter(text.charAt(index + 1)));
    }

    private static boolean isWordCharacter(char character) {
        return Character.isLetterOrDigit(character) || character == '_';
    }

    private static int styleOf(String delimiter) {
        if ("**".equals(delimiter)) {
            return Span.BOLD;
        }
        if ("__".equals(delimiter)) {
            return Span.UNDERLINE;
        }
        if ("~~".equals(delimiter)) {
            return Span.STRIKETHROUGH;
        }
        if ("||".equals(delimiter)) {
            return Span.SPOILER;
        }
        return "`".equals(delimiter) ? Span.CODE : Span.ITALIC;
    }

    private static void add(List<Span> spans, int[] styles, String text,
                            int from, int to, int base, int style) {
        if (from >= to) {
            return;
        }
        if (spans != null) {
            spans.add(new Span(text.substring(from, to), style));
        }
        if (styles != null) {
            for (int index = from; index < to; index++) {
                styles[base + index] = style;
            }
        }
    }

    public static final class Span {
        public static final int PLAIN = 0;
        public static final int BOLD = 1;
        public static final int ITALIC = 2;
        public static final int STRIKETHROUGH = 4;
        public static final int CODE = 8;
        public static final int SPOILER = 16;
        public static final int UNDERLINE = 32;
        public static final int MARK = 64;

        private final String text;
        private final int style;

        Span(String text, int style) {
            this.text = text;
            this.style = style;
        }

        public String getText() {
            return this.text;
        }

        public boolean isBold() {
            return (this.style & BOLD) != 0;
        }

        public boolean isItalic() {
            return (this.style & ITALIC) != 0;
        }

        public boolean isStrikethrough() {
            return (this.style & STRIKETHROUGH) != 0;
        }

        public boolean isUnderlined() {
            return (this.style & UNDERLINE) != 0;
        }

        public boolean isCode() {
            return (this.style & CODE) != 0;
        }

        public boolean isSpoiler() {
            return (this.style & SPOILER) != 0;
        }

        public boolean isPlain() {
            return this.style == PLAIN;
        }
    }
}
