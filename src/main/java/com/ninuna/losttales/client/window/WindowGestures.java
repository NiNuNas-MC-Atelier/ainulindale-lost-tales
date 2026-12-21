package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.client.gui.animation.LostTalesGuiAnimationSample;
import com.ninuna.losttales.client.mapmarker.LostTalesPointer;
import com.ninuna.losttales.gui.style.LostTalesUiTheme;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;

public final class WindowGestures {
    public interface Host {
        TabRow.Row rowFor(Window window, WindowFrame frame,
                          LostTalesGuiAnimationSample opening);

        LostTalesGuiAnimationSample opening();

        void selectWindow(Window window);

        void selectTab(WindowPage tab);

        void windowsMoved();

        void lockedMoveTried(Window window);
    }

    public interface ContentDrag {
        void move(double mouseX, double mouseY);

        void release();

        void cancel();

        boolean holdsPointer();

        LostTalesPointer.Pose pose();
    }

    public static final int LINE_UP_REACH = 6;

    public static final int DRAG_THRESHOLD = 4;

    public static final int DETACH_DISTANCE = 20;
    public static final int RETURN_DISTANCE = 12;
    public static final int DOCK_BAND_SLACK = 7;
    // At a screen edge the pointer can't go further, so resting there counts as the pull. The rest
    // also tells a pull from a brush.
    static final long EDGE_TEAR_NANOS = 150L * 1000000L;
    private static final int DOCK_SLACK = 24;
    static final int RESIZE_BORDER = 4;
    static final int RESIZE_CORNER = 12;
    // A band along the edge, like Windows' snap zone, so a drag doesn't have to press the border.
    static final double SNAP_REACH = 16.0D;
    static final double SNAP_CORNER_SHARE = 0.2D;
    static final double SNAP_EDGE_CORNER_SHARE = 1.0D / 12.0D;

    private final Host host;
    private Minecraft mc;
    private FontRenderer font;
    private int screenWidth;
    private int screenHeight;

    private TabDrag tabDrag;
    private WindowDrag windowDrag;
    private LockedDrag lockedDrag;
    private WindowResize windowResize;
    private FillResize fillResize;
    private ContentDrag contentDrag;
    private final SnapPreview snapPreview = new SnapPreview();
    private final SnapAssist snapAssist;

    public WindowGestures(Host host, SnapAssist snapAssist) {
        this.host = host;
        this.snapAssist = snapAssist;
    }

    public void bind(Minecraft mc, FontRenderer font, int screenWidth,
              int screenHeight) {
        this.mc = mc;
        this.font = font;
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
    }

    public boolean isDragging() {
        return (this.tabDrag != null && this.tabDrag.active)
                || this.windowDrag != null
                || (this.windowResize != null && this.windowResize.active)
                || this.fillResize != null
                || (this.contentDrag != null && this.contentDrag.holdsPointer());
    }

    public boolean isResizing() {
        return this.windowResize != null && this.windowResize.active;
    }

    public ContentDrag contentDrag() {
        return this.contentDrag;
    }

    public void startContentDrag(ContentDrag drag) {
        this.contentDrag = drag;
        if (drag != null) {
            drag.move(WindowPlacement.preciseMouseX(this.mc, this.screenWidth),
                    WindowPlacement.preciseMouseY(this.mc, this.screenHeight));
        }
    }

    public boolean isMovingWindow(String windowId) {
        return this.windowDrag != null
                && windowId.equals(this.windowDrag.windowId);
    }

    public boolean isResizingWindow(String windowId) {
        return (this.windowResize != null && this.windowResize.active
                && windowId.equals(this.windowResize.windowId))
                || (this.fillResize != null
                        && this.fillResize.ids.contains(windowId));
    }

    public TabDrag activeTabDrag() {
        return this.tabDrag != null && this.tabDrag.active ? this.tabDrag : null;
    }

    public ResizeEdge armedResizeEdge() {
        if (this.fillResize != null) {
            return this.fillResize.edge;
        }
        return this.windowResize == null ? null : this.windowResize.edge;
    }

    public void advance(int mouseX, int mouseY) {
        if (this.windowResize != null && this.windowResize.active) {
            updateResize();
        } else if (this.fillResize != null) {
            updateFillResize();
        } else if (this.contentDrag != null) {
            moveContentDrag();
        } else if (this.windowDrag != null) {
            moveDraggedWindow(mouseX, mouseY);
        } else if (this.tabDrag != null && this.tabDrag.active) {
            dragTabs(this.tabDrag, mouseX, mouseY);
        }
    }

    public void drawLineUpEdge() {
        Landing landing = activeLanding();
        if (landing == null || landing.snapTargetId == null) {
            return;
        }
        WindowFrame target = WindowFrame.find(landing.snapTargetId);
        if (target == null || !target.drawn) {
            return;
        }
        float ring = WindowPlacement.FRAME_WIDTH;
        float left = (float)target.drawnLeft();
        float right = left + (float)(target.boxRight - target.boxLeft);
        float top = (float)(target.boxTop + target.motionY);
        float bottom = (float)(target.boxBottom + target.motionY);
        int colour = LostTalesUiInk.argb(
                LostTalesUiTheme.accentRgb(), 0xFF);
        switch (landing.edge) {
            case ABOVE:
                LostTalesUiInk.fillRect(left - ring, top - ring,
                        right + ring, top, colour);
                return;
            case BELOW:
                LostTalesUiInk.fillRect(left - ring, bottom,
                        right + ring, bottom + ring, colour);
                return;
            case LEFT:
                LostTalesUiInk.fillRect(left - ring, top - ring,
                        left, bottom + ring, colour);
                return;
            default:
                LostTalesUiInk.fillRect(right, top - ring,
                        right + ring, bottom + ring, colour);
        }
    }

    public SnapPreview snapPreview() {
        return this.snapPreview;
    }

    private Landing activeLanding() {
        if (this.windowDrag != null) {
            return this.windowDrag.landing;
        }
        if (this.tabDrag != null && this.tabDrag.active
                && this.tabDrag.detachedWindowId != null) {
            return this.tabDrag.landing;
        }
        return null;
    }

