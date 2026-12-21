package com.ninuna.losttales.gui.style;

// Text longer than five rows shows four and Read more. Five rows stay whole, since folding them
// wouldn't save any room.
public final class FoldRule {
    public static final int KEPT_ROWS = 4;
    public static final String READ_MORE_KEY = "gui.losttales.read_more";
    public static final String SHOW_LESS_KEY = "gui.losttales.show_less";

    private FoldRule() {}

    public static boolean folds(int rows) {
        return rows > KEPT_ROWS + 1;
    }

    public static int shownRows(int rows, boolean open) {
        return open || !folds(rows) ? Math.max(0, rows) : KEPT_ROWS;
    }

    public static String toggleKey(boolean open) {
        return open ? SHOW_LESS_KEY : READ_MORE_KEY;
    }
}
