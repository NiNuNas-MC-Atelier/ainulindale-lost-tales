package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesDisplayPixels;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiLayerFade;
import com.ninuna.losttales.gui.style.LostTalesUiWindowFrame;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

public final class SubWindows {
    static final int ROOM_INSET = LostTalesUiWindowFrame.WIDTH + 2;
    private static final int CASCADE_STEP = 24;

    private final List<SubWindow> stack = new ArrayList<SubWindow>();
    private final StackFade stackFade;
    private final LostTalesUiLayerFade fade = new LostTalesUiLayerFade();
    private SubWindow focused;
    private Gesture gesture;
    private int screenWidth;
    private int screenHeight;

    SubWindows(StackFade stackFade) {
        this.stackFade = stackFade;
    }

    public void bind(int screenWidth, int screenHeight) {
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
    }

    LostTalesUiHitBox screenRoom() {
        double margin = WindowPlacement.EDGE_MARGIN;
        return new LostTalesUiHitBox(margin, margin,
                Math.max(0.0D, this.screenWidth - 2.0D * margin),
                Math.max(0.0D, this.screenHeight - 2.0D * margin));
    }

    public LostTalesUiHitBox roomOf(String parentId) {
        if (parentId == null) {
            return screenRoom();
        }
        WindowFrame frame = WindowFrame.find(parentId);
        if (frame == null || !frame.drawn
                || WindowLayout.window(parentId) == null) {
            return null;
        }
        LostTalesUiHitBox box = frame.drawnBox();
        return new LostTalesUiHitBox(box.left + ROOM_INSET,
                box.top + ROOM_INSET,
                Math.max(0.0D, box.width - 2.0D * ROOM_INSET),
                Math.max(0.0D, box.height - 2.0D * ROOM_INSET));
    }

    public SubWindow find(SubWindowKind kind, String key) {
        String wanted = key == null ? "" : key;
        for (SubWindow window : this.stack) {
            if (window.kind == kind && window.key.equals(wanted)) {
                return window;
            }
        }
        return null;
    }

    public SubWindow open(SubWindowKind kind, String key,
                         SubWindowContent content, String parentId,
                         LostTalesUiHitBox firstContentBox) {
        String parent = roomOf(parentId) == null ? null : parentId;
        LostTalesUiHitBox room = roomOf(parent);
        SubWindow window = find(kind, key);
        if (window != null) {
            if (!window.isOpen()) {
                window.setOpen(true);
                window.content.opened();
            }
            if (!window.belongsTo(parent)) {
                window.parentId = parent;
                place(window, room, firstContentBox);
            }
            focus(window);
            return window;
        }
        window = new SubWindow(kind, key, content, parent);
        place(window, room, firstContentBox);
        cascade(window, room);
        return add(window);
    }

    private void place(SubWindow window, LostTalesUiHitBox room,
                       LostTalesUiHitBox firstContentBox) {
        SubWindowPlaces.Placement placed =
                SubWindowPlaces.of(window.kind);
        LostTalesUiHitBox screen = screenRoom();
        window.homeWidth = (int)Math.round(firstContentBox.width);
        window.homeHeight = (int)Math.round(firstContentBox.height)
                + SubWindow.STRIP_HEIGHT;
        window.homeX = firstContentBox.left - room.left;
        window.homeY = firstContentBox.top - SubWindow.STRIP_HEIGHT
                - room.top;
        if (placed != null) {
            window.sized = placed.isSized();
            if (window.sized) {
                window.wantedWidth = placed.width;
                window.wantedHeight = placed.height;
            } else {
                takeContentSize(window);
            }
            window.layOut(room, screen);
            window.x = placed.x(room.width, window.width);
            window.y = placed.y(room.height, window.height);
        } else {
            goHome(window);
        }
        window.layOut(room, screen);
    }

    private static void goHome(SubWindow window) {
        window.sized = false;
        window.wantedWidth = window.homeWidth;
        window.wantedHeight = window.homeHeight;
        window.x = window.homeX;
        window.y = window.homeY;
    }

    public void putBack(SubWindow window) {
        if (window == null || !window.isOpen()) {
            return;
        }
        if (this.gesture != null && this.gesture.window == window) {
            this.gesture = null;
        }
        SubWindowPlaces.forget(window.kind);
        goHome(window);
        if (window.room != null) {
            window.layOut(window.room, screenRoom());
        }
    }