    // True when a drag took the event, so vanilla's handling is skipped.
    public boolean onDragMove(int mouseX, int mouseY) {
        if (this.lockedDrag != null) {
            if (travelled(mouseX, mouseY, this.lockedDrag.pressX,
                    this.lockedDrag.pressY)) {
                Window window = WindowLayout.window(
                        this.lockedDrag.windowId);
                this.lockedDrag = null;
                if (window != null) {
                    this.host.lockedMoveTried(window);
                }
            }
            return true;
        }
        if (this.contentDrag != null) {
            moveContentDrag();
            return true;
        }
        if (this.windowResize != null) {
            updateResize();
            return true;
        }
        if (this.fillResize != null) {
            updateFillResize();
            return true;
        }
        if (this.windowDrag != null) {
            moveDraggedWindow(mouseX, mouseY);
            return true;
        }
        if (this.tabDrag != null) {
            if (!this.tabDrag.active
                    && travelled(mouseX, mouseY, this.tabDrag.pressX,
                            this.tabDrag.pressY)) {
                this.tabDrag.active = true;
            }
            if (this.tabDrag.active) {
                dragTabs(this.tabDrag, mouseX, mouseY);
            }
            return true;
        }
        return false;
    }

    private static boolean travelled(int mouseX, int mouseY, int pressX,
                                     int pressY) {
        return Math.abs(mouseX - pressX) >= DRAG_THRESHOLD
                || Math.abs(mouseY - pressY) >= DRAG_THRESHOLD;
    }

    public void onRelease() {
        this.lockedDrag = null;
        if (this.contentDrag != null) {
            ContentDrag drag = this.contentDrag;
            this.contentDrag = null;
            drag.release();
        }
        if (this.windowResize != null) {
            WindowResize resize = this.windowResize;
            this.windowResize = null;
            if (resize.moved()) {
                commitResize(resize);
            } else {
                this.snapPreview.release(false);
            }
        }
        if (this.fillResize != null) {
            boolean moved = this.fillResize.moved;
            this.fillResize = null;
            if (moved) {
                WindowLayout.persist();
            }
        }
        if (this.windowDrag != null) {
            WindowDrag drag = this.windowDrag;
            this.windowDrag = null;
            land(drag.windowId, drag.landing);
            WindowLayout.persist();
        }
        if (this.tabDrag != null) {
            TabDrag drag = this.tabDrag;
            this.tabDrag = null;
            if (drag.active) {
                dropTab(drag);
            } else if (drag.collapsesOnRelease) {
                TabSelection.selectOnly(drag.sourceWindowId, drag.tab);
            }
        }
    }

    public void cancelDrags() {
        this.lockedDrag = null;
        this.snapPreview.release(false);
        if (this.tabDrag != null && this.tabDrag.active) {
            WindowLayout.persist();
        }
        this.tabDrag = null;
        if (this.contentDrag != null) {
            ContentDrag drag = this.contentDrag;
            this.contentDrag = null;
            drag.cancel();
        }
        if (this.windowResize != null) {
            WindowResize resize = this.windowResize;
            this.windowResize = null;
            if (resize.active) {
                restoreResize(resize);
            }
        }
        if (this.fillResize != null) {
            FillResize resize = this.fillResize;
            this.fillResize = null;
            for (int index = 0; index < resize.ids.size(); index++) {
                holdFill(resize.ids.get(index), resize.starts.get(index));
            }
        }
        if (this.windowDrag != null) {
            WindowLayout.persist();
            this.windowDrag = null;
        }
    }

    private void moveContentDrag() {
        this.contentDrag.move(
                WindowPlacement.preciseMouseX(this.mc, this.screenWidth),
                WindowPlacement.preciseMouseY(this.mc, this.screenHeight));
    }

    public enum ResizeEdge {
        LEFT(true, false, true, false),
        RIGHT(true, false, false, false),
        TOP(false, true, false, true),
        BOTTOM(false, true, false, false),
        TOP_LEFT(true, true, true, true),
        TOP_RIGHT(true, true, false, true),
        BOTTOM_LEFT(true, true, true, false),
        BOTTOM_RIGHT(true, true, false, false);

        final boolean horizontal;
        final boolean vertical;
        final boolean fromLeft;
        final boolean fromTop;

        ResizeEdge(boolean horizontal, boolean vertical, boolean fromLeft,
                   boolean fromTop) {
            this.horizontal = horizontal;
            this.vertical = vertical;
            this.fromLeft = fromLeft;
            this.fromTop = fromTop;
        }
    }

    public static final class ResizeTarget {
        public final WindowFrame frame;
        public final ResizeEdge edge;

        ResizeTarget(WindowFrame frame, ResizeEdge edge) {
            this.frame = frame;
            this.edge = edge;
        }
    }

    private static final class WindowResize {
        final String windowId;
        final ResizeEdge edge;
        final double startLeft;
        final double startRight;
        final double startTop;
        final double startBottom;
        final double storedHeight;
        final int storedWidth;
        final double storedOffsetX;
        final double storedOffsetY;
        final double grabX;
        final double grabY;
        final boolean active = true;
        double left;
        double right;
        double top;
        double bottom;
        double height;
        Window.ScreenFill column = Window.ScreenFill.NONE;

        WindowResize(String windowId, ResizeEdge edge, double left,
                     double right, double top, double bottom, double grabX,
                     double grabY, double height, Window window) {
            this.windowId = windowId;
            this.edge = edge;
            this.startLeft = left;
            this.startRight = right;
            this.startTop = top;
            this.startBottom = bottom;
            this.left = left;
            this.right = right;
            this.top = top;
            this.bottom = bottom;
            this.grabX = grabX;
            this.grabY = grabY;
            this.height = height;
            this.storedHeight = window.getOwnHeight();
            this.storedWidth = window.getOwnWidth();
            this.storedOffsetX = window.getOffsetX();
            this.storedOffsetY = window.getOffsetY();
        }

        boolean moved() {
            return this.left != this.startLeft || this.right != this.startRight
                    || this.top != this.startTop
                    || this.bottom != this.startBottom;
        }
    }

    // One order for hover, cursor, press and drag, so what the pointer shows is what the press
    // does.
    public static ResizeTarget resizeUnderPointer(double mouseX, double mouseY,
                                           PointerRegions regions) {
        if (regions.containsOverlay(mouseX, mouseY)) {
            return null;
        }
        return resizeTargetAt(mouseX, mouseY);
    }

    static ResizeTarget resizeTargetAt(double mouseX, double mouseY) {
        List<WindowFrame> frames = WindowFrame.drawnFrames();
        for (int index = frames.size() - 1; index >= 0; index--) {
            WindowFrame frame = frames.get(index);
            if (coversPoint(frame, mouseX, mouseY)) {
                return null;
            }
            Window window = WindowLayout.window(frame.windowId);
            if (window == null || window.isLocked()
                    || frame.isFilledByPage()) {
                continue;
            }
            ResizeEdge edge = outOfItsOwnBox(window)
                    ? filledEdgeAt(frame, window, mouseX, mouseY)
                    : edgeAt(frame, mouseX, mouseY);
            if (edge != null) {
                return new ResizeTarget(frame, edge);
            }
        }
        return null;
    }

