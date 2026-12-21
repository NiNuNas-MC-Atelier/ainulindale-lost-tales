package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.style.LostTalesUiCaret;

final class ChatInputLine {
    static final int WELL_GAP = WindowStyle.EDGE_GAP;

    final int leftDividerX;
    final int wellLeft;
    final int wellRight;
    final int fieldLeft;
    final int fieldRight;
    final int rightDividerX;
    final int counterLeft;

    private ChatInputLine(int leftDividerX, int rightDividerX,
                          int counterLeft) {
        this.leftDividerX = leftDividerX;
        this.wellLeft = leftDividerX + WindowStyle.DIVIDER_WIDTH
                + WELL_GAP;
        this.wellRight = rightDividerX - WELL_GAP;
        this.fieldLeft = this.wellLeft + ChatInputBar.BAR_GAP;
        this.fieldRight = this.wellRight - ChatInputBar.BAR_GAP
                - LostTalesUiCaret.WIDTH;
        this.rightDividerX = rightDividerX;
        this.counterLeft = counterLeft;
    }

    static ChatInputLine between(int buttonsRight, int controlsLeft,
                                 int counterWidth) {
        int counterLeft = controlsLeft - ChatInputBar.BAR_GAP
                - Math.max(0, counterWidth);
        return new ChatInputLine(dividerAfter(buttonsRight),
                counterLeft - ChatInputBar.BAR_GAP
                        - WindowStyle.DIVIDER_WIDTH,
                counterLeft);
    }

    static int dividerAfter(int buttonsRight) {
        return buttonsRight + WindowStyle.EDGE_GAP;
    }
}

