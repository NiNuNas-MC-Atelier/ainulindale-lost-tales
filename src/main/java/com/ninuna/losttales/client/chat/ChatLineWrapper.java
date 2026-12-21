package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatMessageValidator;
import com.ninuna.losttales.gui.style.FoldRule;
import com.ninuna.losttales.gui.style.LostTalesUiFading;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;

// Lays out Lost Tales chat lines in place of vanilla's wrapping. A wrapped body stays indented
// under its mark.
final class ChatLineWrapper {
    static final int MIN_BODY_WIDTH = 40;
    static final float MAX_INDENT_RATIO = 0.5F;
    private static final char FORMATTING_ESCAPE = 167;

    interface TextMetrics {
        int width(String text);
    }

    static final class Fold {
        final boolean open;
        final IChatComponent toggle;

        Fold(boolean open, IChatComponent toggle) {
            this.open = open;
            this.toggle = toggle;
        }
    }

    private ChatLineWrapper() {}

    static int roomFor(int width, float rowScale) {
        if (rowScale == 1.0F || rowScale <= 0.0F) {
            return width;
        }
        return Math.max(1, (int)Math.floor(width / rowScale));
    }

    // Returns null when it's not a Lost Tales line or the header doesn't fit, then vanilla's
    // wrapping is used.
    static List<IChatComponent> wrap(TextMetrics metrics, IChatComponent root,
                                     int width, boolean chatOpen,
                                     float headerScale, float bodyScale,
                                     float quoteScale, IChatComponent stamp) {
        return wrap(metrics, root, width, chatOpen, headerScale, bodyScale,
                quoteScale, stamp, null);
    }

    static List<IChatComponent> wrap(TextMetrics metrics, IChatComponent root,
                                     int width, boolean chatOpen,
                                     float headerScale, float bodyScale,
                                     float quoteScale, IChatComponent stamp,
                                     Fold fold) {
        if (metrics == null || root == null || width <= 0) {
            return null;
        }
        List<IChatComponent> parts = flatten(root);
        // A quote is cut to one line, so a long one doesn't push the answer down.
        int breakIndex = -1;
        for (int index = 0; index < parts.size(); index++) {
            if (ChatLayoutMarker.isLineBreak(parts.get(index))) {
                breakIndex = index;
                break;
            }
        }
        int nameColor = -1;
        int titleColor = -1;
        for (int index = 0; index < parts.size(); index++) {
            ChatHeadMarker.Data head = ChatHeadMarker.decode(
                    parts.get(index));
            if (head != null) {
                nameColor = head.nameColor & 0xFFFFFF;
                titleColor = head.titleColor & 0xFFFFFF;
                break;
            }
        }
        int bodyIndex = -1;
        for (int index = breakIndex + 1; index < parts.size(); index++) {
            if (ChatLayoutMarker.isAnchor(parts.get(index))) {
                bodyIndex = index;
                break;
            }
        }
        if (bodyIndex < 0) {
            return null;
        }
        int closedPrefix = 0;
        int openPrefix = 0;
        for (int index = breakIndex + 1; index < bodyIndex; index++) {
            IChatComponent part = parts.get(index);
            int partWidth = partWidth(metrics, part);
            if (!ChatPrefixMarker.isHidden(part, false)) {
                closedPrefix += partWidth;
            }
            if (!ChatPrefixMarker.isHidden(part, true)) {
                openPrefix += partWidth;
            }
        }
        int prefix = chatOpen ? openPrefix : closedPrefix;
        boolean opensBody = false;
        for (int index = bodyIndex + 1; index < parts.size(); index++) {
            if (ChatLayoutMarker.isBodyBreak(parts.get(index))) {
                opensBody = true;
                break;
            }
        }
        int bodyWidth = roomFor(width, bodyScale);
        int headerWidth = opensBody ? roomFor(width, headerScale) : bodyWidth;
        boolean[] dropped = new boolean[parts.size()];
        int avatarIndex = chatOpen && opensBody
                ? markAvatarHeader(parts, bodyIndex, dropped) : -1;
        if (prefix > headerWidth) {
            return null;
        }
        int maxIndent = Math.max(0, Math.min(
                Math.round(bodyWidth * MAX_INDENT_RATIO),
                bodyWidth - MIN_BODY_WIDTH));
        Builder builder = new Builder(metrics, bodyWidth, headerWidth, 0,
                Math.min(openPrefix, maxIndent), maxIndent, chatOpen,
                nameColor, titleColor);
        if (breakIndex >= 0) {
            int indent = chatOpen ? ChatReplyMarker.OPEN_INDENT : 0;
            placeLeadingRow(builder, metrics, parts, breakIndex, indent,
                    roomFor(Math.max(1, width - indent), quoteScale),
                    chatOpen);
            builder.breakLine();
        }
        for (int index = breakIndex + 1; index <= bodyIndex; index++) {
            builder.place(copy(parts.get(index)), 0);
        }
        builder.used = prefix;
        builder.lineStart = prefix;
        if (bodyIndex + 1 < parts.size()) {
            builder.ensureBodyRoom();
        }
        for (int index = bodyIndex + 1; index < parts.size(); index++) {
            IChatComponent part = parts.get(index);
            if (dropped[index]) {
                continue;
            }
            if (index == avatarIndex) {
                builder.place(ChatHeadMarker.asAvatar(part), 0);
                continue;
            }
            if (ChatLayoutMarker.isRowBreak(part)) {
                builder.breakRow();
            } else if (ChatLayoutMarker.isBodyBreak(part)) {
                if (chatOpen && stamp != null && builder.used > 0) {
                    builder.appendStamp(stamp, metrics.width(" "));
                }
                int senderColor = ChatLayoutMarker.bodyColor(part);
                builder.beginBody(senderColor < 0 ? nameColor
                        : senderColor, ChatLayoutMarker.bodyMark(part));
                builder.bodyStep = ChatLayoutMarker.bodyStep(part);
            } else if (isAtomic(part)) {
                builder.appendAtomic(part);
            } else {
                builder.appendText(part);
            }
        }
        return builder.finish(fold);
    }