    public SubWindow reopen(SubWindowPlaces.Reopening where,
                           SubWindowContent content) {
        SubWindow window = find(where.kind, where.key);
        if (window != null) {
            return window;
        }
        LostTalesUiHitBox room = roomOf(where.parentId);
        if (room == null) {
            return null;
        }
        window = new SubWindow(where.kind, where.key, content,
                where.parentId);
        window.x = where.x;
        window.y = where.y;
        window.homeX = where.homeX;
        window.homeY = where.homeY;
        window.homeWidth = where.homeWidth;
        window.homeHeight = where.homeHeight;
        window.wantedWidth = where.width;
        window.wantedHeight = where.height;
        window.sized = where.sized;
        window.layOut(room, screenRoom());
        return add(window);
    }

    public void refit(SubWindow window) {
        if (window == null || window.sized) {
            return;
        }
        takeContentSize(window);
        if (window.room != null) {
            window.layOut(window.room, screenRoom());
        }
    }

    private static void takeContentSize(SubWindow window) {
        window.wantedWidth = window.content.naturalWidth();
        window.wantedHeight = SubWindow.STRIP_HEIGHT
                + window.content.naturalHeight(window.wantedWidth);
    }

    private SubWindow add(SubWindow window) {
        this.stack.add(window);
        window.content.opened();
        focus(window);
        return window;
    }

    private void cascade(SubWindow window, LostTalesUiHitBox room) {
        for (int step = 0; step < this.stack.size(); step++) {
            boolean taken = false;
            for (SubWindow other : this.stack) {
                if (other.kind == window.kind && other.isOpen()
                        && other.belongsTo(window.parentId)
                        && Math.abs(other.left - window.left) < 1.0D
                        && Math.abs(other.top - window.top) < 1.0D) {
                    taken = true;
                    break;
                }
            }
            if (!taken) {
                return;
            }
            window.x += CASCADE_STEP;
            window.y += CASCADE_STEP;
            window.layOut(room, screenRoom());
            window.x = window.left - room.left;
            window.y = window.top - room.top;
        }
    }

    public void close(SubWindow window) {
        if (window == null || !window.isOpen()) {
            return;
        }
        window.setOpen(false);
        window.content.closed();
        if (this.focused == window) {
            this.focused = null;
        }
        if (this.gesture != null && this.gesture.window == window) {
            this.gesture = null;
        }
    }

    public void toggle(SubWindowKind kind, String key,
                SubWindowContent content, String parentId,
                LostTalesUiHitBox firstContentBox) {
        String parent = roomOf(parentId) == null ? null : parentId;
        SubWindow window = find(kind, key);
        if (window != null && window.isOpen() && window.belongsTo(parent)) {
            close(window);
        } else {
            open(kind, key, content, parent, firstContentBox);
        }
    }

    public void focus(SubWindow window) {
        if (window == null) {
            return;
        }
        if (this.stack.remove(window)) {
            this.stack.add(window);
        }
        if (this.focused != window && this.focused != null) {
            this.focused.content.releaseKeys();
        }
        this.focused = window;
        window.content.takeKeys();
    }

    public void blur() {
        if (this.focused != null) {
            this.focused.content.releaseKeys();
        }
        this.focused = null;
    }

    public SubWindow focused() {
        return this.focused != null && this.focused.isOpen()
                && !this.focused.hidden ? this.focused : null;
    }

    public boolean closeFocused() {
        SubWindow front = focused();
        if (front == null) {
            return false;
        }
        close(front);
        return true;
    }

    public List<SubWindowPlaces.Reopening> openWindows() {
        List<SubWindowPlaces.Reopening> open =
                new ArrayList<SubWindowPlaces.Reopening>();
        for (SubWindow window : this.stack) {
            if (window.isOpen()) {
                open.add(new SubWindowPlaces.Reopening(window.kind,
                        window.key, window.content.sessionState(),
                        window.parentId, window.x, window.y,
                        window.wantedWidth, window.wantedHeight,
                        window.sized, window.homeX, window.homeY,
                        window.homeWidth, window.homeHeight));
            }
        }
        return open;
    }

