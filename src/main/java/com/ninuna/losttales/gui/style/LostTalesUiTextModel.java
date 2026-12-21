package com.ninuna.losttales.gui.style;

import java.util.ArrayList;
import java.util.List;

// Words wrap at a space, and a word wider than the line breaks where it must. Widths come from a
// Measure, not Minecraft, so a test can measure in characters.
public final class LostTalesUiTextModel {
    public interface Measure {
        int width(String text);
    }

    public static final class Line {
        public final int start;
        public final int end;

        Line(int start, int end) {
            this.start = start;
            this.end = end;
        }
    }

    private final int limit;
    private String text = "";
    private int caret;
    private int anchor;

    public LostTalesUiTextModel(int limit) {
        this.limit = Math.max(0, limit);
    }

    public String text() {
        return this.text;
    }

    public void setText(String words) {
        String kept = words == null ? "" : words;
        this.text = kept.length() > this.limit
                ? kept.substring(0, this.limit) : kept;
        this.caret = this.text.length();
        this.anchor = this.caret;
    }

    public int caret() {
        return this.caret;
    }

    public boolean hasSelection() {
        return this.caret != this.anchor;
    }

    public int selectionStart() {
        return Math.min(this.caret, this.anchor);
    }

    public int selectionEnd() {
        return Math.max(this.caret, this.anchor);
    }

    public String selected() {
        return this.text.substring(selectionStart(), selectionEnd());
    }

    public void selectAll() {
        this.anchor = 0;
        this.caret = this.text.length();
    }

    public void moveTo(int index, boolean select) {
        this.caret = Math.max(0, Math.min(this.text.length(), index));
        if (!select) {
            this.anchor = this.caret;
        }
    }

    public boolean type(String typed) {
        String words = typed == null ? "" : typed;
        int start = selectionStart();
        int end = selectionEnd();
        int room = this.limit - (this.text.length() - (end - start));
        if (room <= 0 && start == end) {
            return false;
        }
        String fitted = words.length() > room
                ? words.substring(0, Math.max(0, room)) : words;
        if (fitted.length() == 0 && start == end) {
            return false;
        }
        this.text = this.text.substring(0, start) + fitted
                + this.text.substring(end);
        this.caret = start + fitted.length();
        this.anchor = this.caret;
        return true;
    }

    public boolean backspace(boolean word) {
        if (hasSelection()) {
            return type("");
        }
        if (this.caret == 0) {
            return false;
        }
        this.anchor = word ? wordStartBefore(this.caret) : this.caret - 1;
        return type("");
    }

    public boolean delete(boolean word) {
        if (hasSelection()) {
            return type("");
        }
        if (this.caret >= this.text.length()) {
            return false;
        }
        this.anchor = word ? wordEndAfter(this.caret) : this.caret + 1;
        return type("");
    }

    public void left(boolean select, boolean word) {
        if (!select && hasSelection()) {
            moveTo(selectionStart(), false);
            return;
        }
        moveTo(word ? wordStartBefore(this.caret) : this.caret - 1, select);
    }

    public void right(boolean select, boolean word) {
        if (!select && hasSelection()) {
            moveTo(selectionEnd(), false);
            return;
        }
        moveTo(word ? wordEndAfter(this.caret) : this.caret + 1, select);
    }

    private int wordStartBefore(int index) {
        int at = index;
        while (at > 0 && Character.isWhitespace(this.text.charAt(at - 1))) {
            at--;
        }
        while (at > 0 && !Character.isWhitespace(this.text.charAt(at - 1))) {
            at--;
        }
        return at;
    }

    private int wordEndAfter(int index) {
        int at = index;
        int length = this.text.length();
        while (at < length && Character.isWhitespace(this.text.charAt(at))) {
            at++;
        }
        while (at < length && !Character.isWhitespace(this.text.charAt(at))) {
            at++;
        }
        return at;
    }

    public static List<Line> wrap(String text, int width, Measure measure) {
        List<Line> lines = new ArrayList<Line>();
        int paragraph = 0;
        int length = text.length();
        while (true) {
            int stop = text.indexOf('\n', paragraph);
            if (stop < 0) {
                stop = length;
            }
            wrapParagraph(text, paragraph, stop, Math.max(1, width), measure,
                    lines);
            if (stop >= length) {
                break;
            }
            paragraph = stop + 1;
        }
        return lines;
    }

    private static void wrapParagraph(String text, int from, int to, int width,
                                      Measure measure, List<Line> lines) {
        int start = from;
        if (start >= to) {
            lines.add(new Line(start, start));
            return;
        }
        while (start < to) {
            int end = start;
            int lastSpace = -1;
            while (end < to && measure.width(text.substring(start, end + 1))
                    <= width) {
                if (text.charAt(end) == ' ') {
                    lastSpace = end;
                }
                end++;
            }
            if (end >= to) {
                lines.add(new Line(start, to));
                return;
            }
            if (text.charAt(end) == ' ') {
                lines.add(new Line(start, end));
                start = end + 1;
            } else if (lastSpace >= start) {
                lines.add(new Line(start, lastSpace));
                start = lastSpace + 1;
            } else {
                int cut = Math.max(start + 1, end);
                lines.add(new Line(start, cut));
                start = cut;
            }
        }
    }

    public static int lineOf(List<Line> lines, int index) {
        int found = 0;
        for (int at = 0; at < lines.size(); at++) {
            if (lines.get(at).start <= index) {
                found = at;
            }
        }
        return found;
    }

    public static int indexAt(String text, Line line, int x, Measure measure) {
        int best = line.start;
        int bestDistance = Integer.MAX_VALUE;
        for (int at = line.start; at <= line.end; at++) {
            int distance = Math.abs(measure.width(text.substring(line.start,
                    at)) - x);
            if (distance < bestDistance) {
                best = at;
                bestDistance = distance;
            }
        }
        return best;
    }

    public void vertical(int step, boolean select, List<Line> lines,
                         Measure measure) {
        int at = lineOf(lines, this.caret);
        int target = at + step;
        if (target < 0) {
            moveTo(0, select);
            return;
        }
        if (target >= lines.size()) {
            moveTo(this.text.length(), select);
            return;
        }
        Line line = lines.get(at);
        int x = measure.width(this.text.substring(line.start,
                Math.min(this.caret, line.end)));
        moveTo(indexAt(this.text, lines.get(target), x, measure), select);
    }

    public void lineEdge(boolean end, boolean select, List<Line> lines) {
        Line line = lines.get(lineOf(lines, this.caret));
        moveTo(end ? line.end : line.start, select);
    }
}
