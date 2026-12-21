package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesDisplayPixels;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.client.motion.MotionTransition;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class WindowFrame {
    private static final Map<String, WindowFrame> FRAMES =
            new HashMap<String, WindowFrame>();

    public final String windowId;
    public final TabRow tabBar = new TabRow();
    final ToolStrip.State toolStrip = new ToolStrip.State();
    public OtherPage page;
    public WindowSplit split;
    public WindowPage splitFront;
    public WindowPage splitOther;
    public OtherPage splitPage;
    public boolean drawn;
    public double boxLeft;
    public double boxTop;
    public double boxRight;
    public double boxBottom;
    double baseline;
    double stackTop;
    public double room;
    private double restingBarTop;
    private double barGrowth;
    private double barGrowthAsked;
    private long barGrowthNanos;
    private double barGrowthLimit;
    private double drawnBarGrowth;
    public float scale = 1.0F;
    float motionX;
    public float motionY;
    private final MotionTransition appearMotion =
            new MotionTransition(MotionIds.WINDOW_APPEAR);
    private boolean appearing;
    private float shown = 1.0F;
    float stackShare = 1.0F;
    private WindowPlacement.Box filledBox;
    public final EdgeStretches contentEdge = new EdgeStretches();
    public final EdgeStretches contentShade = new EdgeStretches();
    private final MotionTransition fillMotion =
            new MotionTransition(MotionIds.WINDOW_FILL, true);
    private boolean fillSeen;
    private WindowPlacement.Box fillLegFrom;
    private Window.ScreenFill fillLegFromFill = Window.ScreenFill.NONE;
    private Window.ScreenFill fillLegTo = Window.ScreenFill.NONE;
    private WindowPlacement.Box placed;
    private static final long GLIDE_TAIL_NANOS = 100L * 1000000L;
    private long fillGlideNanos;

    public interface Maker {
        WindowFrame make(String windowId);
    }

    private static Maker maker = new Maker() {
        @Override
        public WindowFrame make(String windowId) {
            return new WindowFrame(windowId);
        }
    };

    protected WindowFrame(String windowId) {
        this.windowId = windowId;
    }

    public static synchronized void setMaker(Maker made) {
        maker = made;
        FRAMES.clear();
    }

    public void showPage(OtherPage shown) {
        this.page = shown;
        showSplit(null, null, null);
        pageShown();
    }

    public void showSplit(WindowSplit shown, WindowPage front, WindowPage other) {
        this.split = shown;
        this.splitFront = shown == null ? null : front;
        this.splitOther = shown == null ? null : other;
        this.splitPage = shown != null && other instanceof OtherPage ? (OtherPage)other : null;
    }

    public double contentLeft() {
        return this.split == null ? drawnLeft() : WindowDrawing.pageBox(this).left;
    }

    public double contentWidth() {
        return this.split == null ? this.boxRight - this.boxLeft
                : WindowDrawing.pageBox(this).width;
    }

    protected void pageShown() {}

    public static synchronized WindowFrame of(Window window) {
        WindowFrame frame = FRAMES.get(window.getId());
        if (frame == null) {
            frame = maker.make(window.getId());
            FRAMES.put(window.getId(), frame);
        }
        return frame;
    }

    public static synchronized List<WindowFrame> frames() {
        return new ArrayList<WindowFrame>(FRAMES.values());
    }

    public static synchronized void clearFrames() {
        FRAMES.clear();
    }

    public static synchronized WindowFrame find(String windowId) {
        return FRAMES.get(windowId);
    }

    public static WindowFrame drawnAt(double mouseX, double mouseY) {
        List<WindowFrame> frames = drawnFrames();
        for (int index = frames.size() - 1; index >= 0; index--) {
            if (frames.get(index).contains(mouseX, mouseY)) {
                return frames.get(index);
            }
        }
        return null;
    }

    public static boolean coveredAbove(String windowId, double x, double y) {
        List<WindowFrame> frames = drawnFrames();
        for (int index = frames.size() - 1; index >= 0; index--) {
            WindowFrame frame = frames.get(index);
            if (frame.windowId.equals(windowId)) {
                return false;
            }
            if (frame.contains(x, y)) {
                return true;
            }
        }
        return false;
    }

    public static synchronized List<WindowFrame> drawnFrames() {
        List<WindowFrame> result = new ArrayList<WindowFrame>();
        for (Window window : WindowLayout.stacked()) {
            WindowFrame frame = FRAMES.get(window.getId());
            if (frame != null && frame.drawn) {
                result.add(frame);
            }
        }
        return result;
    }

    public static synchronized void prune(List<Window> windows) {
        if (FRAMES.size() <= windows.size()) {
            return;
        }
        List<String> stale = new ArrayList<String>();
        for (String id : FRAMES.keySet()) {
            boolean alive = false;
            for (int index = 0; index < windows.size(); index++) {
                if (windows.get(index).getId().equals(id)) {
                    alive = true;
                    break;
                }
            }
            if (!alive) {
                stale.add(id);
            }
        }
        for (String id : stale) {
            FRAMES.remove(id);
        }
    }

    public static List<WindowPage> visibleTabs(Window window) {
        List<WindowPage> tabs = window.getTabs();
        List<WindowPage> result = new ArrayList<WindowPage>(tabs.size());
        for (int index = 0; index < tabs.size(); index++) {
            if (WindowView.isShown(tabs.get(index))) {
                result.add(tabs.get(index));
            }
        }
        return result;
    }

    public static WindowPage activeTab(Window window,
                                      List<WindowPage> visibleTabs) {
        WindowPage active = window.getActiveTab();
        if (active != null && visibleTabs.contains(active)) {
            return active;
        }
        return visibleTabs.isEmpty() ? null : visibleTabs.get(0);
    }

    public void beginAs(WindowFrame front) {
        this.placed = front.placed;
        this.filledBox = front.filledBox;
        this.boxLeft = front.boxLeft;
        this.boxTop = front.boxTop;
        this.boxRight = front.boxRight;
        this.boxBottom = front.boxBottom;
        this.restingBarTop = front.restingBarTop;
        this.barGrowthLimit = front.barGrowthLimit;
        this.drawnBarGrowth = front.drawnBarGrowth;
        this.baseline = front.baseline;
        this.scale = front.scale;
        this.motionX = front.motionX;
        this.motionY = front.motionY;
        this.room = front.room;
        this.stackTop = front.stackTop;
    }

    public void begin(WindowPlacement.Box box, float chatScale,
               float openingMotionX, float openingMotionY) {
        this.placed = box;
        this.boxLeft = LostTalesDisplayPixels.snap(box.x);
        this.boxTop = LostTalesDisplayPixels.snap(box.y);
        this.boxRight = this.boxLeft + box.width;
        this.boxBottom = this.boxTop + box.height;
        this.restingBarTop = LostTalesDisplayPixels.snap(box.barTop());
        this.barGrowthLimit = Math.max(0.0D, box.room - WindowStyle.LINE_HEIGHT);
        advanceBarGrowth();
        this.baseline = LostTalesDisplayPixels.snap(box.baseline())
                - this.drawnBarGrowth;
        this.scale = chatScale <= 0.0F ? 1.0F : chatScale;
        this.motionX = openingMotionX;
        this.motionY = openingMotionY;
        this.room = this.baseline
                - LostTalesDisplayPixels.snap(box.baseline() - box.room);
        this.stackTop = this.baseline + this.motionY - this.room;
    }

    public void growBar(double pixels) {
        this.barGrowthAsked = Math.max(0.0D, pixels);
    }

    public double barGrowth() {
        return this.drawnBarGrowth;
    }

    public double barGrowthLimit() {
        return this.barGrowthLimit;
    }

    private void advanceBarGrowth() {
        double asked = Math.min(this.barGrowthAsked, this.barGrowthLimit);
        this.barGrowthAsked = 0.0D;
        long now = System.nanoTime();
        if (this.barGrowthNanos == 0L) {
            this.barGrowth = asked;
        } else {
            double elapsed = Math.min(0.25D,
                    Math.max(0.0D, (now - this.barGrowthNanos) / 1.0E9D));
            this.barGrowth = Motions.followTravel(MotionIds.WINDOW_BAR_GROW,
                    this.barGrowth, asked, elapsed);
            if (Math.abs(this.barGrowth - asked) < 0.01D) {
                this.barGrowth = asked;
            }
        }
        this.barGrowthNanos = now;
        this.drawnBarGrowth = LostTalesDisplayPixels.snap(this.barGrowth);
    }

    public void advanceFill(Window.ScreenFill fill) {
        long now = System.nanoTime();
        Window.ScreenFill wanted = fill == null
                ? Window.ScreenFill.NONE : fill;
        if (this.fillSeen && !this.fillMotion.isSettled()) {
            this.fillGlideNanos = now;
        }
        if (this.fillSeen && !wanted.equals(this.fillLegTo)) {
            this.fillLegFromFill = this.fillLegTo;
            this.fillLegFrom = this.placed;
            this.fillLegTo = wanted;
            this.fillMotion.settle(false);
        } else if (!this.fillSeen) {
            this.fillLegTo = wanted;
        }
        this.fillSeen = true;
        this.fillMotion.advance(now, true);
        if (this.fillLegTo == Window.ScreenFill.NONE
                && this.fillMotion.isSettled()) {
            this.fillLegFrom = null;
            this.fillLegFromFill = Window.ScreenFill.NONE;
        }
    }

    public void beginAppearing() {
        this.appearMotion.settle(false);
        this.appearing = true;
    }

    public float appearShare() {
        if (!this.appearing) {
            this.shown = 1.0F;
            return 1.0F;
        }
        float share = this.appearMotion.advance(System.nanoTime(), true);
        if (this.appearMotion.isSettled()) {
            this.appearing = false;
        }
        this.shown = Math.max(0.0F, Math.min(1.0F, share));
        return this.shown;
    }

    public float shownShare() {
        return this.shown;
    }

    void fillWithPage(WindowPlacement.Box box) {
        this.filledBox = box;
    }

    public boolean isFilledByPage() {
        return this.filledBox != null;
    }

    boolean hasSeenFill() {
        return this.fillSeen;
    }

    WindowPlacement.Box fillLegFrom() {
        return this.fillLegFrom;
    }

    Window.ScreenFill fillLegTo() {
        return this.fillLegTo;
    }

    void holdFill(Window.ScreenFill fill) {
        this.fillLegTo = fill == null ? Window.ScreenFill.NONE : fill;
        this.fillLegFrom = null;
        this.fillLegFromFill = Window.ScreenFill.NONE;
        this.fillSeen = true;
        this.fillMotion.settle(true);
    }

    float fillShare() {
        return this.fillMotion.clamped();
    }

    public float fullShare() {
        if (this.fillLegTo == Window.ScreenFill.FULL) {
            return this.fillMotion.clamped();
        }
        return this.fillLegFromFill == Window.ScreenFill.FULL
                ? 1.0F - this.fillMotion.clamped() : 0.0F;
    }

    public float contentShare() {
        if (this.fillLegTo == Window.ScreenFill.CONTENT) {
            return this.fillMotion.clamped();
        }
        return this.fillLegFromFill == Window.ScreenFill.CONTENT
                ? 1.0F - this.fillMotion.clamped() : 0.0F;
    }

    boolean isInOwnBox() {
        return !this.fillSeen || (this.fillLegTo == Window.ScreenFill.NONE
                && this.fillLegFrom == null);
    }

    public boolean isFillGliding() {
        return this.fillSeen && (!this.fillMotion.isSettled()
                || System.nanoTime() - this.fillGlideNanos
                        < GLIDE_TAIL_NANOS);
    }

    public void setStackTop(double screenY) {
        this.stackTop = screenY;
    }

    public double drawnLeft() {
        return LostTalesDisplayPixels.snap(this.boxLeft + this.motionX);
    }

    public double drawnBaseline() {
        return LostTalesDisplayPixels.snap(this.baseline + this.motionY);
    }

    public double footTop() {
        return LostTalesDisplayPixels.snap(this.restingBarTop + this.motionY)
                - this.drawnBarGrowth;
    }

    public double barTop() {
        return barRestTop() - this.drawnBarGrowth;
    }

    public double barRestTop() {
        return WindowOpening.barsEnterOnTheirOwn() ? this.restingBarTop
                : LostTalesDisplayPixels.snap(this.restingBarTop + this.motionY);
    }

    public double barLeft() {
        return WindowOpening.barsEnterOnTheirOwn() ? this.boxLeft
                : drawnLeft();
    }

    public double tabRowBottom() {
        return historyTop() - WindowPlacement.TOOL_STRIP_HEIGHT;
    }

    public double historyTop() {
        return this.stackTop - WindowPlacement.HISTORY_TOP_MARGIN;
    }

    public LostTalesUiHitBox drawnBox() {
        if (this.filledBox != null) {
            return new LostTalesUiHitBox(LostTalesDisplayPixels.snap(
                    this.filledBox.x + this.motionX),
                    LostTalesDisplayPixels.snap(this.filledBox.y)
                            + this.motionY,
                    this.filledBox.width, this.filledBox.height);
        }
        return new LostTalesUiHitBox(drawnLeft(), this.boxTop + this.motionY,
                this.boxRight - this.boxLeft, this.boxBottom - this.boxTop);
    }

    public boolean contains(double x, double y) {
        return drawnBox().contains(x, y);
    }
}