    static int markAvatarHeader(List<IChatComponent> parts, int bodyIndex,
                                boolean[] dropped) {
        int bodyBreak = -1;
        for (int index = bodyIndex + 1; index < parts.size(); index++) {
            if (ChatLayoutMarker.isBodyBreak(parts.get(index))) {
                bodyBreak = index;
                break;
            }
        }
        int head = -1;
        for (int index = bodyIndex + 1; index < bodyBreak; index++) {
            if (ChatHeadMarker.decode(parts.get(index)) != null) {
                head = index;
                break;
            }
        }
        if (head < 0) {
            return -1;
        }
        if (head - 1 > bodyIndex && isBracket(parts.get(head - 1), "<")) {
            dropped[head - 1] = true;
        }
        for (int index = bodyBreak - 1; index > head; index--) {
            IChatComponent part = parts.get(index);
            if (isBracket(part, ">")) {
                dropped[index] = true;
                if (index - 1 > head
                        && ChatSpacerMarker.decode(parts.get(index - 1)) >= 0) {
                    dropped[index - 1] = true;
                }
                break;
            }
            if (part.getUnformattedTextForChat().trim().length() > 0) {
                break;
            }
        }
        return head;
    }

    private static boolean isBracket(IChatComponent part, String bracket) {
        return bracket.equals(part.getUnformattedTextForChat().trim());
    }