    static boolean coversPoint(WindowFrame frame, double mouseX,
                               double mouseY) {
        return frame.contains(mouseX, mouseY);
    }

    static ResizeEdge edgeAt(WindowFrame frame, double mouseX,
                             double mouseY) {
        double left = frame.drawnLeft();
        double right = left + (frame.boxRight - frame.boxLeft);
        double top = frame.boxTop + frame.motionY;
        double bottom = frame.boxBottom + frame.motionY;
        if (!new LostTalesUiHitBox(left, top, right - left, bottom - top)
                .grown(RESIZE_BORDER).contains(mouseX, mouseY)) {
            return null;
        }
        boolean onLeft = mouseX < left;
        boolean onRight = mouseX >= right;
        boolean onTop = mouseY < top;
        boolean onBottom = mouseY >= bottom;
        if (!onLeft && !onRight && !onTop && !onBottom) {
            return null;
        }
        boolean nearLeft = mouseX <= left + RESIZE_CORNER;
        boolean nearRight = mouseX >= right - RESIZE_CORNER;
        boolean nearTop = mouseY <= top + RESIZE_CORNER;
        boolean nearBottom = mouseY >= bottom - RESIZE_CORNER;
        if ((onTop || onLeft) && nearTop && nearLeft) {
            return ResizeEdge.TOP_LEFT;
        }
        if ((onTop || onRight) && nearTop && nearRight) {
            return ResizeEdge.TOP_RIGHT;
        }
        if ((onBottom || onLeft) && nearBottom && nearLeft) {
            return ResizeEdge.BOTTOM_LEFT;
        }
        if ((onBottom || onRight) && nearBottom && nearRight) {
            return ResizeEdge.BOTTOM_RIGHT;
        }
        if (onLeft) {
            return ResizeEdge.LEFT;
        }
        if (onRight) {
            return ResizeEdge.RIGHT;
        }
        return onTop ? ResizeEdge.TOP : ResizeEdge.BOTTOM;
    }

    static ResizeEdge filledEdgeAt(WindowFrame frame, Window window,
                                   double mouseX, double mouseY) {
        Window.ScreenFill fill = window.getFill();
        if (fill == Window.ScreenFill.NONE || frame.isFillGliding()) {
            return null;
        }
        ResizeEdge edge = edgeAt(frame, mouseX, mouseY);
        if (edge == null) {
            return null;
        }
        switch (edge) {
            case LEFT:
                return fill.leftShare() > 0.0D ? edge : null;
            case RIGHT:
                return fill.rightShare() < 1.0D ? edge : null;
            case TOP:
                return fill.topShare() > 0.0D ? edge : null;
            case BOTTOM:
                return fill.bottomShare() < 1.0D ? edge : null;
            default:
                return null;
        }
    }

    public static LostTalesPointer.Pose cursorPose(ResizeEdge edge) {
        switch (edge) {
            case LEFT:
            case RIGHT:
                return LostTalesPointer.Pose.RESIZE_HORIZONTAL;
            case TOP:
            case BOTTOM:
                return LostTalesPointer.Pose.RESIZE_VERTICAL;
            case TOP_RIGHT:
            case BOTTOM_LEFT:
                return LostTalesPointer.Pose.RESIZE_DIAGONAL;
            default:
                return LostTalesPointer.Pose.RESIZE_ANTI_DIAGONAL;
        }
    }

    public void armResize(ResizeTarget target, Window window, int mouseX,
                   int mouseY) {
        WindowFrame frame = target.frame;
        WindowLayout.raise(frame.windowId);
        this.host.selectWindow(window);
        if (Borderless.isOn(window)) {
            return;
        }
        if (outOfItsOwnBox(window)) {
            armFillResize(target.edge, window);
            return;
        }
        WindowPlacement.adoptOwnPlace(window, this.mc, this.screenWidth,
                this.screenHeight);
        double left = frame.drawnLeft();
        double right = left + (frame.boxRight - frame.boxLeft);
        double top = frame.boxTop + frame.motionY;
        double bottom = frame.boxBottom + frame.motionY;
        double pointerX = WindowPlacement.preciseMouseX(this.mc,
                this.screenWidth);
        double pointerY = WindowPlacement.preciseMouseY(this.mc,
                this.screenHeight);
        this.windowResize = new WindowResize(frame.windowId, target.edge, left,
                right, top, bottom,
                pointerX - (target.edge.fromLeft ? left : right),
                pointerY - (target.edge.fromTop ? top : bottom),
                WindowPlacement.currentHeight(window, this.mc), window);
    }

    // Written to the layout without saving, so nothing is saved or synced until the drag ends.
    private void updateResize() {
        WindowResize resize = this.windowResize;
        Window window = WindowLayout.window(resize.windowId);
        if (window == null || window.isLocked() || outOfItsOwnBox(window)) {
            this.windowResize = null;
            return;
        }
        int margin = WindowPlacement.EDGE_MARGIN;
        double minWidth = WindowPlacement.minBoxWidth(this.mc, window);
        double pointerX = WindowPlacement.preciseMouseX(this.mc,
                this.screenWidth) - resize.grabX;
        double pointerY = WindowPlacement.preciseMouseY(this.mc,
                this.screenHeight) - resize.grabY;
        resize.left = resize.startLeft;
        resize.right = resize.startRight;
        if (resize.edge.horizontal) {
            if (resize.edge.fromLeft) {
                resize.left = Math.max(margin, Math.min(
                        resize.startRight - minWidth, pointerX));
            } else {
                resize.right = Math.min(this.screenWidth - margin, Math.max(
                        resize.startLeft + minWidth, pointerX));
            }
        }
        resize.height = WindowPlacement.currentHeight(window, this.mc);
        resize.top = resize.startTop;
        resize.bottom = resize.startBottom;
        if (resize.edge.vertical) {
            double room = resize.edge.fromTop
                    ? resize.startBottom - margin
                    : this.screenHeight - margin - resize.startTop;
            double height = clampedHeight(Math.min(room, resize.edge.fromTop
                    ? resize.startBottom - pointerY
                    : pointerY - resize.startTop),
                    WindowPlacement.minHeight(this.mc));
            resize.height = height;
            if (resize.edge.fromTop) {
                resize.top = resize.startBottom - height;
            } else {
                resize.bottom = resize.startTop + height;
            }
        }
        double rawY = WindowPlacement.preciseMouseY(this.mc,
                this.screenHeight);
        boolean reaching = resize.edge == ResizeEdge.TOP
                ? rawY < SNAP_REACH
                : resize.edge == ResizeEdge.BOTTOM
                        && rawY > this.screenHeight - SNAP_REACH;
        resize.column = reaching ? WindowPlacement.columnFill(
                resize.startLeft, resize.startRight, this.screenWidth)
                : Window.ScreenFill.NONE;
        this.snapPreview.aim(resize.windowId, resize.column);
        applyLiveResize(resize, window);
    }

