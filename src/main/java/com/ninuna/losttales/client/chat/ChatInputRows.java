package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatMessageValidator;
import java.util.Arrays;

final class ChatInputRows {
    interface Measure {
        int charWidth(int index);

        int tokenEnd(int index);

        int tokenWidth(int index);
    }

    private ChatInputRows() {}

    static int[] starts(String text, Measure measure, int room) {
        int[] starts = new int[4];
        int count = 1;
        int length = text == null ? 0 : text.length();
        int rowStart = 0;
        int x = 0;
        int wordStart = -1;
        int index = 0;
        while (index < length) {
            char character = text.charAt(index);
            if (character == ChatMessageValidator.PARAGRAPH_BREAK) {
                starts = add(starts, count++, index + 1);
                rowStart = index + 1;
                x = 0;
                wordStart = -1;
                index++;
                continue;
            }
            int end = measure.tokenEnd(index);
            int width;
            if (end > index) {
                width = measure.tokenWidth(index);
            } else {
                end = index + 1;
                width = measure.charWidth(index);
            }
            if (character != ' ' && x + width > room && index > rowStart) {
                int next = wordStart > rowStart ? wordStart : index;
                starts = add(starts, count++, next);
                rowStart = next;
                x = 0;
                wordStart = -1;
                index = next;
                continue;
            }
            x += width;
            if (character == ' ') {
                wordStart = end;
            }
            index = end;
        }
        return Arrays.copyOf(starts, count);
    }

    static int rowOf(int[] starts, int position) {
        int row = 0;
        while (row + 1 < starts.length && starts[row + 1] <= position) {
            row++;
        }
        return row;
    }

    static int drawnEnd(String text, int[] starts, int row) {
        int end = row + 1 < starts.length ? starts[row + 1] : text.length();
        return end > starts[row] && text.charAt(end - 1)
                == ChatMessageValidator.PARAGRAPH_BREAK ? end - 1 : end;
    }

    static int caretEnd(String text, int[] starts, int row) {
        int end = drawnEnd(text, starts, row);
        boolean wraps = row + 1 < starts.length
                && end == starts[row + 1] && end > starts[row];
        return wraps ? end - 1 : end;
    }

    private static int[] add(int[] starts, int count, int start) {
        int[] grown = count < starts.length ? starts
                : Arrays.copyOf(starts, starts.length * 2);
        grown[count] = start;
        return grown;
    }
}