    private static void placeLeadingRow(Builder builder,
                                        TextMetrics metrics,
                                        List<IChatComponent> parts,
                                        int breakIndex, int indent,
                                        int width, boolean chatOpen) {
        if (indent > 0) {
            builder.place(ChatSpacerMarker.of(indent), 0);
        }
        int used = 0;
        for (int index = 0; index < breakIndex; index++) {
            IChatComponent part = parts.get(index);
            if (chatOpen && (ChatReplyMarker.isIconSlot(part)
                    || (ChatReplyMarker.isMarker(part)
                            && isBracket(part, "<")))) {
                continue;
            }
            if (chatOpen && ChatSpacerMarker.decode(part) >= 0
                    && index + 1 < breakIndex
                    && ChatReplyMarker.isMarker(parts.get(index + 1))
                    && ChatLineMark.isMark(parts.get(index + 1)
                            .getUnformattedTextForChat())) {
                part = ChatSpacerMarker.of(metrics.width(" "));
            }
            int partWidth = partWidth(metrics, part);
            if (used + partWidth <= width) {
                builder.place(copy(part), 0);
                used += partWidth;
                continue;
            }
            String text = part.getUnformattedTextForChat();
            String formatting = part.getChatStyle().getFormattingCode();
            int kept = isAtomic(part) ? 0 : fitLength(metrics, formatting,
                    text, width - used + Math.round(LostTalesUiFading.REACH));
            if (kept > 0) {
                IChatComponent piece = copy(part, text.substring(0, kept));
                builder.place(piece, 0);
                used += partWidth(metrics, piece);
            }
            builder.place(ChatReplyMarker.cutAt(indent + width,
                    indent + used), 0);
            return;
        }
    }

    static int partWidth(TextMetrics metrics, IChatComponent part) {
        int pads = ChatRunBackdrops.pads(part);
        int declared = ChatInlineIcons.declaredWidth(part);
        if (declared >= 0) {
            return declared + pads;
        }
        return metrics.width(part.getChatStyle().getFormattingCode()
                + part.getUnformattedTextForChat()) + pads;
    }

    private static boolean isAtomic(IChatComponent part) {
        if (ChatEmojiMarker.isMarker(part) || ChatHeadMarker.isMarker(part)
                || ChatSpacerMarker.isMarker(part)
                || ChatReactionMarker.isMarker(part)
                || ChatReactionMarker.isAddButton(part)) {
            return true;
        }
        ChatShowcaseMarker.Data share = ChatShowcaseMarker.decode(part);
        return share != null && share.icon;
    }

    private static List<IChatComponent> flatten(IChatComponent root) {
        List<IChatComponent> parts = new ArrayList<IChatComponent>();
        for (Object value : root) {
            if (value instanceof IChatComponent) {
                parts.add((IChatComponent)value);
            }
        }
        return parts;
    }

    private static ChatComponentText copy(IChatComponent part) {
        return copy(part, part.getUnformattedTextForChat());
    }

    private static ChatComponentText copy(IChatComponent part, String text) {
        ChatComponentText piece = new ChatComponentText(text);
        piece.setChatStyle(part.getChatStyle().createShallowCopy());
        return piece;
    }

    static String activeFormatting(String text) {
        StringBuilder active = new StringBuilder();
        for (int index = 0; index + 1 < text.length(); index++) {
            if (text.charAt(index) != FORMATTING_ESCAPE) {
                continue;
            }
            char code = Character.toLowerCase(text.charAt(index + 1));
            index++;
            if ((code >= '0' && code <= '9') || (code >= 'a' && code <= 'f')) {
                active.setLength(0);
                active.append(FORMATTING_ESCAPE).append(code);
            } else if (code == 'r') {
                active.setLength(0);
            } else if (code >= 'k' && code <= 'o') {
                active.append(FORMATTING_ESCAPE).append(code);
            }
        }
        return active.toString();
    }