    static double clampedHeight(double wanted, double least) {
        return Math.max(least, Math.min(wanted, WindowLayout.MAX_WINDOW_SIZE));
    }

    private void applyLiveResize(WindowResize resize, Window window) {
        if (resize.edge.vertical) {
            WindowLayout.setWindowHeight(resize.windowId, resize.height,
                    false);
        }
        if (resize.edge.horizontal) {
            WindowLayout.setWindowWidth(resize.windowId,
                    (int)Math.round(resize.right - resize.left), false);
            if (resize.edge.fromLeft) {
                resize.left = resize.right - WindowPlacement
                        .windowWidth(window, this.mc);
            }
        }
        double baseline = resize.bottom
                - WindowPlacement.barHeight(this.mc);
        WindowLayout.setPosition(resize.windowId,
                WindowPlacement.windowPercentX(window, resize.left,
                        this.mc, this.screenWidth),
                WindowPlacement.windowPercentY(window, baseline, this.mc,
                        this.screenHeight), false);
        this.host.windowsMoved();
    }

    private void commitResize(WindowResize resize) {
        Window window = WindowLayout.window(resize.windowId);
        if (window == null) {
            this.snapPreview.release(false);
            return;
        }
        boolean column = resize.column != Window.ScreenFill.NONE;
        if (column) {
            restoreResize(resize);
            WindowLayout.setFill(resize.windowId, resize.column, false);
        } else {
            applyLiveResize(resize, window);
        }
        this.snapPreview.release(column);
        WindowLayout.persist();
    }

    private void restoreResize(WindowResize resize) {
        Window window = WindowLayout.window(resize.windowId);
        if (window == null) {
            return;
        }
        WindowLayout.setWindowHeight(resize.windowId, resize.storedHeight,
                false);
        WindowLayout.setWindowWidth(resize.windowId, resize.storedWidth,
                false);
        WindowLayout.setPosition(resize.windowId, resize.storedOffsetX,
                resize.storedOffsetY, false);
        this.host.windowsMoved();
    }

    private static final double LINE_TOLERANCE = 1.0E-4D;

    private static final class FillResize {
        final ResizeEdge edge;
        final double grab;
        final List<String> ids = new ArrayList<String>();
        final List<Window.ScreenFill> starts =
                new ArrayList<Window.ScreenFill>();
        final List<Boolean> farSides = new ArrayList<Boolean>();
        boolean moved;

        FillResize(ResizeEdge edge, double grab) {
            this.edge = edge;
            this.grab = grab;
        }

        void add(String id, Window.ScreenFill start, boolean farSide) {
            this.ids.add(id);
            this.starts.add(start);
            this.farSides.add(Boolean.valueOf(farSide));
        }
    }

    private void armFillResize(ResizeEdge edge, Window window) {
        Window.ScreenFill fill = window.getFill();
        boolean across = edge == ResizeEdge.LEFT || edge == ResizeEdge.RIGHT;
        boolean far = edge == ResizeEdge.RIGHT || edge == ResizeEdge.BOTTOM;
        double line = lineOf(fill, across, far);
        double size = across ? this.screenWidth : this.screenHeight;
        double pointer = across
                ? WindowPlacement.preciseMouseX(this.mc, this.screenWidth)
                : WindowPlacement.preciseMouseY(this.mc, this.screenHeight);
        FillResize resize = new FillResize(edge, pointer - line * size);
        resize.add(window.getId(), fill, far);
        for (Window other : WindowLayout.windows()) {
            Window.ScreenFill theirs = other.getFill();
            if (other == window || other.isLocked()
                    || theirs == Window.ScreenFill.NONE
                    || Math.abs(lineOf(theirs, across, !far) - line)
                            > LINE_TOLERANCE) {
                continue;
            }
            boolean alongside = across
                    ? theirs.topShare() < fill.bottomShare()
                            && theirs.bottomShare() > fill.topShare()
                    : theirs.leftShare() < fill.rightShare()
                            && theirs.rightShare() > fill.leftShare();
            if (alongside) {
                resize.add(other.getId(), theirs, !far);
            }
        }
        this.fillResize = resize;
    }

    private static double lineOf(Window.ScreenFill fill, boolean across,
                                 boolean far) {
        if (across) {
            return far ? fill.rightShare() : fill.leftShare();
        }
        return far ? fill.bottomShare() : fill.topShare();
    }

    private void updateFillResize() {
        FillResize resize = this.fillResize;
        boolean across = resize.edge == ResizeEdge.LEFT
                || resize.edge == ResizeEdge.RIGHT;
        double size = across ? this.screenWidth : this.screenHeight;
        if (size <= 0.0D) {
            return;
        }
        double pointer = across
                ? WindowPlacement.preciseMouseX(this.mc, this.screenWidth)
                : WindowPlacement.preciseMouseY(this.mc, this.screenHeight);
        double room = (across ? WindowPlacement.MIN_BOX_WIDTH
                : WindowPlacement.minHeight(this.mc))
                + 2.0D * WindowPlacement.EDGE_MARGIN;
        double least = room / size;
        double low = 0.0D;
        double high = 1.0D;
        for (int index = 0; index < resize.ids.size(); index++) {
            Window.ScreenFill start = resize.starts.get(index);
            if (resize.farSides.get(index).booleanValue()) {
                low = Math.max(low, lineOf(start, across, false) + least);
            } else {
                high = Math.min(high, lineOf(start, across, true) - least);
            }
        }
        if (low > high) {
            return;
        }
        double line = Math.max(low, Math.min(high,
                (pointer - resize.grab) / size));
        for (int index = 0; index < resize.ids.size(); index++) {
            Window.ScreenFill start = resize.starts.get(index);
            boolean farSide = resize.farSides.get(index).booleanValue();
            Window.ScreenFill moved = across
                    ? Window.ScreenFill.free(
                            farSide ? start.leftShare() : line,
                            start.topShare(),
                            farSide ? line : start.rightShare(),
                            start.bottomShare())
                    : Window.ScreenFill.free(start.leftShare(),
                            farSide ? start.topShare() : line,
                            start.rightShare(),
                            farSide ? line : start.bottomShare());
            holdFill(resize.ids.get(index), moved);
        }
        resize.moved = true;
        this.host.windowsMoved();
    }

