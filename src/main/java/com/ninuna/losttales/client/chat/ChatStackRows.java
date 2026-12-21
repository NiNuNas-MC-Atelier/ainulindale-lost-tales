package com.ninuna.losttales.client.chat;

import java.util.Arrays;
import java.util.List;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.util.IChatComponent;

public final class ChatStackRows {
    static final int LINE_HEIGHT = LostTalesChatOverlayRenderer.LINE_HEIGHT;
    static final int SPACER_HEIGHT = (2 * LINE_HEIGHT + 1) / 3;
    private static final int INITIAL_CAPACITY = 32;

    private int[] tops = new int[INITIAL_CAPACITY + 1];
    private int count;
    private Object source;
    private int sourceSize;
    private int dividerIndex = -1;
    private int dividerGapBelow;
    private int reactionHeight;
    private boolean chatOpen = true;
    private int speakerHeight;
    private int quoteHeight;
    private int messageHeight;
    private int nearHeight;
    private int farHeight;

    public void reset(List<ChatLine> lines, int dividerIndex, boolean chatOpen) {
        this.chatOpen = chatOpen;
        reset(lines, dividerIndex);
    }

    public void reset(List<ChatLine> lines, int dividerIndex) {
        this.source = lines;
        this.sourceSize = lines == null ? 0 : lines.size();
        this.dividerIndex = dividerIndex;
        this.dividerGapBelow = dividerIndex >= 0
                ? gapBeside(lines, dividerIndex) : 0;
        this.reactionHeight = reactionRowHeight();
        this.speakerHeight = speakerRowHeight(this.chatOpen);
        this.quoteHeight = quoteRowHeight(this.chatOpen);
        this.messageHeight = messageRowHeight(this.chatOpen);
        this.nearHeight = messageRowHeight(this.chatOpen, 1);
        this.farHeight = messageRowHeight(this.chatOpen, -1);
        int rows = this.sourceSize + (dividerIndex >= 0 ? 1 : 0);
        ensureCapacity(rows);
        this.count = rows;
        this.tops[0] = 0;
        for (int row = 0; row < rows; row++) {
            int height;
            if (isDividerRow(row, dividerIndex)) {
                height = dividerHeight(lines, dividerIndex);
            } else {
                int line = LostTalesChatOverlayRenderer.lineOfRow(row,
                        dividerIndex);
                height = heightOf(lines.get(line), this.reactionHeight,
                        this.speakerHeight, this.quoteHeight,
                        this.messageHeight, this.nearHeight, this.farHeight);
            }
            this.tops[row + 1] = this.tops[row] + height;
        }
    }

    private void ensureCapacity(int rows) {
        if (this.tops.length < rows + 1) {
            this.tops = Arrays.copyOf(this.tops,
                    Math.max(rows + 1, this.tops.length * 2));
        }
    }

    public boolean describes(List<ChatLine> lines, int size, int dividerIndex,
                      boolean chatOpen) {
        return this.source == lines && this.sourceSize == size
                && this.dividerIndex == dividerIndex
                && this.chatOpen == chatOpen
                && this.reactionHeight == reactionRowHeight()
                && this.speakerHeight == speakerRowHeight(chatOpen)
                && this.quoteHeight == quoteRowHeight(chatOpen)
                && this.messageHeight == messageRowHeight(chatOpen)
                && this.nearHeight == messageRowHeight(chatOpen, 1)
                && this.farHeight == messageRowHeight(chatOpen, -1);
    }

    private static int heightOf(ChatLine line, int reactionHeight,
                                int speakerHeight, int quoteHeight,
                                int messageHeight, int nearHeight,
                                int farHeight) {
        if (ChatWindowLines.isSpacer(line)) {
            return SPACER_HEIGHT;
        }
        if (line == null) {
            return LINE_HEIGHT;
        }
        IChatComponent row = line.func_151461_a();
        if (ChatReactionMarker.isReactionRow(row)) {
            return reactionHeight;
        }
        if (ChatLayoutMarker.isHeaderRow(row)) {
            return speakerHeight;
        }
        if (ChatReplyMarker.isQuoteRow(row)) {
            return quoteHeight;
        }
        if (!ChatLayoutMarker.isBodyRow(row)) {
            return LINE_HEIGHT;
        }
        int step = ChatLayoutMarker.bodyRowStep(row);
        return step > 0 ? nearHeight : step < 0 ? farHeight : messageHeight;
    }