    // Widths never shrink as text grows, so this bisects. A cut that would leave a stray section
    // sign is pulled back.
    static int fitLength(TextMetrics metrics, String formatting, String text,
                         int room) {
        int low = 0;
        int high = text.length();
        while (low < high) {
            int middle = (low + high + 1) >>> 1;
            if (metrics.width(formatting + text.substring(0, middle)) <= room) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        if (low > 0 && low < text.length()
                && text.charAt(low - 1) == FORMATTING_ESCAPE) {
            low--;
        }
        return low;
    }

    private static final class Builder {
        private final TextMetrics metrics;
        private final int bodyWidth;
        private int width;
        private int closedIndent;
        private int openIndent;
        private int indent;
        private final int maxIndent;
        private final int nameColor;
        private final int titleColor;
        private final List<IChatComponent> lines =
                new ArrayList<IChatComponent>();
        private ChatComponentText current = new ChatComponentText("");
        int used;
        int lineStart;
        private boolean firstLine = true;
        private boolean fresh;
        private int messageFirstRow;
        private int bodyFirstRow = -1;
        private int underFirstRow = -1;
        int bodyStep;

        Builder(TextMetrics metrics, int bodyWidth, int headerWidth,
                int closedIndent, int openIndent, int maxIndent,
                boolean chatOpen, int nameColor, int titleColor) {
            this.metrics = metrics;
            this.bodyWidth = bodyWidth;
            this.width = headerWidth;
            this.closedIndent = closedIndent;
            this.openIndent = openIndent;
            this.maxIndent = maxIndent;
            this.indent = chatOpen ? openIndent : closedIndent;
            this.nameColor = nameColor;
            this.titleColor = titleColor;
        }

        void beginBody(int senderColor, ChatLineMark mark) {
            this.width = this.bodyWidth;
            int separatorWidth = this.metrics.width(mark.separator);
            int inset = Math.min(separatorWidth, this.maxIndent);
            this.closedIndent = inset;
            this.openIndent = inset;
            this.indent = inset;
            if (this.used > 0) {
                this.lines.add(this.current);
                for (int row = this.messageFirstRow;
                     row < this.lines.size(); row++) {
                    this.lines.get(row).appendSibling(
                            ChatLayoutMarker.header());
                }
                this.current = new ChatComponentText("");
                this.firstLine = false;
            }
            this.bodyFirstRow = this.lines.size();
            this.used = 0;
            place(ChatBodyMarker.separator(mark.separator, senderColor),
                    separatorWidth);
            this.lineStart = separatorWidth;
        }

        void place(IChatComponent piece, int pieceWidth) {
            this.current.appendSibling(piece);
            this.used += pieceWidth;
            this.fresh = false;
        }

        void breakLine() {
            this.lines.add(this.current);
            this.current = new ChatComponentText("");
            this.messageFirstRow = this.lines.size();
            this.used = 0;
            this.lineStart = 0;
            this.firstLine = true;
            this.fresh = true;
        }

        void breakRow() {
            if (!this.fresh) {
                newLine();
            }
            if (this.underFirstRow < 0) {
                this.underFirstRow = this.lines.size();
            }
        }

        private void newLine() {
            this.lines.add(this.current);
            this.current = new ChatComponentText("");
            this.current.appendSibling(ChatLayoutMarker.indent(
                    this.closedIndent, this.openIndent,
                    this.nameColor, this.titleColor));
            this.used = this.indent;
            this.lineStart = this.indent;
            this.firstLine = false;
            this.fresh = true;
        }

        void ensureBodyRoom() {
            if (this.firstLine && this.width - this.used < MIN_BODY_WIDTH
                    && this.width - this.indent >= MIN_BODY_WIDTH) {
                newLine();
            }
        }

        void appendStamp(IChatComponent stamp, int gap) {
            int stampWidth = partWidth(this.metrics, stamp);
            if (this.used > this.lineStart
                    && this.used + gap + stampWidth > this.width) {
                newLine();
            } else {
                place(ChatSpacerMarker.of(gap), gap);
            }
            place(copy(stamp), stampWidth);
        }

        void appendAtomic(IChatComponent part) {
            int partWidth = partWidth(this.metrics, part);
            if (this.used > this.lineStart
                    && this.used + partWidth > this.width) {
                newLine();
            }
            place(copy(part), partWidth);
        }

        void appendText(IChatComponent part) {
            String text = part.getUnformattedTextForChat();
            int paragraph = text.indexOf(ChatMessageValidator.PARAGRAPH_BREAK);
            if (paragraph >= 0) {
                appendText(copy(part, text.substring(0, paragraph)));
                newLine();
                appendText(copy(part, text.substring(paragraph + 1)));
                return;
            }
            if (text.length() == 0) {
                place(copy(part), 0);
                return;
            }
            String formatting = part.getChatStyle().getFormattingCode();
            String consumed = "";
            String remaining = text;
            while (true) {
                if (this.fresh && remaining.startsWith(" ")) {
                    remaining = remaining.substring(1);
                }
                if (remaining.length() == 0) {
                    return;
                }
                String carried = activeFormatting(consumed);
                String candidate = carried + remaining;
                int pads = ChatRunBackdrops.pads(part, candidate);
                int candidateWidth = this.metrics.width(formatting + candidate)
                        + pads;
                if (this.used + candidateWidth <= this.width) {
                    place(copy(part, candidate), candidateWidth);
                    return;
                }
                int fit = fitLength(this.metrics, formatting, candidate,
                        this.width - this.used - pads) - carried.length();
                int breakAt = candidate.lastIndexOf(' ',
                        Math.min(candidate.length() - 1,
                                fit + carried.length())) - carried.length();
                String head;
                String tail;
                if (breakAt > 0) {
                    head = remaining.substring(0, breakAt);
                    tail = remaining.substring(breakAt + 1);
                } else if (this.used > this.lineStart) {
                    head = "";
                    tail = remaining;
                } else {
                    int cut = Math.max(1, Math.min(remaining.length(), fit));
                    if (cut < remaining.length()
                            && remaining.charAt(cut - 1) == FORMATTING_ESCAPE) {
                        cut = cut > 1 ? cut - 1 : Math.min(2, remaining.length());
                    }
                    head = remaining.substring(0, cut);
                    tail = remaining.substring(cut);
                }
                if (head.length() > 0) {
                    String piece = carried + head;
                    place(copy(part, piece),
                            this.metrics.width(formatting + piece)
                                    + ChatRunBackdrops.pads(part, piece));
                    consumed += head;
                }
                newLine();
                remaining = tail;
            }
        }

        List<IChatComponent> finish(Fold fold) {
            this.lines.add(this.current);
            if (fold != null) {
                fold(fold);
            }
            for (int row = Math.max(0, this.bodyFirstRow);
                 this.bodyFirstRow >= 0 && row < this.lines.size(); row++) {
                this.lines.get(row).appendSibling(
                        ChatLayoutMarker.bodyRow(this.bodyStep));
            }
            return this.lines;
        }

        // A message one row longer than the fold is left whole, since folding it wouldn't make it
        // any shorter.
        private void fold(Fold fold) {
            if (this.bodyFirstRow < 0 || fold.toggle == null) {
                return;
            }
            int wordsEnd = this.underFirstRow >= 0 ? this.underFirstRow
                    : this.lines.size();
            int rows = wordsEnd - this.bodyFirstRow;
            if (!FoldRule.folds(rows)) {
                return;
            }
            int kept = this.bodyFirstRow + FoldRule.shownRows(rows, fold.open);
            ChatComponentText row = new ChatComponentText("");
            row.appendSibling(ChatLayoutMarker.indent(this.closedIndent,
                    this.openIndent, this.nameColor, this.titleColor));
            row.appendSibling(copy(fold.toggle));
            List<IChatComponent> under = new ArrayList<IChatComponent>(
                    this.lines.subList(wordsEnd, this.lines.size()));
            this.lines.subList(kept, this.lines.size()).clear();
            this.lines.add(row);
            this.lines.addAll(under);
        }
    }
}
