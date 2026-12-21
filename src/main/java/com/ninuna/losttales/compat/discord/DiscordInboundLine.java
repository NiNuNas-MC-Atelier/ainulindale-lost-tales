package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.util.LostTalesWords;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class DiscordInboundLine {
    public static final DiscordInboundLine EMPTY =
            new DiscordInboundLine(Collections.<Piece>emptyList());

    private final List<Piece> pieces;
    private final String text;

    DiscordInboundLine(List<Piece> pieces) {
        this.pieces = Collections.unmodifiableList(joined(pieces));
        this.text = textOf(this.pieces);
    }

    public String getText() { return this.text; }

    public String textIn(LostTalesWords words) {
        StringBuilder text = new StringBuilder();
        for (Piece piece : this.pieces) {
            text.append(piece.isMark()
                    ? words.format(piece.key, piece.arguments.toArray())
                    : piece.words);
        }
        return text.toString();
    }

    public List<Piece> getPieces() { return this.pieces; }

    public boolean hasMarks() {
        for (Piece piece : this.pieces) {
            if (piece.isMark()) {
                return true;
            }
        }
        return false;
    }

    public static final class Piece {
        public final String words;
        public final String key;
        public final List<String> arguments;

        private Piece(String words, String key, List<String> arguments) {
            this.words = words == null ? "" : words;
            this.key = key;
            this.arguments = arguments;
        }

        static Piece plain(String words) {
            return new Piece(words, null, Collections.<String>emptyList());
        }

        static Piece mark(LostTalesWords words, String key, String... arguments) {
            String[] copied = arguments.clone();
            return new Piece(words.format(key, (Object[])copied), key,
                    Collections.unmodifiableList(Arrays.asList(copied)));
        }

        public boolean isMark() { return this.key != null; }
    }

    static String textOf(List<Piece> pieces) {
        StringBuilder text = new StringBuilder();
        for (Piece piece : pieces) {
            text.append(piece.words);
        }
        return text.toString();
    }

    static int length(List<Piece> pieces) {
        int length = 0;
        for (Piece piece : pieces) {
            length += piece.words.length();
        }
        return length;
    }

    static List<Piece> slice(List<Piece> pieces, int start, int end) {
        List<Piece> kept = new ArrayList<Piece>();
        int at = 0;
        for (Piece piece : pieces) {
            int length = piece.words.length();
            int from = Math.max(start, at);
            int to = Math.min(end, at + length);
            if (from < to) {
                kept.add(from == at && to == at + length ? piece
                        : Piece.plain(piece.words.substring(from - at, to - at)));
            }
            at += length;
        }
        return kept;
    }

    static List<Piece> trim(List<Piece> pieces) {
        String text = textOf(pieces);
        int start = 0;
        int end = text.length();
        while (start < end && text.charAt(start) <= ' ') {
            start++;
        }
        while (end > start && text.charAt(end - 1) <= ' ') {
            end--;
        }
        return slice(pieces, start, end);
    }

    private static List<Piece> joined(List<Piece> pieces) {
        List<Piece> joined = new ArrayList<Piece>(pieces.size());
        StringBuilder plain = new StringBuilder();
        for (Piece piece : pieces) {
            if (piece.words.length() == 0) {
                continue;
            }
            if (!piece.isMark()) {
                plain.append(piece.words);
                continue;
            }
            if (plain.length() > 0) {
                joined.add(Piece.plain(plain.toString()));
                plain.setLength(0);
            }
            joined.add(piece);
        }
        if (plain.length() > 0) {
            joined.add(Piece.plain(plain.toString()));
        }
        return joined;
    }
}