    static int reactionRowHeight() {
        return reactionRowHeight(LostTalesChatVisualStyle.stackSmallScale());
    }

    static int reactionRowHeight(float smallScale) {
        return Math.max(LINE_HEIGHT, (int)Math.ceil(
                ChatReactionMarker.HEIGHT * smallScale - 0.001F));
    }

    static int rowHeight(float rowScale) {
        return Math.max(1, (int)Math.ceil(LINE_HEIGHT * rowScale - 0.001F));
    }

    static int speakerRowHeight(boolean chatOpen) {
        return rowHeight(LostTalesChatVisualStyle.speakerRowScale(chatOpen));
    }

    static int quoteRowHeight(boolean chatOpen) {
        return rowHeight(LostTalesChatVisualStyle.quoteRowScale(chatOpen));
    }

    static int messageRowHeight(boolean chatOpen) {
        return rowHeight(LostTalesChatVisualStyle.messageRowScale(chatOpen));
    }

    static int messageRowHeight(boolean chatOpen, int step) {
        return rowHeight(LostTalesChatVisualStyle.messageRowScale(chatOpen, step));
    }

    static boolean isDividerRow(int row, int dividerIndex) {
        return dividerIndex >= 0 && row == dividerIndex + 1;
    }

    static int dividerHeight(List<ChatLine> lines, int dividerIndex) {
        return gapBeside(lines, dividerIndex) + LINE_HEIGHT
                + gapBeside(lines, dividerIndex + 1);
    }

    static int gapBeside(List<ChatLine> lines, int index) {
        if (lines == null || index < 0 || index >= lines.size()) {
            return 0;
        }
        return ChatWindowLines.isSpacer(lines.get(index)) ? 0 : SPACER_HEIGHT;
    }

    int dividerLineBottom() {
        return this.dividerIndex < 0 ? 0
                : top(this.dividerIndex + 1) + this.dividerGapBelow;
    }

    public int count() {
        return this.count;
    }

    public int total() {
        return this.tops[this.count];
    }

    int top(int row) {
        return this.tops[Math.max(0, Math.min(this.count, row))];
    }

    int height(int row) {
        if (row < 0 || row >= this.count) {
            return LINE_HEIGHT;
        }
        return this.tops[row + 1] - this.tops[row];
    }

    public double offsetOf(double rows) {
        double bounded = Math.max(0.0D, rows);
        int whole = (int)Math.floor(bounded);
        if (whole >= this.count) {
            return total() + (bounded - this.count) * LINE_HEIGHT;
        }
        return this.tops[whole] + (bounded - whole) * height(whole);
    }

    public double rowsAt(double pixels) {
        if (pixels <= 0.0D || this.count == 0) {
            return 0.0D;
        }
        int total = total();
        if (pixels >= total) {
            return this.count + (pixels - total) / LINE_HEIGHT;
        }
        int row = lastRowBelow(pixels);
        return row + (pixels - this.tops[row]) / (double)height(row);
    }

    int firstRowShown(int scrollRow, float offset, float strip) {
        int first = Math.max(0, Math.min(this.count, scrollRow) - 1);
        float base = top(scrollRow);
        while (first > 0 && base - top(first) + offset < strip) {
            first--;
        }
        return first;
    }

    int lastRowBelow(double limit) {
        int low = 0;
        int high = this.count - 1;
        int found = -1;
        while (low <= high) {
            int middle = (low + high) >>> 1;
            if (this.tops[middle] < limit) {
                found = middle;
                low = middle + 1;
            } else {
                high = middle - 1;
            }
        }
        return found;
    }
}