    private static void holdFill(String windowId, Window.ScreenFill fill) {
        WindowLayout.setFill(windowId, fill, false);
        WindowFrame frame = WindowFrame.find(windowId);
        if (frame != null) {
            frame.holdFill(fill);
        }
    }

    enum Edge {
        ABOVE,
        BELOW,
        LEFT,
        RIGHT
    }

    static final class Landing {
        String snapTargetId;
        Edge edge = Edge.BELOW;
        Window.ScreenFill screenFill = Window.ScreenFill.NONE;
        Window.ScreenFill[] layout;
    }

    static final class WindowDrag {
        final String windowId;
        final double grabOffsetX;
        final double grabOffsetY;
        final int pressX;
        final int pressY;
        final Landing landing = new Landing();
        boolean rebased;

        WindowDrag(String windowId, double grabOffsetX, double grabOffsetY,
                   int pressX, int pressY) {
            this.windowId = windowId;
            this.grabOffsetX = grabOffsetX;
            this.grabOffsetY = grabOffsetY;
            this.pressX = pressX;
            this.pressY = pressY;
        }
    }

    public void armLockedDrag(Window window, int mouseX, int mouseY) {
        WindowLayout.raise(window.getId());
        this.lockedDrag = new LockedDrag(window.getId(), mouseX, mouseY);
    }

    private static final class LockedDrag {
        final String windowId;
        final int pressX;
        final int pressY;

        LockedDrag(String windowId, int pressX, int pressY) {
            this.windowId = windowId;
            this.pressX = pressX;
            this.pressY = pressY;
        }
    }

    public void armWindowDrag(WindowFrame frame, int mouseX, int mouseY) {
        WindowLayout.raise(frame.windowId);
        if (Borderless.isOn(WindowLayout.window(frame.windowId))) {
            return;
        }
        this.windowDrag = new WindowDrag(frame.windowId,
                WindowPlacement.preciseMouseX(this.mc, this.screenWidth)
                        - frame.boxLeft,
                WindowPlacement.preciseMouseY(this.mc, this.screenHeight)
                        - frame.baseline,
                mouseX, mouseY);
    }

    private void moveDraggedWindow(int mouseX, int mouseY) {
        Window window = WindowLayout.window(this.windowDrag.windowId);
        if (window == null || window.isLocked()) {
            this.windowDrag = null;
            this.snapPreview.release(false);
            return;
        }
        if (!this.windowDrag.rebased && outOfItsOwnBox(window)) {
            if (!travelled(mouseX, mouseY, this.windowDrag.pressX,
                    this.windowDrag.pressY)) {
                return;
            }
            holdInOwnBox(window);
        }
        carry(window, this.windowDrag.landing,
                WindowPlacement.preciseMouseX(this.mc, this.screenWidth)
                        - this.windowDrag.grabOffsetX,
                WindowPlacement.preciseMouseY(this.mc, this.screenHeight)
                        - this.windowDrag.grabOffsetY);
    }

    private void carry(Window window, Landing landing, double x,
                       double baseline) {
        WindowPlacement.adoptOwnPlace(window, this.mc, this.screenWidth,
                this.screenHeight);
        WindowPlacement.Anchor anchor = WindowPlacement.constrainWindow(
                window, this.mc, x, baseline, this.screenWidth,
                this.screenHeight);
        WindowPlacement.Anchor snapped = snapToNeighbour(window, anchor,
                landing);
        WindowLayout.setPosition(window.getId(),
                WindowPlacement.windowPercentX(window, snapped.x, this.mc,
                        this.screenWidth),
                WindowPlacement.windowPercentY(window, snapped.baseline,
                        this.mc, this.screenHeight), false);
        double pointerX = WindowPlacement.preciseMouseX(this.mc,
                this.screenWidth);
        double pointerY = WindowPlacement.preciseMouseY(this.mc,
                this.screenHeight);
        landing.screenFill = snapZoneAt(pointerX, pointerY, this.screenWidth,
                this.screenHeight, SnapLayouts.offersThirds(this.mc,
                        this.screenWidth, this.screenHeight));
        landing.layout = SnapLayouts.layoutFor(landing.screenFill);
        if (landing.screenFill != Window.ScreenFill.NONE) {
            landing.snapTargetId = null;
        }
        this.snapPreview.aim(window.getId(), landing.screenFill);
    }

    private void land(String windowId, Landing landing) {
        boolean fills = landing.screenFill != Window.ScreenFill.NONE;
        if (fills) {
            WindowLayout.raise(windowId);
            WindowLayout.setFill(windowId, landing.screenFill, false);
            this.snapAssist.offer(windowId, landing.layout,
                    landing.screenFill);
        }
        this.snapPreview.release(fills);
    }

    static Window.ScreenFill snapZoneAt(double x, double y,
                                            int screenWidth,
                                            int screenHeight,
                                            boolean thirds) {
        boolean atLeft = x < SNAP_REACH;
        boolean atRight = x > screenWidth - SNAP_REACH;
        boolean atTop = y < SNAP_REACH;
        boolean atBottom = y > screenHeight - SNAP_REACH;
        boolean nearTop = y < screenHeight * SNAP_CORNER_SHARE;
        boolean nearBottom = y > screenHeight * (1.0D - SNAP_CORNER_SHARE);
        boolean nearLeft = x < screenWidth * SNAP_EDGE_CORNER_SHARE;
        boolean nearRight = x > screenWidth * (1.0D - SNAP_EDGE_CORNER_SHARE);
        if (atLeft || atRight) {
            if (nearTop) {
                return atLeft ? Window.ScreenFill.TOP_LEFT
                        : Window.ScreenFill.TOP_RIGHT;
            }
            if (nearBottom) {
                return atLeft ? Window.ScreenFill.BOTTOM_LEFT
                        : Window.ScreenFill.BOTTOM_RIGHT;
            }
            return atLeft ? Window.ScreenFill.LEFT
                    : Window.ScreenFill.RIGHT;
        }
        if (atTop) {
            if (nearLeft || nearRight) {
                return nearLeft ? Window.ScreenFill.TOP_LEFT
                        : Window.ScreenFill.TOP_RIGHT;
            }
            if (thirds && x < screenWidth / 3.0D) {
                return Window.ScreenFill.LEFT_THIRD;
            }
            if (thirds && x >= screenWidth * 2.0D / 3.0D) {
                return Window.ScreenFill.RIGHT_THIRD;
            }
            return Window.ScreenFill.FULL;
        }
        if (atBottom) {
            return nearLeft ? Window.ScreenFill.BOTTOM_LEFT
                    : nearRight ? Window.ScreenFill.BOTTOM_RIGHT
                    : Window.ScreenFill.NONE;
        }
        return Window.ScreenFill.NONE;
    }

