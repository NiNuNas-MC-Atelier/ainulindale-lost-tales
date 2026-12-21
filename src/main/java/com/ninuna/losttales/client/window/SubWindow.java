package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.MotionTransition;
import com.ninuna.losttales.gui.style.LostTalesUiButtonMotion;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;

public final class SubWindow {
    public static final int STRIP_HEIGHT = SubWindowStrip.HEIGHT;
    static final float RISE = 5.0F;

    final SubWindowKind kind;
    final String key;
    public final SubWindowContent content;
    public String parentId;
    double x;
    double y;
    int wantedWidth;
    int wantedHeight;
    double homeX;
    double homeY;
    int homeWidth;
    int homeHeight;
    LostTalesUiHitBox room;
    public double left;
    public double top;
    int width;
    int height;
    private boolean open = true;
    private final MotionTransition openness =
            new MotionTransition(MotionIds.WINDOW_SUB_OPEN);
    final LostTalesUiButtonMotion closeMotion = new LostTalesUiButtonMotion(
            LostTalesUiButtonMotion.Character.SNAP);
    float gripFade;
    long gripNanos;
    final LostTalesUiCutName.Slide nameSlide = new LostTalesUiCutName.Slide();
    double drawnLeft;
    double drawnTop;
    public float fractionX;
    public float fractionY;
    SubWindowStrip strip;
    float shownShare;
    boolean sized;
    boolean hidden;

    SubWindow(SubWindowKind kind, String key,
                    SubWindowContent content, String parentId) {
        this.kind = kind;
        this.key = key == null ? "" : key;
        this.content = content;
        this.parentId = parentId;
    }

    public boolean isOpen() {
        return this.open;
    }

    void setOpen(boolean open) {
        this.open = open;
    }

    float advanceShare(long nanos) {
        return this.openness.advance(nanos, this.open);
    }

    boolean isGone() {
        return !this.open && this.shownShare <= 0.0F;
    }

    public boolean belongsTo(String windowId) {
        return this.parentId == null ? windowId == null
                : this.parentId.equals(windowId);
    }

    void layOut(LostTalesUiHitBox room, LostTalesUiHitBox screen) {
        this.room = room;
        this.width = fitted(this.wantedWidth, minWidth(),
                (int)Math.floor(screen.width));
        this.height = fitted(this.wantedHeight, minHeight(),
                (int)Math.floor(screen.height));
        double wantedLeft = room.left + this.x;
        double wantedTop = room.top + this.y;
        this.left = screen.left + held(wantedLeft - screen.left,
                screen.width - this.width);
        this.top = screen.top + held(wantedTop - screen.top,
                screen.height - this.height);
    }

    static int fitted(int size, int min, int room) {
        return Math.max(min, Math.min(room, size));
    }

    static double held(double place, double most) {
        return Math.max(0.0D, Math.min(most, place));
    }

    LostTalesUiHitBox drawnBox() {
        return new LostTalesUiHitBox(this.drawnLeft, this.drawnTop,
                this.width, this.height);
    }

    public LostTalesUiHitBox box() {
        return new LostTalesUiHitBox(this.left, this.top, this.width,
                this.height);
    }

    public LostTalesUiHitBox wholeContentBox() {
        return new LostTalesUiHitBox(Math.floor(this.drawnLeft),
                Math.floor(this.drawnTop) + STRIP_HEIGHT, this.width,
                Math.max(0, this.height - STRIP_HEIGHT));
    }

    boolean contains(double x, double y) {
        return this.open && drawnBox().contains(x, y);
    }

    boolean stripContains(double x, double y) {
        return this.open && LostTalesUiHitBox.contains(x, y, this.drawnLeft,
                this.drawnTop, this.width, STRIP_HEIGHT);
    }

    boolean closeContains(double x, double y) {
        return onControl(this.strip == null ? null : this.strip.closeBox,
                x, y);
    }

    boolean gripContains(double x, double y) {
        return onControl(this.strip == null ? null : this.strip.gripBox,
                x, y);
    }

    private boolean onControl(LostTalesUiHitBox control, double x,
                              double y) {
        return this.open && control != null
                && control.contains(x - this.fractionX, y - this.fractionY);
    }

    WindowGestures.ResizeEdge edgeAt(double x, double y) {
        if (!this.open) {
            return null;
        }
        LostTalesUiHitBox box = drawnBox();
        if (!box.grown(WindowGestures.RESIZE_BORDER).contains(x, y)
                || box.contains(x, y)) {
            return null;
        }
        double right = box.left + box.width;
        double bottom = box.top + box.height;
        boolean onLeft = x < box.left;
        boolean onRight = x >= right;
        boolean onTop = y < box.top;
        boolean onBottom = y >= bottom;
        boolean nearLeft = x <= box.left + WindowGestures.RESIZE_CORNER;
        boolean nearRight = x >= right - WindowGestures.RESIZE_CORNER;
        boolean nearTop = y <= box.top + WindowGestures.RESIZE_CORNER;
        boolean nearBottom = y >= bottom - WindowGestures.RESIZE_CORNER;
        if ((onTop || onLeft) && nearTop && nearLeft) {
            return WindowGestures.ResizeEdge.TOP_LEFT;
        }
        if ((onTop || onRight) && nearTop && nearRight) {
            return WindowGestures.ResizeEdge.TOP_RIGHT;
        }
        if ((onBottom || onLeft) && nearBottom && nearLeft) {
            return WindowGestures.ResizeEdge.BOTTOM_LEFT;
        }
        if ((onBottom || onRight) && nearBottom && nearRight) {
            return WindowGestures.ResizeEdge.BOTTOM_RIGHT;
        }
        if (onLeft) {
            return WindowGestures.ResizeEdge.LEFT;
        }
        if (onRight) {
            return WindowGestures.ResizeEdge.RIGHT;
        }
        return onTop ? WindowGestures.ResizeEdge.TOP
                : WindowGestures.ResizeEdge.BOTTOM;
    }

    String title() {
        String title = this.content.stripTitle();
        return title != null ? title : this.kind.title();
    }

    int minWidth() {
        return Math.max(this.content.minWidth(), SubWindowStrip.minWidth());
    }

    int minHeight() {
        return STRIP_HEIGHT + this.content.minHeight();
    }
}
