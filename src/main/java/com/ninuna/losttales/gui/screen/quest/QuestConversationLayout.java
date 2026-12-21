package com.ninuna.losttales.gui.screen.quest;

import com.ninuna.losttales.gui.style.LostTalesUiHitBox;

public final class QuestConversationLayout {

    private static final double RULE_SHARE = 0.52D;
    public static final int ROW_HEIGHT = 12;
    public static final int RULE_GAP = 9;
    public static final int NAME_GAP = 12;
    public static final int RULE_WIDTH = 1;
    public static final int RULE_MARGIN = ROW_HEIGHT;
    public static final int MARGIN = 8;

    private final int screenWidth;
    private final int screenHeight;
    private final int replies;

    public QuestConversationLayout(int screenWidth, int screenHeight,
                               int replies) {
        this.screenWidth = Math.max(0, screenWidth);
        this.screenHeight = Math.max(0, screenHeight);
        this.replies = Math.max(0, replies);
    }

    public int ruleX() {
        return (int)Math.round(this.screenWidth * RULE_SHARE);
    }

    public int centreY() {
        return this.screenHeight / 2;
    }

    public LostTalesUiHitBox rule() {
        int reach = Math.max(1, this.replies) * ROW_HEIGHT / 2 + RULE_MARGIN;
        return new LostTalesUiHitBox(ruleX(), centreY() - reach + ROW_HEIGHT / 2,
                RULE_WIDTH, reach * 2);
    }

    public LostTalesUiHitBox replyAt(int index, double chosen) {
        if (index < 0 || index >= this.replies) {
            return new LostTalesUiHitBox(0, 0, 0, 0);
        }
        double left = ruleX() + RULE_WIDTH + RULE_GAP;
        return new LostTalesUiHitBox(left,
                centreY() - ROW_HEIGHT / 2.0D + (index - chosen) * ROW_HEIGHT,
                Math.max(0, this.screenWidth - MARGIN - left), ROW_HEIGHT);
    }

    public LostTalesUiHitBox marker(int markWidth, int markHeight) {
        return new LostTalesUiHitBox(
                ruleX() - RULE_WIDTH - markWidth - 1,
                centreY() - markHeight / 2.0D, markWidth, markHeight);
    }

    public int nameRight() {
        return ruleX() - NAME_GAP;
    }

    public int nameY() {
        return centreY() - 4;
    }

    public int noteY(int index) {
        return nameY() + (Math.max(0, index) + 1) * ROW_HEIGHT;
    }

    public int nameWidth() {
        return Math.max(0, nameRight() - MARGIN);
    }

}