    public WindowHover hoverAt(double x, double y) {
        List<SubWindow> frontFirst = new ArrayList<SubWindow>(this.stack);
        Collections.reverse(frontFirst);
        for (SubWindow window : frontFirst) {
            if (!window.isOpen() || window.hidden) {
                continue;
            }
            WindowHover popup = window.content.popupHoverAt(
                    x - window.fractionX, y - window.fractionY);
            if (popup != null) {
                popup.subWindow = window;
                return popup;
            }
        }
        for (SubWindow window : frontFirst) {
            if (!window.isOpen() || window.hidden || covered(window, x, y)) {
                continue;
            }
            WindowGestures.ResizeEdge edge = window.edgeAt(x, y);
            if (edge != null) {
                WindowHover hover = new WindowHover(
                        WindowHover.Kind.SUB_WINDOW_RESIZE);
                hover.subWindow = window;
                hover.subEdge = edge;
                return hover;
            }
            if (!window.contains(x, y)) {
                continue;
            }
            WindowHover hover;
            if (window.closeContains(x, y)) {
                hover = new WindowHover(WindowHover.Kind.SUB_WINDOW_CLOSE);
            } else if (window.gripContains(x, y)) {
                hover = new WindowHover(WindowHover.Kind.SUB_WINDOW_GRIP);
            } else if (window.stripContains(x, y)) {
                hover = new WindowHover(WindowHover.Kind.SUB_WINDOW_STRIP);
            } else {
                hover = window.content.hoverAt(window.wholeContentBox(),
                        x - window.fractionX, y - window.fractionY);
                if (hover == null) {
                    hover = new WindowHover(WindowHover.Kind.SUB_WINDOW);
                }
            }
            hover.subWindow = window;
            return hover;
        }
        return null;
    }

    private boolean covered(SubWindow window, double x, double y) {
        return window.parentId != null
                && WindowFrame.coveredAbove(window.parentId, x, y);
    }

    public void beginFrame() {
        for (int index = this.stack.size() - 1; index >= 0; index--) {
            SubWindow window = this.stack.get(index);
            if (window.parentId != null
                    && WindowLayout.window(window.parentId) == null) {
                close(window);
                this.stack.remove(index);
                continue;
            }
            if (window.isGone()) {
                this.stack.remove(index);
                continue;
            }
            window.hidden = true;
        }
    }

    void addToStack(String parentId, List<Object> keys,
                    List<LostTalesUiHitBox> boxes) {
        for (SubWindow sub : this.stack) {
            if (!sub.belongsTo(parentId)) {
                continue;
            }
            keys.add(sub);
            boxes.add(sub.hidden || !sub.isOpen() || sub.strip == null
                    || sub.shownShare <= 0.0F ? null
                    : new LostTalesUiHitBox(sub.drawnLeft, sub.drawnTop,
                            sub.width, sub.height));
        }
    }

    public void draw(Minecraft minecraft, FontRenderer font,
              PointerRegions regions, WindowHover hover, double pointerX,
              double pointerY, boolean barless, String parentId) {
        LostTalesUiHitBox room = roomOf(parentId);
        if (room == null) {
            return;
        }
        LostTalesUiHitBox screen = screenRoom();
        long now = System.nanoTime();
        List<SubWindow> drawn = new ArrayList<SubWindow>();
        for (SubWindow window : new ArrayList<SubWindow>(this.stack)) {
            if (!window.belongsTo(parentId)
                    || (barless && window.content.needsInputBar())) {
                continue;
            }
            window.hidden = false;
            window.layOut(room, screen);
            drawWindow(minecraft, font, regions, window, hover, pointerX,
                    pointerY, now);
            drawn.add(window);
        }
        for (SubWindow window : drawn) {
            if (!window.isOpen()) {
                continue;
            }
            GL11.glPushMatrix();
            try {
                GL11.glTranslatef(window.fractionX, window.fractionY, 0.0F);
                window.content.drawPopups(minecraft, regions,
                        pointerX - window.fractionX,
                        pointerY - window.fractionY);
            } finally {
                GL11.glPopMatrix();
            }
        }
    }