    private static boolean outOfItsOwnBox(Window window) {
        WindowFrame frame = WindowFrame.find(window.getId());
        return window.getFill() != Window.ScreenFill.NONE
                || (frame != null && !frame.isInOwnBox());
    }

    private void holdInOwnBox(Window window) {
        WindowFrame frame = WindowFrame.find(window.getId());
        WindowLayout.setFill(window.getId(), Window.ScreenFill.NONE,
                false);
        if (frame == null || !frame.drawn) {
            this.windowDrag.rebased = true;
            return;
        }
        double pointerX = WindowPlacement.preciseMouseX(this.mc,
                this.screenWidth);
        double pointerY = WindowPlacement.preciseMouseY(this.mc,
                this.screenHeight);
        double drawnWidth = frame.boxRight - frame.boxLeft;
        double across = drawnWidth <= 0.0D ? 0.5D : Math.max(0.0D,
                Math.min(1.0D, (pointerX - frame.boxLeft) / drawnWidth));
        int width = WindowPlacement.windowWidth(window, this.mc);
        double height = WindowPlacement.currentHeight(window, this.mc);
        int barHeight = WindowPlacement.barHeight(this.mc);
        double depth = pointerY - frame.boxTop;
        WindowDrag held = new WindowDrag(window.getId(), across * width,
                depth - (height - barHeight), this.windowDrag.pressX,
                this.windowDrag.pressY);
        held.rebased = true;
        this.windowDrag = held;
    }

    private WindowPlacement.Anchor snapToNeighbour(Window window,
                                   WindowPlacement.Anchor anchor,
                                   Landing landing) {
        int margin = WindowPlacement.WINDOW_GAP;
        int width = WindowPlacement.windowWidth(window, this.mc);
        double height = WindowPlacement.currentHeight(window, this.mc);
        int barHeight = WindowPlacement.barHeight(this.mc);
        double top = anchor.baseline - (height - barHeight);
        double bottom = anchor.baseline + barHeight;
        landing.snapTargetId = null;
        double best = Double.MAX_VALUE;
        double baseline = anchor.baseline;
        double x = anchor.x;
        List<WindowFrame> frames = WindowFrame.drawnFrames();
        for (int index = 0; index < frames.size(); index++) {
            WindowFrame frame = frames.get(index);
            Window other = WindowLayout.window(frame.windowId);
            if (other == null || other == window
                    || other.getFill() != Window.ScreenFill.NONE) {
                continue;
            }
            boolean overlapsColumn = anchor.x < frame.boxRight + margin
                    && anchor.x + width + margin > frame.boxLeft;
            if (overlapsColumn) {
                double aboveGap = Math.abs(frame.boxTop - margin - bottom);
                if (aboveGap <= LINE_UP_REACH && aboveGap < best) {
                    best = aboveGap;
                    baseline = frame.boxTop - margin - barHeight;
                    x = anchor.x;
                    landing.snapTargetId = other.getId();
                    landing.edge = Edge.ABOVE;
                }
                double belowGap = Math.abs(top - (frame.boxBottom + margin));
                if (belowGap <= LINE_UP_REACH && belowGap < best) {
                    best = belowGap;
                    baseline = frame.boxBottom + margin + (height - barHeight);
                    x = anchor.x;
                    landing.snapTargetId = other.getId();
                    landing.edge = Edge.BELOW;
                }
            }
            boolean overlapsRow = top < frame.boxBottom + margin
                    && bottom + margin > frame.boxTop;
            if (!overlapsRow) {
                continue;
            }
            double leftGap = Math.abs(
                    anchor.x + width + margin - frame.boxLeft);
            if (leftGap <= LINE_UP_REACH && leftGap < best) {
                best = leftGap;
                x = frame.boxLeft - margin - width;
                baseline = anchor.baseline;
                landing.snapTargetId = other.getId();
                landing.edge = Edge.LEFT;
            }
            double rightGap = Math.abs(
                    anchor.x - (frame.boxRight + margin));
            if (rightGap <= LINE_UP_REACH && rightGap < best) {
                best = rightGap;
                x = frame.boxRight + margin;
                baseline = anchor.baseline;
                landing.snapTargetId = other.getId();
                landing.edge = Edge.RIGHT;
            }
        }
        return WindowPlacement.constrainWindow(window, this.mc, x,
                baseline, this.screenWidth, this.screenHeight);
    }

    public static final class TabDrag {
        public final WindowPage tab;
        public final List<WindowPage> group;
        final String sourceWindowId;
        final int pressX;
        final int pressY;
        public final int grabOffsetX;
        final int grabOffsetInWindowX;
        final int grabOffsetY;
        final boolean collapsesOnRelease;
        boolean active;
        String leftRowId;
        String detachedWindowId;
        public int pointerX;
        long againstEdgeSince;
        boolean tornAtEdge;
        boolean leavingAtEdge;
        String targetWindowId;
        int targetIndex = -1;
        String splitWindowId;
        int splitEdge = -1;
        final Landing landing = new Landing();

        TabDrag(WindowPage tab, List<WindowPage> group, String sourceWindowId,
                int pressX, int pressY, int grabOffsetX,
                int grabOffsetInWindowX, int grabOffsetY,
                boolean collapsesOnRelease) {
            this.tab = tab;
            this.group = group;
            this.collapsesOnRelease = collapsesOnRelease;
            this.sourceWindowId = sourceWindowId;
            this.pressX = pressX;
            this.pressY = pressY;
            this.grabOffsetX = grabOffsetX;
            this.grabOffsetInWindowX = grabOffsetInWindowX;
            this.grabOffsetY = grabOffsetY;
        }
    }

    public static List<WindowPage> draggedGroup(Window window, WindowPage tab) {
        List<WindowPage> marked = TabSelection.selectedIn(window);
        return marked.size() > 1 && marked.contains(tab) ? marked
                : Collections.singletonList(tab);
    }

