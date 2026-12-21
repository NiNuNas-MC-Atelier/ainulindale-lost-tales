package com.ninuna.losttales.client.window;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class Window {
    private final String id;
    private final List<WindowPage> tabs = new ArrayList<WindowPage>();
    private WindowPage activeTab;
    private final List<WindowSplit> splits = new ArrayList<WindowSplit>();
    private boolean locked;
    private boolean pinnedToHud;
    private boolean pinnedToGui;
    private View view;
    private double offsetX;
    private double offsetY;
    private double ownHeight;
    private int ownWidth;
    private ScreenFill fill = ScreenFill.NONE;

    public static final class ScreenFill {
        public static final int COLUMNS = 12;
        public static final int ROWS = 2;
        private static final List<ScreenFill> NAMED = new ArrayList<ScreenFill>();
        private static final String FREE_PREFIX = "free:";

        public static final ScreenFill NONE = named("none", 0, 0, 0, 0);
        public static final ScreenFill FULL = named("full", 0, 0, 12, 2);
        public static final ScreenFill LEFT = named("left", 0, 0, 6, 2);
        public static final ScreenFill RIGHT = named("right", 6, 0, 6, 2);
        public static final ScreenFill TOP_LEFT = named("top_left", 0, 0, 6, 1);
        public static final ScreenFill TOP_RIGHT = named("top_right", 6, 0, 6, 1);
        public static final ScreenFill BOTTOM_LEFT =
                named("bottom_left", 0, 1, 6, 1);
        public static final ScreenFill BOTTOM_RIGHT =
                named("bottom_right", 6, 1, 6, 1);
        public static final ScreenFill LEFT_TWO_THIRDS =
                named("left_two_thirds", 0, 0, 8, 2);
        public static final ScreenFill RIGHT_TWO_THIRDS =
                named("right_two_thirds", 4, 0, 8, 2);
        public static final ScreenFill LEFT_THIRD =
                named("left_third", 0, 0, 4, 2);
        public static final ScreenFill CENTRE_THIRD =
                named("centre_third", 4, 0, 4, 2);
        public static final ScreenFill RIGHT_THIRD =
                named("right_third", 8, 0, 4, 2);
        public static final ScreenFill LEFT_QUARTER =
                named("left_quarter", 0, 0, 3, 2);
        public static final ScreenFill CENTRE_HALF =
                named("centre_half", 3, 0, 6, 2);
        public static final ScreenFill RIGHT_QUARTER =
                named("right_quarter", 9, 0, 3, 2);
        public static final ScreenFill CONTENT = new ScreenFill("content", 0,
                0, COLUMNS, ROWS, 0.0D, 0.0D, 1.0D, 1.0D);

        private final String id;
        private final int column;
        private final int row;
        private final int columns;
        private final int rows;
        private final double left;
        private final double top;
        private final double right;
        private final double bottom;

        private ScreenFill(String id, int column, int row, int columns,
                           int rows, double left, double top, double right,
                           double bottom) {
            this.id = id;
            this.column = column;
            this.row = row;
            this.columns = columns;
            this.rows = rows;
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }

        private static ScreenFill named(String id, int column, int row,
                                        int columns, int rows) {
            ScreenFill fill = new ScreenFill(id, column, row, columns, rows,
                    column / (double)COLUMNS, row / (double)ROWS,
                    (column + columns) / (double)COLUMNS,
                    (row + rows) / (double)ROWS);
            NAMED.add(fill);
            return fill;
        }

        public static ScreenFill free(double left, double top, double right,
                                      double bottom) {
            double l = clampShare(Math.min(left, right));
            double r = clampShare(Math.max(left, right));
            double t = clampShare(Math.min(top, bottom));
            double b = clampShare(Math.max(top, bottom));
            return new ScreenFill("", (int)Math.round(l * COLUMNS),
                    (int)Math.round(t * ROWS),
                    (int)Math.round((r - l) * COLUMNS),
                    (int)Math.round((b - t) * ROWS), l, t, r, b);
        }

        private static double clampShare(double share) {
            return Double.isNaN(share) ? 0.0D
                    : Math.max(0.0D, Math.min(1.0D, share));
        }

        public boolean isFree() { return this.id.length() == 0; }

        public String id() {
            if (!isFree()) {
                return this.id;
            }
            return FREE_PREFIX + share(this.left) + "," + share(this.top)
                    + "," + share(this.right) + "," + share(this.bottom);
        }

        private static String share(double value) {
            return String.format(java.util.Locale.ROOT, "%.5f", value);
        }

        public int column() { return this.column; }

        public int row() { return this.row; }

        public int columns() { return this.columns; }

        public int rows() { return this.rows; }

        public double leftShare() { return this.left; }
        public double topShare() { return this.top; }
        public double rightShare() { return this.right; }
        public double bottomShare() { return this.bottom; }

        public int left(int screenWidth) {
            return isFree() ? shareEdge(this.left, screenWidth)
                    : edge(this.column, COLUMNS, screenWidth);
        }

        public int width(int screenWidth) {
            int right = isFree() ? shareEdge(this.right, screenWidth)
                    : edge(this.column + this.columns, COLUMNS, screenWidth);
            return right - left(screenWidth);
        }

        public int top(int screenHeight) {
            return isFree() ? shareEdge(this.top, screenHeight)
                    : edge(this.row, ROWS, screenHeight);
        }

        public int height(int screenHeight) {
            int bottom = isFree() ? shareEdge(this.bottom, screenHeight)
                    : edge(this.row + this.rows, ROWS, screenHeight);
            return bottom - top(screenHeight);
        }

        private static int edge(int line, int lines, int size) {
            return (int)((long)size * line / lines);
        }

        private static int shareEdge(double share, int size) {
            return (int)Math.floor(share * size + 1.0E-6D);
        }

        public static ScreenFill part(String id) {
            for (ScreenFill fill : NAMED) {
                if (fill != NONE && fill.id.equals(id)) {
                    return fill;
                }
            }
            return null;
        }

        public static ScreenFill fromId(String id) {
            if (id == null) {
                return NONE;
            }
            for (ScreenFill fill : NAMED) {
                if (fill.id.equalsIgnoreCase(id)) {
                    return fill;
                }
            }
            if (id.regionMatches(true, 0, FREE_PREFIX, 0,
                    FREE_PREFIX.length())) {
                String[] edges = id.substring(FREE_PREFIX.length()).split(",");
                if (edges.length == 4) {
                    try {
                        ScreenFill fill = free(Double.parseDouble(edges[0]),
                                Double.parseDouble(edges[1]),
                                Double.parseDouble(edges[2]),
                                Double.parseDouble(edges[3]));
                        if (fill.right > fill.left && fill.bottom > fill.top) {
                            return fill;
                        }
                    } catch (NumberFormatException unreadable) {
                        // Not a part, since the window keeps its own box.
                    }
                }
            }
            return NONE;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof ScreenFill)) {
                return false;
            }
            ScreenFill that = (ScreenFill)other;
            return isFree() && that.isFree()
                    && this.left == that.left && this.top == that.top
                    && this.right == that.right && this.bottom == that.bottom;
        }

        @Override
        public int hashCode() {
            if (!isFree()) {
                return this.id.hashCode();
            }
            long bits = Double.doubleToLongBits(this.left)
                    ^ Double.doubleToLongBits(this.top) * 31L
                    ^ Double.doubleToLongBits(this.right) * 961L
                    ^ Double.doubleToLongBits(this.bottom) * 29791L;
            return (int)(bits ^ (bits >>> 32));
        }

        @Override
        public String toString() {
            return id();
        }
    }

    public Window(String id) {
        this.id = id;
    }

    public String getId() { return this.id; }
    public boolean isLocked() { return this.locked; }
    public boolean isPinnedToHud() { return this.pinnedToHud; }
    public boolean isPinnedToGui() { return this.pinnedToGui; }
    View getView() { return this.view; }
    public double getOffsetX() { return this.offsetX; }
    public double getOffsetY() { return this.offsetY; }
    public double getOwnHeight() { return this.ownHeight; }

    public int getOwnWidth() { return this.ownWidth; }

    public ScreenFill getFill() { return this.fill; }

    public boolean isFullscreen() { return this.fill == ScreenFill.FULL; }

    public List<WindowPage> getTabs() {
        return Collections.unmodifiableList(this.tabs);
    }

    public WindowPage getActiveTab() {
        return this.activeTab;
    }

    public boolean contains(WindowPage tab) {
        return tab != null && this.tabs.contains(tab);
    }

    public WindowSplit splitOf(WindowPage tab) {
        for (WindowSplit split : this.splits) {
            if (split.holds(tab)) {
                return split;
            }
        }
        return null;
    }

    public WindowSplit shownSplit() {
        return splitOf(this.activeTab);
    }

    List<WindowPage> tabs() { return this.tabs; }

    List<WindowSplit> splits() { return this.splits; }

    void setActiveTab(WindowPage tab) {
        this.activeTab = tab != null && this.tabs.contains(tab)
                ? tab : (this.tabs.isEmpty() ? null : this.tabs.get(0));
    }

    void setLocked(boolean locked) { this.locked = locked; }

    void setPinnedToHud(boolean pinned) { this.pinnedToHud = pinned; }

    void setPinnedToGui(boolean pinned) { this.pinnedToGui = pinned; }

    void setView(View view) { this.view = view; }

    void setOwnHeight(double height) { this.ownHeight = height; }

    void setOwnWidth(int width) { this.ownWidth = width; }

    void setFill(ScreenFill fill) {
        this.fill = fill == null ? ScreenFill.NONE : fill;
    }

    void setOffsets(double offsetX, double offsetY) {
        this.offsetX = offsetX;
        this.offsetY = offsetY;
    }
}
