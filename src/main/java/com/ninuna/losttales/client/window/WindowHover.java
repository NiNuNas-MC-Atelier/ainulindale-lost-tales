package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.mapmarker.LostTalesPointer;

public class WindowHover {
    public static final double AWAY = Double.NaN;

    public enum Kind {
        NONE,
        SNAP_ASSIST,
        PAGE,
        DIVIDER,
        BAR,
        SUB_WINDOW_RESIZE,
        SUB_WINDOW_CLOSE,
        SUB_WINDOW_GRIP,
        SUB_WINDOW_STRIP,
        SUB_WINDOW,
        RESIZE,
        TAB_ROW,
        TOOL_STRIP,
        STRIP,
        OVERLAY,
        CONTENT,
        DENT
    }

    public static final WindowHover NONE = new WindowHover(Kind.NONE);

    public final Kind kind;
    public Window window;
    public WindowFrame frame;
    public TabRow.Row row;
    public TabRow.Hit tabHit;
    public ToolStrip.Part stripPart;
    public PageOption stripOption;
    public SubWindow subWindow;
    BorderlessDent.Part dentPart;
    public boolean otherSide;
    public WindowGestures.ResizeEdge subEdge;
    public SnapAssist.Card assistCard;
    public WindowGestures.ResizeTarget resize;
    public boolean acts;
    public BarItem barItem;
    public int listRow = -1;
    public String part;
    public MenuWindow.Entry menuEntry;
    public String tip = "";
    public String greyedWhy = "";

    public WindowHover(Kind kind) {
        this.kind = kind;
    }

    public boolean is(Kind kind) {
        return this.kind == kind;
    }

    public boolean isOnRowOf(WindowFrame frame) {
        return frame != null && this.frame == frame
                && (this.kind == Kind.TAB_ROW || this.kind == Kind.STRIP
                        || this.kind == Kind.TOOL_STRIP);
    }

    public boolean acts() {
        switch (this.kind) {
            case SUB_WINDOW_CLOSE:
                return true;
            case DENT:
                return this.dentPart != null;
            case SUB_WINDOW_STRIP:
            case SUB_WINDOW_GRIP:
                return this.subWindow != null;
            case TAB_ROW:
                return !heldOnRow();
            case STRIP:
                return this.window != null && !this.window.isLocked();
            case TOOL_STRIP:
                if (this.stripPart == ToolStrip.Part.OPTION) {
                    return this.stripOption != null
                            && this.stripOption.isAvailable();
                }
                return this.stripPart != null
                        && this.stripPart != ToolStrip.Part.FIELD
                        && !ToolStrip.heldByPadlock(this.stripPart, this.window)
                        && ToolStrip.greyedWhy(this.stripPart,
                                this.window).length() == 0;
            case SNAP_ASSIST:
                return this.assistCard != null;
            case PAGE:
            case CONTENT:
            case SUB_WINDOW:
                return this.acts;
            case DIVIDER:
                return true;
            case BAR:
                return this.listRow >= 0 || this.barItem != null
                        && this.barItem.isAvailable()
                        && this.barItem.kind != BarItem.Kind.FIELD
                        && this.barItem.kind != BarItem.Kind.WORDS;
            default:
                return false;
        }
    }

    private boolean heldOnRow() {
        if (this.window == null || !this.window.isLocked()
                || this.tabHit == null) {
            return false;
        }
        switch (this.tabHit.kind) {
            case CLOSE:
            case NEW_PAGE:
            case WINDOW_FULLSCREEN:
            case WINDOW_CLOSE:
            case GRIP:
                return true;
            default:
                return false;
        }
    }

    public LostTalesPointer.Pose pose() {
        if (this.kind == Kind.RESIZE && this.resize != null) {
            return WindowGestures.cursorPose(this.resize.edge);
        }
        if (this.kind == Kind.SUB_WINDOW_RESIZE && this.subEdge != null) {
            return WindowGestures.cursorPose(this.subEdge);
        }
        if (this.kind == Kind.DIVIDER && this.frame != null && this.frame.split != null) {
            return this.frame.split.isStacked() ? LostTalesPointer.Pose.RESIZE_VERTICAL
                    : LostTalesPointer.Pose.RESIZE_HORIZONTAL;
        }
        return acts() ? LostTalesPointer.Pose.HAND
                : LostTalesPointer.Pose.ARROW;
    }
}