    public void armTabDrag(Window window, WindowFrame frame,
                    TabRow.Row row, WindowPage pressed,
                    List<WindowPage> group, int mouseX, int mouseY,
                    boolean collapsesOnRelease, boolean alreadyTornOff) {
        WindowLayout.raise(window.getId());
        group = withSplitPartners(window, group);
        int grabX = 0;
        int pressedX = Integer.MIN_VALUE;
        int firstOfGroupX = Integer.MIN_VALUE;
        List<TabRow.Tab> tabs = frame.tabBar.layout(this.font, row);
        for (TabRow.Tab tab : tabs) {
            if (tab.tab.equals(pressed)) {
                grabX = mouseX - (row.offsetX + tab.x);
                pressedX = tab.x;
            }
            if (firstOfGroupX == Integer.MIN_VALUE
                    && group.contains(tab.tab)) {
                firstOfGroupX = tab.x;
            }
        }
        int withinRun = pressedX == Integer.MIN_VALUE
                || firstOfGroupX == Integer.MIN_VALUE
                ? 0 : Math.max(0, pressedX - firstOfGroupX);
        TabDrag drag = new TabDrag(pressed, group, window.getId(), mouseX,
                mouseY, grabX,
                TabRow.tabRunLeftInset() + withinRun + grabX,
                mouseY - TabRow.rowTop(row.rowBottom),
                collapsesOnRelease);
        if (alreadyTornOff) {
            drag.detachedWindowId = window.getId();
        }
        this.tabDrag = drag;
    }

    static List<WindowPage> withSplitPartners(Window window, List<WindowPage> group) {
        List<WindowPage> whole = new ArrayList<WindowPage>();
        for (WindowPage tab : window.getTabs()) {
            WindowSplit split = window.splitOf(tab);
            if (group.contains(tab)
                    || split != null && group.contains(split.other(tab))) {
                whole.add(tab);
            }
        }
        return whole;
    }

    private void updateDropTarget(TabDrag drag, int mouseX, int mouseY) {
        drag.targetWindowId = null;
        drag.targetIndex = -1;
        LostTalesGuiAnimationSample opening =
                this.host.opening();
        List<Window> windows = WindowLayout.stacked();
        for (int index = windows.size() - 1; index >= 0; index--) {
            Window window = windows.get(index);
            if (window.getId().equals(drag.detachedWindowId)) {
                continue;
            }
            WindowFrame frame = WindowFrame.of(window);
            TabRow.Row row = this.host.rowFor(window, frame,
                    opening);
            if (row == null) {
                continue;
            }
            int bandOff = bandOverhang(row, mouseY);
            if (bandOff > DOCK_BAND_SLACK) {
                continue;
            }
            int left = row.offsetX + row.left - DOCK_SLACK;
            int right = row.offsetX + row.right + DOCK_SLACK;
            if (mouseX < left || mouseX >= right) {
                continue;
            }
            // The reach back in is shorter than the pull out, so a tab torn off at a row's edge
            // isn't handed straight back the next frame.
            int stripOff = stripOverhang(row, mouseX);
            if (window.getId().equals(drag.leftRowId)
                    && (drag.tornAtEdge ? stripOff > 0 || bandOff > 0
                            : pulledBeyond(stripOff, bandOff,
                                    RETURN_DISTANCE))) {
                continue;
            }
            if (window.isLocked()) {
                this.host.lockedMoveTried(window);
                return;
            }
            int runWidth = carriedTabWidth(drag, opening);
            int runLeft = mouseX - runGrabOffsetX(drag) - row.offsetX;
            drag.targetWindowId = window.getId();
            drag.targetIndex = frame.tabBar.dropIndexAt(this.font, row,
                    runLeft, runWidth);
            return;
        }
    }

    private static int bandOverhang(TabRow.Row row, int mouseY) {
        int rowTop = TabRow.rowTop(row.rowBottom);
        return overhangOf(mouseY, rowTop, row.rowBottom);
    }

    private static int stripOverhang(TabRow.Row row, int mouseX) {
        return overhangOf(mouseX, row.offsetX + row.left,
                row.offsetX + row.right);
    }

    static int overhangOf(int at, int lower, int upper) {
        return at < lower ? lower - at : at >= upper ? at - upper : 0;
    }

    private static int runGrabOffsetX(TabDrag drag) {
        return drag.grabOffsetInWindowX - TabRow.tabRunLeftInset();
    }

    public static boolean pulledBeyond(int dx, int dy, int distance) {
        return dx * dx + dy * dy >= distance * distance;
    }

    private int carriedTabWidth(TabDrag drag,
                                LostTalesGuiAnimationSample opening) {
        Window holder = WindowLayout.windowOf(drag.tab);
        if (holder == null) {
            return 0;
        }
        WindowFrame frame = WindowFrame.of(holder);
        TabRow.Row row = this.host.rowFor(holder, frame, opening);
        return row == null ? 0
                : frame.tabBar.runWidth(this.font, row, drag.group);
    }

    private void dragTabs(TabDrag drag, int mouseX, int mouseY) {
        drag.pointerX = mouseX;
        updateDropTarget(drag, mouseX, mouseY);
        Window window = WindowLayout.windowOf(drag.tab);
        if (window == null) {
            return;
        }
        if (drag.targetWindowId != null
                && !window.getId().equals(drag.targetWindowId)
                && dockInto(drag, drag.targetWindowId)) {
            return;
        }
        Window detached = WindowLayout.window(drag.detachedWindowId);
        if (detached != null) {
            carryWindow(drag, detached);
            updateSplitTarget(drag, detached);
            return;
        }
        if (hasLeftItsRow(drag, mouseX, mouseY)) {
            tearOff(drag);
            return;
        }
        slideAlongRow(drag, window);
    }

    private boolean dockInto(TabDrag drag, String targetWindowId) {
        Window target = WindowLayout.window(targetWindowId);
        if (target == null || !WindowLayout.moveTabs(drag.group,
                targetWindowId,
                listPosition(target, Collections.<WindowPage>emptyList(),
                        drag.targetIndex), false)) {
            return false;
        }
        drag.detachedWindowId = null;
        drag.againstEdgeSince = 0L;
        drag.tornAtEdge = false;
        this.snapPreview.reset();
        WindowLayout.raise(targetWindowId);
        TabSelection.selectAll(targetWindowId, drag.group);
        this.host.selectTab(drag.tab);
        return true;
    }

    private void slideAlongRow(TabDrag drag, Window window) {
        WindowFrame frame = WindowFrame.of(window);
        TabRow.Row row = this.host.rowFor(window, frame,
                this.host.opening());
        if (row == null) {
            return;
        }
        int slot = frame.tabBar.slideIndexAt(this.font, row, drag.group);
        if (slot >= 0) {
            WindowLayout.moveTabs(drag.group, window.getId(),
                    listPosition(window, drag.group, slot), false);
        }
    }