    private void drawWindow(Minecraft minecraft, FontRenderer font,
                            PointerRegions regions,
                            SubWindow window, WindowHover hover,
                            double pointerX, double pointerY, long now) {
        float share = window.advanceShare(now);
        window.shownShare = share;
        int alpha = Math.round(255.0F * share);
        if (alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        double exactLeft = LostTalesDisplayPixels.snap(window.left);
        double exactTop = LostTalesDisplayPixels.snap(window.top
                + (1.0F - share) * SubWindow.RISE);
        int wholeLeft = (int)Math.floor(exactLeft);
        int wholeTop = (int)Math.floor(exactTop);
        window.drawnLeft = exactLeft;
        window.drawnTop = exactTop;
        window.fractionX = (float)(exactLeft - wholeLeft);
        window.fractionY = (float)(exactTop - wholeTop);
        float opacity = share * WindowStyle.opacity(minecraft);
        int surface = WindowStyle.insetArgb(opacity);
        int stripSurface = WindowStyle.stripArgb(opacity);
        boolean mine = hover != null && hover.subWindow == window;
        boolean onClose = mine && hover.is(WindowHover.Kind.SUB_WINDOW_CLOSE);
        boolean pressed = Mouse.isButtonDown(0);
        window.closeMotion.advance(now, onClose, onClose, onClose && pressed);
        boolean carried = this.gesture != null && this.gesture.window == window
                && this.gesture.edge == null && this.gesture.active;
        double sinceGrip = window.gripNanos == 0L ? 0.0D
                : (now - window.gripNanos) / 1.0E9D;
        window.gripNanos = now;
        window.gripFade = WindowStyle.hoverFade(window.gripFade, carried
                || mine && hover.is(WindowHover.Kind.SUB_WINDOW_GRIP),
                sinceGrip);
        boolean onContent = mine && !onClose
                && !hover.is(WindowHover.Kind.SUB_WINDOW_STRIP)
                && !hover.is(WindowHover.Kind.SUB_WINDOW_GRIP)
                && !hover.is(WindowHover.Kind.SUB_WINDOW_RESIZE);
        float left = wholeLeft;
        float top = wholeTop;
        float right = left + window.width;
        float bottom = top + window.height;
        LostTalesUiHitBox stands = new LostTalesUiHitBox(exactLeft, exactTop,
                window.width, window.height);
        WindowDrawing.cutBehind(stands, share);
        WindowDrawing.softenBehind(stands, share);
        float strength = this.stackFade.shareOf(window);
        int ring = WindowPlacement.FRAME_WIDTH + LostTalesUiInk.SHADOW_OFFSET;
        boolean fading = strength < 1.0F && this.fade.begin(minecraft,
                exactLeft - ring, exactTop - ring, window.width + 2 * ring,
                window.height + 2 * ring);
        GL11.glPushMatrix();
        GL11.glTranslatef(window.fractionX, window.fractionY, 0.0F);
        try {
            window.strip = SubWindowStrip.layOut(wholeLeft,
                    wholeLeft + window.width, wholeTop, window.title(),
                    window.content.stripIcon() != null);
            window.nameSlide.advance(mine
                            && hover.is(WindowHover.Kind.SUB_WINDOW_STRIP),
                    window.strip.nameOverflow(font), now);
            SubWindowStrip.drawSurfaces(left, top, right, bottom,
                    stripSurface, surface, alpha);
            window.strip.drawContent(font, wholeLeft, wholeTop,
                    window.content.stripIcon(), window, alpha);
            window.content.draw(minecraft, window.wholeContentBox(),
                    exactLeft, exactTop + SubWindow.STRIP_HEIGHT,
                    onContent ? pointerX - window.fractionX : WindowHover.AWAY,
                    onContent ? pointerY - window.fractionY : WindowHover.AWAY,
                    alpha, surface >>> 24);
            LostTalesUiWindowFrame.drawEdges(left, top, right, bottom, alpha);
        } finally {
            GL11.glPopMatrix();
            if (fading) {
                this.fade.end(minecraft, strength);
            }
        }
        if (window.isOpen()) {
            int border = WindowGestures.RESIZE_BORDER;
            regions.addScreen(wholeLeft - border, wholeTop - border,
                    (int)Math.ceil(exactLeft + window.width) + border,
                    (int)Math.ceil(exactTop + window.height) + border);
        }
    }

    public static PointerTip tip(FontRenderer font, WindowHover hover) {
        if (hover == null || hover.subWindow == null
                || !hover.subWindow.isOpen()) {
            return null;
        }
        return hover.subWindow.content.tip(font);
    }

    public static String tipKey(WindowHover hover, PointerTip tip) {
        if (tip == null || hover == null || hover.subWindow == null) {
            return "";
        }
        return System.identityHashCode(hover.subWindow) + ":" + tip.key();
    }

    public void armMove(SubWindow window, double x, double y) {
        focus(window);
        this.gesture = new Gesture(window, null, x, y);
    }

    public void armResize(SubWindow window,
                   WindowGestures.ResizeEdge edge, double x, double y) {
        focus(window);
        this.gesture = new Gesture(window, edge, x, y);
        this.gesture.active = true;
    }

    public boolean isHolding() {
        return this.gesture != null;
    }

    public boolean isDragging() {
        return this.gesture != null && this.gesture.active;
    }

    public WindowGestures.ResizeEdge heldEdge() {
        return this.gesture == null ? null : this.gesture.edge;
    }

    public void drag(double x, double y) {
        Gesture held = this.gesture;
        if (held == null || held.window.room == null) {
            return;
        }
        if (!held.active) {
            if (Math.abs(x - held.pressX) < WindowGestures.DRAG_THRESHOLD
                    && Math.abs(y - held.pressY)
                            < WindowGestures.DRAG_THRESHOLD) {
                return;
            }
            held.active = true;
        }
        SubWindow window = held.window;
        LostTalesUiHitBox screen = screenRoom();
        double dx = x - held.pressX;
        double dy = y - held.pressY;
        if (held.edge == null) {
            window.x = held.startLeft + dx - window.room.left;
            window.y = held.startTop + dy - window.room.top;
            window.layOut(window.room, screen);
            return;
        }
        resize(window, held, dx, dy, screen);
    }

    private static void resize(SubWindow window, Gesture held,
                               double dx, double dy, LostTalesUiHitBox screen) {
        WindowGestures.ResizeEdge edge = held.edge;
        double screenRight = screen.left + screen.width;
        double screenBottom = screen.top + screen.height;
        double left = held.startLeft;
        double top = held.startTop;
        double right = held.startLeft + held.startWidth;
        double bottom = held.startTop + held.startHeight;
        if (edge.horizontal) {
            if (edge.fromLeft) {
                left = Math.max(screen.left, left + dx);
            } else {
                right = Math.min(screenRight, right + dx);
            }
        }
        if (edge.vertical) {
            if (edge.fromTop) {
                top = Math.max(screen.top, top + dy);
            } else {
                bottom = Math.min(screenBottom, bottom + dy);
            }
        }
        int width = SubWindow.fitted((int)Math.round(right - left),
                window.minWidth(), (int)Math.floor(screen.width));
        int height = SubWindow.fitted((int)Math.round(bottom - top),
                window.minHeight(), (int)Math.floor(screen.height));
        window.wantedWidth = width;
        window.wantedHeight = height;
        window.x = (edge.horizontal && edge.fromLeft ? right - width
                : held.startLeft) - window.room.left;
        window.y = (edge.vertical && edge.fromTop ? bottom - height
                : held.startTop) - window.room.top;
        window.layOut(window.room, screen);
    }

    public void release() {
        Gesture held = this.gesture;
        this.gesture = null;
        if (held == null || !held.active) {
            return;
        }
        SubWindow window = held.window;
        if (held.edge != null) {
            window.sized = true;
        }
        if (window.room == null) {
            return;
        }
        window.x = window.left - window.room.left;
        window.y = window.top - window.room.top;
        SubWindowPlaces.remember(window.kind, window.x, window.y,
                window.width, window.height, window.sized,
                window.room.width, window.room.height);
    }

    public void cancel() {
        Gesture held = this.gesture;
        this.gesture = null;
        if (held != null) {
            held.window.x = held.startX;
            held.window.y = held.startY;
            held.window.wantedWidth = held.startWantedWidth;
            held.window.wantedHeight = held.startWantedHeight;
        }
    }

    private static final class Gesture {
        final SubWindow window;
        final WindowGestures.ResizeEdge edge;
        final double pressX;
        final double pressY;
        final double startLeft;
        final double startTop;
        final double startX;
        final double startY;
        final int startWidth;
        final int startHeight;
        final int startWantedWidth;
        final int startWantedHeight;
        boolean active;

        Gesture(SubWindow window, WindowGestures.ResizeEdge edge,
                double pressX, double pressY) {
            this.window = window;
            this.edge = edge;
            this.pressX = pressX;
            this.pressY = pressY;
            this.startLeft = window.left;
            this.startTop = window.top;
            this.startX = window.x;
            this.startY = window.y;
            this.startWidth = window.width;
            this.startHeight = window.height;
            this.startWantedWidth = window.wantedWidth;
            this.startWantedHeight = window.wantedHeight;
        }
    }
}