    static int listPosition(Window window, List<WindowPage> moving,
                            int visibleSlot) {
        List<WindowPage> all = window.getTabs();
        int position = 0;
        int seen = 0;
        for (int index = 0; index < all.size(); index++) {
            WindowPage tab = all.get(index);
            if (moving.contains(tab)) {
                continue;
            }
            if (tab.isAvailable()) {
                if (seen == visibleSlot) {
                    return position;
                }
                seen++;
            }
            position++;
        }
        return position;
    }

    // The pointer is measured, not the run, since the run's end tabs already touch the row's edges.
    // Not against the screen top, since a strip there lets tabs go downward like in a maximised
    // browser.
    private boolean hasLeftItsRow(TabDrag drag, int mouseX, int mouseY) {
        drag.leavingAtEdge = false;
        Window window = WindowLayout.windowOf(drag.tab);
        WindowFrame frame = window == null ? null
                : WindowFrame.of(window);
        TabRow.Row row = window == null ? null
                : this.host.rowFor(window, frame,
                        this.host.opening());
        if (row == null) {
            return true;
        }
        int dx = stripOverhang(row, mouseX);
        int dy = bandOverhang(row, mouseY);
        if (pulledBeyond(dx, dy, DETACH_DISTANCE)) {
            return true;
        }
        boolean againstEdge = (dy > 0 && mouseY >= this.screenHeight - 1)
                || (dx > 0 && (mouseX <= 0 || mouseX >= this.screenWidth - 1));
        long now = System.nanoTime();
        if (!againstEdge) {
            drag.againstEdgeSince = 0L;
            return false;
        }
        if (drag.againstEdgeSince == 0L) {
            drag.againstEdgeSince = now;
        }
        drag.leavingAtEdge = now - drag.againstEdgeSince >= EDGE_TEAR_NANOS;
        return drag.leavingAtEdge;
    }

    private void tearOff(TabDrag drag) {
        Window source = WindowLayout.windowOf(drag.tab);
        WindowPlacement.Anchor anchor = carriedAnchor(source, drag);
        Window window = WindowLayout.tearOff(drag.group,
                WindowPlacement.windowPercentX(source, anchor.x, this.mc,
                        this.screenWidth),
                WindowPlacement.windowPercentY(source, anchor.baseline,
                        this.mc, this.screenHeight),
                WindowPlacement.windowWidth(source, this.mc),
                WindowPlacement.currentHeight(source, this.mc));
        if (window == null) {
            return;
        }
        drag.leftRowId = source == null ? drag.sourceWindowId
                : source.getId();
        drag.detachedWindowId = window.getId();
        drag.tornAtEdge = drag.leavingAtEdge;
        drag.againstEdgeSince = 0L;
        WindowFrame.of(window).beginAppearing();
        WindowLayout.raise(window.getId());
        TabSelection.selectAll(window.getId(), drag.group);
        this.host.selectTab(drag.tab);
    }

    private void carryWindow(TabDrag drag, Window window) {
        if (window.getFill() != Window.ScreenFill.NONE) {
            WindowLayout.setFill(window.getId(),
                    Window.ScreenFill.NONE, false);
        }
        WindowPlacement.Anchor anchor = carriedAnchor(window, drag);
        carry(window, drag.landing, anchor.x, anchor.baseline);
    }

    private WindowPlacement.Anchor carriedAnchor(Window window,
                                                     TabDrag drag) {
        double rowTop = WindowPlacement.preciseMouseY(this.mc,
                this.screenHeight) - drag.grabOffsetY;
        return WindowPlacement.constrainWindow(window, this.mc,
                WindowPlacement.preciseMouseX(this.mc, this.screenWidth)
                        - drag.grabOffsetInWindowX,
                WindowPlacement.baselineForRowTop(window, this.mc,
                        rowTop),
                this.screenWidth, this.screenHeight);
    }

    private void dropTab(TabDrag drag) {
        if (drag.splitWindowId != null && splitInto(drag)) {
            this.snapPreview.reset();
            WindowLayout.persist();
            return;
        }
        if (drag.detachedWindowId != null) {
            land(drag.detachedWindowId, drag.landing);
        }
        WindowLayout.persist();
    }

    private void updateSplitTarget(TabDrag drag, Window carried) {
        drag.splitWindowId = null;
        drag.splitEdge = -1;
        if (drag.group.size() != 1) {
            return;
        }
        double x = WindowPlacement.preciseMouseX(this.mc, this.screenWidth);
        double y = WindowPlacement.preciseMouseY(this.mc, this.screenHeight);
        List<Window> windows = WindowLayout.stacked();
        for (int index = windows.size() - 1; index >= 0; index--) {
            Window window = windows.get(index);
            WindowFrame frame = WindowFrame.find(window.getId());
            if (window == carried || frame == null || !frame.drawn
                    || !frame.contains(x, y)) {
                continue;
            }
            WindowPage front = WindowFrame.activeTab(window,
                    WindowFrame.visibleTabs(window));
            int edge = SplitDrop.edgeAt(WindowDrawing.contentBox(frame), x, y);
            if (edge >= 0 && !window.isLocked() && front != null
                    && window.splitOf(front) == null
                    && SplitDrop.takes(front, drag.tab)) {
                drag.splitWindowId = window.getId();
                drag.splitEdge = edge;
            }
            return;
        }
    }

    private boolean splitInto(TabDrag drag) {
        Window target = WindowLayout.window(drag.splitWindowId);
        WindowPage front = target == null ? null
                : WindowFrame.activeTab(target, WindowFrame.visibleTabs(target));
        if (front == null || !WindowLayout.split(front, drag.tab)) {
            return false;
        }
        if (drag.splitEdge == SplitDrop.LEFT || drag.splitEdge == SplitDrop.TOP) {
            WindowLayout.swapSides(front);
        }
        if (drag.splitEdge == SplitDrop.TOP || drag.splitEdge == SplitDrop.BOTTOM) {
            WindowLayout.turnSplit(front, true);
        }
        WindowLayout.raise(target.getId());
        this.host.selectTab(drag.tab);
        return true;
    }

    public SnapPreview.Pane splitPane(String windowId) {
        TabDrag drag = activeTabDrag();
        WindowFrame frame = WindowFrame.find(windowId);
        if (drag == null || frame == null || !windowId.equals(drag.splitWindowId)) {
            return null;
        }
        LostTalesUiHitBox room = WindowDrawing.contentBox(frame);
        double[] half = SplitDrop.half(room, drag.splitEdge);
        return new SnapPreview.Pane(half[0], half[1], half[2], half[3]);
    }
}
