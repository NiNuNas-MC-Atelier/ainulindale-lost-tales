package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesDisplayPixels;
import com.ninuna.losttales.gui.style.LostTalesUiClip;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiFading;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiRules;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.gui.style.LostTalesUiButton;
import com.ninuna.losttales.gui.style.LostTalesUiButtonMotion;
import com.ninuna.losttales.gui.style.LostTalesUiFramedButton;
import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.MotionTransition;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiTheme;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

// Laid out like browser tabs. The geometry is worked out once per change and shared by drawing and
// hit tests.
public final class TabRow {
    private static final int PIECE_HEIGHT =
            LostTalesUiSheet.TAB_LEFT.getHeight();
    public static final int HEIGHT = PIECE_HEIGHT + 1;
    public static final int LIFT = LostTalesUiSheet.TAB_SELECTED_LEFT.getHeight()
            - PIECE_HEIGHT - 1;
    static final int HEADROOM = 2;
    public static final int ROW_HEIGHT = HEIGHT + LIFT + HEADROOM;
    private static final int BORDER_WIDTH = LostTalesUiSheet.TAB_LEFT.getWidth();
    public static final int SELECTED_FOOT =
            LostTalesUiSheet.TAB_SELECTED_LEFT.getWidth() - BORDER_WIDTH;
    private static final int TIP_ROW = 1;
    private static final int ACCENT_ROW = TIP_ROW + 2;
    private static final int INTERIOR_TOP = ACCENT_ROW + 2;
    private static final int INTERIOR_HEIGHT = TabIcons.SIZE;
    private static final int CAP_HEIGHT = 7;
    static final int TAB_GAP = 1;
    static final int PADDING_X = 6;
    static final int DEFAULT_TAB_WIDTH = 128;
    static final double DRAFT_SHARE = 2.0D / 3.0D;
    static final double OPTIONS_SHARE = 1.0D / 2.0D;
    static final double CLOSE_SHARE = 1.0D / 3.0D;
    private static final float LIFT_PIXELS = 1.0F;
    private static final double MASK_NEAR = 900.0D;
    private static final double MASK_FAR = -500.0D;
    static final int LIFT_SEAM_ROW = 8;
    private static final float GLOW_TINT = 0.45F;
    private static final int COUNTER_GAP = 3;
    private static final int DRAFT_WIDTH =
            LostTalesUiSheet.DRAFT.getWidth();
    private static final int NEW_PAGE_MARK_WIDTH = LostTalesUiSheet
            .countTileWidth(LostTalesUiSheet.COUNT_MOST + 1);
    static final int CONTROL_SIZE = 7;
    static final int CONTROL_GAP = 2;
    public static final int END_CONTROL_SIZE = 9;
    static final int END_CONTROL_GAP = WindowStyle.BUTTON_GAP;
    private static final int EDGE_GAP = WindowStyle.EDGE_GAP;
    static final int END_CONTROL_SLACK = 2;
    private static final int SWAP_SHARE = 3;
    private static final int SWAP_GUARD = 2;
    // The swap lines sit a third in from either side, so a tab that just swapped would swap
    // straight back. This margin prevents that.
    private static final int SWAP_UNDO = 4;
    private static final int DIVIDER_WIDTH =
            WindowStyle.DIVIDER_WIDTH;
    private static final int DIVIDER_HEIGHT = END_CONTROL_SIZE;
    static final int GRIP_INSET = WindowStyle.EDGE_GAP - 2;
    // Measured over the lock's whole swing, since the shackle sticks out to the right as it opens.
    private static final int LOCK_WIDTH = LockAnimation.WIDTH;
    private static final int PLUS_WIDTH = LostTalesUiSheet.PLUS.getWidth();
    private static final int MORE_WIDTH = LostTalesUiSheet.MORE.getWidth();
    static final int OPTIONS_WIDTH = MORE_WIDTH;
    static final int OPTIONS_GAP = END_CONTROL_GAP
            - (CONTROL_SIZE - LostTalesUiSheet.CLOSE.getWidth()) / 2;
    private static final int OPTIONS_HEIGHT = LostTalesUiSheet.MORE.getHeight();
    private static final int CLOSE_WIDTH = LostTalesUiSheet.CLOSE.getWidth();
    private static final int FULLSCREEN_WIDTH =
            LostTalesUiSheet.FULLSCREEN.getWidth();
    private static final int GRIP_WIDTH = LostTalesUiSheet.GRIP.getWidth();
    private static final LostTalesUiSheet[] SEARCH_FRAMES = {
            LostTalesUiSheet.CHEVRON_1_MUTED, LostTalesUiSheet.CHEVRON_2_MUTED,
            LostTalesUiSheet.CHEVRON_3_MUTED, LostTalesUiSheet.CHEVRON_4_MUTED,
            LostTalesUiSheet.CHEVRON_5_MUTED};
    private static final LostTalesUiSheet[] SEARCH_FRAMES_HOVER = {
            LostTalesUiSheet.CHEVRON_1, LostTalesUiSheet.CHEVRON_2,
            LostTalesUiSheet.CHEVRON_3, LostTalesUiSheet.CHEVRON_4,
            LostTalesUiSheet.CHEVRON_5};
    private static final int LEAD_SIZE = SEARCH_FRAMES[0].getWidth()
            + 2 * LostTalesUiFramedButton.WIDE_INSET;
    private static final int STRIP_INSET = 2;
    private LostTalesUiHitBox toolStripHole;
    public int drawnStripArgb;
    public int drawnToolArgb;
    private static final int VIEWS_LEFT = EDGE_GAP - STRIP_INSET;
    private static final int SEARCH_LEFT = VIEWS_LEFT + LEAD_SIZE
            + END_CONTROL_GAP;
    private static final int LEAD_RUN =
            SEARCH_LEFT + LEAD_SIZE + END_CONTROL_GAP;
    static final int MIN_GRIP_WIDTH = GRIP_WIDTH + GRIP_INSET;
    private static final int TAB_SURFACE_ALPHA =
            WindowStyle.INSET_ALPHA;
    static final float TAB_INK_THRESHOLD = LostTalesUiSheet.INK_THRESHOLD;
    private static final int TIP_RGB =
            LostTalesColors.rgb(LostTalesColors.ROSE_BEIGE);
    private static final int TIP_LIT_RGB =
            LostTalesColors.rgb(LostTalesColors.IVORY);

    private List<Tab> cachedTabs = Collections.emptyList();
    private List<WindowPage> cachedChannels = Collections.emptyList();
    private WindowPage cachedSelected;
    private WindowPage cachedPartner;
    private Map<WindowPage, WindowPage> cachedPairs = Collections.emptyMap();
    private final Map<WindowPage, String> cachedLabels =
            new HashMap<WindowPage, String>();
    private final Map<WindowPage, Boolean> cachedDraft =
            new HashMap<WindowPage, Boolean>();
    private final Map<WindowPage, Boolean> cachedMuted =
            new HashMap<WindowPage, Boolean>();
    private FontRenderer cachedFont;
    private final LockAnimation lockAnimation = new LockAnimation();
    private int cachedLeft = Integer.MIN_VALUE;
    private int cachedRight = Integer.MIN_VALUE;
    private double cachedRightExact = Double.NaN;
    private int endEdge;
    private float endFraction;
    private boolean cachedShowClose;
    private boolean bare;
    private boolean locked;
    private WindowPage optionsOpen;
    private TabMark newPageMark = TabMark.NONE;
    private int newPageWidth;
    private int tabsRight;
    private int draggedRunWidth;
    private int draggedPressedOffset;
    private final ReorderLatch reorderLatch = new ReorderLatch();
    private WindowPage reorderOwner;
    private int tabsLimit = Integer.MAX_VALUE;

    private final IconFlipbook searchChevron =
            new IconFlipbook(SEARCH_FRAMES, SEARCH_FRAMES_HOVER);
    private final LostTalesUiButtonMotion viewsMotion =
            new LostTalesUiButtonMotion(
                    LostTalesUiButtonMotion.Character.LIFT);
    private final LostTalesUiButtonMotion searchMotion =
            new LostTalesUiButtonMotion(
                    LostTalesUiButtonMotion.Character.LIFT);
    private final LostTalesUiButtonMotion newPageMotion =
            new LostTalesUiButtonMotion(
                    LostTalesUiButtonMotion.Character.LIFT);
    private final LostTalesUiButtonMotion windowMenuMotion =
            new LostTalesUiButtonMotion(
                    LostTalesUiButtonMotion.Character.LIFT);
    private final LostTalesUiButtonMotion windowFullscreenMotion =
            new LostTalesUiButtonMotion(
                    LostTalesUiButtonMotion.Character.LIFT);
    private final LostTalesUiButtonMotion windowCloseMotion =
            new LostTalesUiButtonMotion(
                    LostTalesUiButtonMotion.Character.SNAP);
    private final LostTalesUiButtonMotion lockMotion =
            new LostTalesUiButtonMotion(
                    LostTalesUiButtonMotion.Character.LIFT);
    private float gripFade;
    private double frameElapsed;
    private long frameNanos;
    private float toolGlow;
    private int toolGlowRgb;
    private double rowClipBottom = Double.NaN;
    private List<Tab[]> joinedPairs = Collections.emptyList();
    private double clipFractionX;
    private float drawnTabsRight;
    private final List<Tab> leavingTabs = new ArrayList<Tab>();
    private double sharedFrom = DEFAULT_TAB_WIDTH;
    private double sharedTo = DEFAULT_TAB_WIDTH;
    private double sharedDrawn = DEFAULT_TAB_WIDTH;
    private final MotionTransition sharedLeg =
            new MotionTransition(MotionIds.WINDOW_TAB_MOVE, true);
    private final MotionTransition draftShown =
            new MotionTransition(MotionIds.WINDOW_TAB_CONTROLS);
    private final MotionTransition optionsShown =
            new MotionTransition(MotionIds.WINDOW_TAB_CONTROLS);
    private final MotionTransition closeShown =
            new MotionTransition(MotionIds.WINDOW_TAB_CONTROLS);
    private double heldWidth = Double.NaN;
    private List<WindowPage> carriedLastFrame = Collections.emptyList();
    private long lastFrameNanos;
    private int lockX = -1;
    private int newPageX = -1;
    private int windowMenuX = -1;
    private int windowFullscreenX = -1;
    private int windowCloseX = -1;
    private int tabDividerX = -1;
    private float newPageRunFraction;
    private int firstDividerX = -1;
    private int secondDividerX = -1;
    private int controlsRight;
    private float alphaScale = 1.0F;

    public enum HitKind {
        TAB, CLOSE, OPTIONS, DRAFT, VIEWS, SEARCH,  LOCK, NEW_PAGE, WINDOW_MENU,
        WINDOW_FULLSCREEN, WINDOW_CLOSE, GRIP
    }

    public static final class Hit {
        public final HitKind kind;
        public final WindowPage tab;

        Hit(HitKind kind, WindowPage tab) {
            this.kind = kind;
            this.tab = tab;
        }
    }

    public static final class Row {
        public List<WindowPage> tabs = Collections.emptyList();
        public WindowPage selected;
        public WindowPage splitPartner;
        public Map<WindowPage, WindowPage> splitPairs = Collections.emptyMap();
        public List<WindowPage> marked = Collections.emptyList();
        public int left;
        public int right;
        public double rightExact;
        public int rowBottom;
        public double rowBottomExact;
        public int offsetX;
        public float fractionX;
        public float fractionY;
        public boolean locked;
        public boolean lockLit;
        public boolean bare;
        public boolean closable;
        public float fullscreenShare;
        public boolean viewsOpen;
        public boolean searchOpen;
        public WindowPage optionsOpen;
        public TabMark closedMark = TabMark.NONE;
        public boolean moving;
        public WindowPage dragging;
        public List<WindowPage> draggedGroup = Collections.emptyList();
        public int draggedLeft = Integer.MIN_VALUE;
        public double draggedLeftExact = Double.NaN;
        public boolean resizing;
        public boolean gliding;
    }

    public static int tabRunLeftInset() {
        return STRIP_INSET + LEAD_RUN;
    }

    public static int rowTop(int rowBottom) {
        return rowBottom - ROW_HEIGHT;
    }

    static boolean inRowBand(Row row, double mouseY) {
        double y = mouseY - row.fractionY;
        return y >= rowTop(row.rowBottom) && y < row.rowBottom;
    }

    static int toolStripLeft(Row row) {
        return row.offsetX + row.left - STRIP_INSET;
    }

    double toolStripRight(FontRenderer font, Row row) {
        layout(font, row);
        return row.offsetX + this.endEdge + this.endFraction + STRIP_INSET;
    }

    void setToolStripHole(LostTalesUiHitBox hole) {
        this.toolStripHole = hole;
    }

    static boolean inStripBand(Row row, double mouseY) {
        double y = mouseY - row.fractionY;
        return y >= rowTop(row.rowBottom) && y < row.rowBottom
                + WindowPlacement.TOOL_STRIP_HEIGHT;
    }

    public LostTalesUiHitBox lockControlBox(Row row) {
        if (this.lockX < 0) {
            return null;
        }
        LostTalesUiHitBox box = lockBox(this.lockX, row.rowBottom);
        return new LostTalesUiHitBox(box.left + row.offsetX + row.fractionX
                + this.endFraction, box.top + row.fractionY, box.width,
                box.height);
    }

    public LostTalesUiHitBox newPageControlBox(Row row) {
        if (this.newPageX < 0) {
            return null;
        }
        LostTalesUiHitBox box = endControlBox(this.newPageX,
                this.newPageWidth, LostTalesUiSheet.PLUS.getHeight(),
                row.rowBottom);
        return new LostTalesUiHitBox(box.left + row.offsetX + row.fractionX
                + this.newPageRunFraction, box.top + row.fractionY,
                box.width, box.height);
    }

    public LostTalesUiHitBox fullscreenControlBox(Row row) {
        if (this.windowFullscreenX < 0) {
            return null;
        }
        LostTalesUiHitBox box = endControlBox(this.windowFullscreenX,
                FULLSCREEN_WIDTH, LostTalesUiSheet.FULLSCREEN.getHeight(),
                row.rowBottom);
        return new LostTalesUiHitBox(box.left + row.offsetX + row.fractionX,
                box.top + row.fractionY, box.width, box.height);
    }

    public Hit hitAt(FontRenderer font, Row row, double mouseX, double mouseY) {
        if (!inRowBand(row, mouseY)) {
            return null;
        }
        List<Tab> tabs = layout(font, row);
        double localX = mouseX - row.offsetX - row.fractionX;
        double localY = mouseY - row.fractionY;
        if (tabs.isEmpty()) {
            return null;
        }
        int bottom = row.rowBottom;
        for (int index = 0; index < tabs.size(); index++) {
            Tab tab = tabs.get(index);
            if (localX < tab.x || localX >= tab.x + tab.width) {
                continue;
            }
            int tabTop = tabTop(bottom, isForward(row, tab.tab));
            if (tab.closeX >= 0 && tabControlBox(tab.closeX, tabTop)
                    .contains(localX, localY)) {
                return new Hit(HitKind.CLOSE, tab.tab);
            }
            if (tab.optionsX >= 0 && optionsBox(tab.optionsX, tabTop)
                    .contains(localX, localY)) {
                return new Hit(HitKind.OPTIONS, tab.tab);
            }
            if (tab.draftX >= 0 && draftBox(tab.draftX, tabTop)
                    .contains(localX, localY)) {
                return new Hit(HitKind.DRAFT, tab.tab);
            }
            return new Hit(HitKind.TAB, tab.tab);
        }
        if (viewsBox(row.left, bottom).contains(localX, localY)) {
            return new Hit(HitKind.VIEWS, null);
        }
        if (searchBox(row.left, bottom).contains(localX, localY)) {
            return new Hit(HitKind.SEARCH, null);
        }
        if (this.lockX >= 0 && lockBox(this.lockX, bottom)
                .contains(localX, localY)) {
            return new Hit(HitKind.LOCK, null);
        }
        if (this.newPageX >= 0 && endControlBox(this.newPageX,
                this.newPageWidth, LostTalesUiSheet.PLUS.getHeight(), bottom)
                .contains(localX, localY)) {
            return new Hit(HitKind.NEW_PAGE, null);
        }
        if (this.windowMenuX >= 0 && endControlBox(this.windowMenuX,
                MORE_WIDTH, LostTalesUiSheet.MORE.getHeight(), bottom)
                .contains(localX, localY)) {
            return new Hit(HitKind.WINDOW_MENU, null);
        }
        if (this.windowFullscreenX >= 0 && endControlBox(
                this.windowFullscreenX, FULLSCREEN_WIDTH,
                LostTalesUiSheet.FULLSCREEN.getHeight(), bottom)
                .contains(localX, localY)) {
            return new Hit(HitKind.WINDOW_FULLSCREEN, null);
        }
        if (this.windowCloseX >= 0 && endControlBox(this.windowCloseX,
                CLOSE_WIDTH, LostTalesUiSheet.CLOSE.getHeight(), bottom)
                .contains(localX, localY)) {
            return new Hit(HitKind.WINDOW_CLOSE, null);
        }
        if (localX >= this.controlsRight && localX < row.right) {
            return new Hit(HitKind.GRIP, null);
        }
        return null;
    }

    private boolean isOverGripHandle(FontRenderer font, Row row, double mouseX,
                             double mouseY) {
        if (row == null || !inRowBand(row, mouseY)) {
            return false;
        }
        layout(font, row);
        if (row.right - this.controlsRight < MIN_GRIP_WIDTH) {
            return false;
        }
        double localX = mouseX - row.offsetX - row.fractionX;
        double localY = mouseY - row.fractionY;
        return gripGlyphBox(row.right, row.rowBottom)
                .grown(END_CONTROL_SLACK).contains(localX, localY);
    }

    public boolean stripContains(FontRenderer font, Row row, double mouseX,
                          double mouseY) {
        if (row == null || !inStripBand(row, mouseY)) {
            return false;
        }
        layout(font, row);
        double localX = mouseX - row.offsetX - row.fractionX;
        return localX >= row.left - STRIP_INSET
                && localX < this.endEdge + this.endFraction + STRIP_INSET;
    }

    int dropIndexAt(FontRenderer font, Row row, int runLeft, int runWidth) {
        List<Tab> tabs = layout(font, row);
        int centre = runLeft + runWidth / 2;
        for (int index = 0; index < tabs.size(); index++) {
            Tab tab = tabs.get(index);
            int right = tab.x + tab.width;
            if (index + 1 < tabs.size()
                    && isPair(row.splitPairs, tab.tab, tabs.get(index + 1).tab)) {
                right = tabs.get(index + 1).x + tabs.get(index + 1).width;
                index++;
            }
            if (centre < (tab.x + right) / 2) {
                return tab.rowIndex;
            }
        }
        return row.tabs.size();
    }

    public void draw(FontRenderer font, PointerRegions regions, Row row,
              double mouseX, double mouseY, float alphaScale) {
        if (!Double.isNaN(this.heldWidth) && !pointerOnRow(row, mouseX,
                mouseY)) {
            this.heldWidth = Double.NaN;
            this.cachedFont = null;
        }
        List<Tab> tabs = layout(font, row);
        this.bare = row.bare;
        this.locked = row.locked;
        this.optionsOpen = row.optionsOpen;
        if (row.dragging == null) {
            this.reorderOwner = null;
            this.reorderLatch.clear();
        }
        if (tabs.isEmpty()) {
            return;
        }
        advanceRow(tabs, row);
        List<Tab> drawnTabs = withLeaving(tabs);
        this.alphaScale = Math.max(0.0F, Math.min(1.0F, alphaScale));
        // No hit testing while a tab, an edge or the window is being dragged. It would highlight
        // tabs the pointer only passes over.
        Hit hovered = row.dragging != null || row.resizing || row.moving
                ? null
                : hitAt(font, row, mouseX, mouseY);
        int bottom = row.rowBottom;
        float stripRight = row.offsetX + this.endEdge + this.endFraction
                + STRIP_INSET;
        LostTalesUiHitBox views = viewsBox(row.left, bottom);
        int viewsLeft = row.offsetX + (int)views.left;
        LostTalesUiHitBox search = searchBox(row.left, bottom);
        int searchLeft = row.offsetX + (int)search.left;
        int leadTop = (int)search.top;
        this.drawnStripArgb = WindowStyle.surfaceArgb(
                surfaceShare());
        this.joinedPairs = joinedPairs(row, tabs);
        Tab[] joined = null;
        for (Tab[] pair : this.joinedPairs) {
            if (isForward(row, pair[0].tab) || isForward(row, pair[1].tab)) {
                joined = pair;
            }
        }
        drawStripAround(row, drawnTabs, row.offsetX + row.left - STRIP_INSET,
                rowTop(bottom), stripRight, bottom - 1,
                new float[] {viewsLeft, searchLeft}, leadTop,
                this.drawnStripArgb);
        this.rowClipBottom = row.rowBottomExact - 1.0D;
        this.clipFractionX = row.fractionX;
        Tab selectedTab = null;
        Tab partnerTab = null;
        boolean masked = false;
        boolean clipped = LostTalesUiClip.beginRows(
                Minecraft.getMinecraft(), Double.NaN,
                this.rowClipBottom, true);
        try {
            drawStripShade(row, drawnTabs,
                    row.offsetX + row.left - STRIP_INSET, stripRight, bottom);
            this.gripFade = WindowStyle.hoverFade(
                    this.gripFade, row.moving || !row.locked
                            && isOverGripHandle(font, row, mouseX, mouseY),
                    this.frameElapsed);
            GL11.glPushMatrix();
            GL11.glTranslatef(this.endFraction, 0.0F, 0.0F);
            try {
                if (!row.bare) {
                    drawGrip(row.offsetX + this.controlsRight,
                            row.offsetX + this.endEdge, bottom,
                            this.gripFade, row.locked);
                }
            } finally {
                GL11.glPopMatrix();
            }
            masked = beginCarriedMask(row, tabs, bottom, stripRight);
            for (int index = 0; index < this.leavingTabs.size(); index++) {
                drawTab(font, this.leavingTabs.get(index), row, bottom, null,
                        false);
            }
            for (int index = 0; index < tabs.size(); index++) {
                Tab tab = tabs.get(index);
                if (tab.tab.equals(row.selected)) {
                    selectedTab = tab;
                    continue;
                }
                if (tab.tab.equals(row.splitPartner)) {
                    partnerTab = tab;
                    continue;
                }
                if (isCarried(row, tab.tab)) {
                    continue;
                }
                Tab[] pair = pairOf(tab);
                if (pair != null) {
                    if (tab == pair[0]) {
                        drawJoinedTab(font, pair[0], pair[1], row, bottom,
                                hovered, false);
                    }
                    continue;
                }
                drawTab(font, tab, row, bottom, hovered, false);
            }
            if (!row.bare && this.lockX >= 0) {
                GL11.glPushMatrix();
                GL11.glTranslatef(this.endFraction, 0.0F, 0.0F);
                try {
                    drawLock(row.offsetX + this.lockX, bottom, row.locked,
                            row.lockLit || hovered != null
                                    && hovered.kind == HitKind.LOCK,
                            step(this.lockMotion, hovered, HitKind.LOCK));
                } finally {
                    GL11.glPopMatrix();
                }
            }
            GL11.glPushMatrix();
            GL11.glTranslatef(this.newPageRunFraction, 0.0F, 0.0F);
            if (!row.bare && this.tabDividerX >= 0) {
                drawDivider(row.offsetX + this.tabDividerX, bottom);
            }
            if (!row.bare && this.newPageX >= 0) {
                drawEndControl(LostTalesUiSheet.PLUS,
                        LostTalesUiSheet.PLUS_LIT,
                        step(this.newPageMotion, hovered, HitKind.NEW_PAGE),
                        row.offsetX + this.newPageX, bottom, false);
                if (!this.newPageMark.isNone()) {
                    this.newPageMark.drawAt(row.offsetX + this.newPageX
                                    + PLUS_WIDTH + COUNTER_GAP,
                            centredInStrip(bottom, this.newPageMark.height()),
                            scaled(0xFF));
                }
            }
            GL11.glPopMatrix();
            step(this.viewsMotion, hovered, HitKind.VIEWS, row.viewsOpen);
            step(this.searchMotion, hovered, HitKind.SEARCH, row.searchOpen);
            if (!row.bare) {
                drawViews(viewsLeft, leadTop);
                drawSearch(searchLeft, leadTop, row.searchOpen,
                        hovered != null && hovered.kind == HitKind.SEARCH);
            }
            GL11.glPushMatrix();
            GL11.glTranslatef(this.endFraction, 0.0F, 0.0F);
            try {
                if (!row.bare && this.firstDividerX >= 0) {
                    drawDivider(row.offsetX + this.firstDividerX, bottom);
                }
                if (!row.bare && this.windowMenuX >= 0) {
                    drawEndControl(LostTalesUiSheet.MORE,
                            LostTalesUiSheet.MORE_HOVER,
                            step(this.windowMenuMotion, hovered,
                                    HitKind.WINDOW_MENU),
                            row.offsetX + this.windowMenuX, bottom, false);
                }
                if (!row.bare && this.windowFullscreenX >= 0) {
                    drawFullscreenControl(row.fullscreenShare, row.locked,
                            step(this.windowFullscreenMotion, hovered,
                                    HitKind.WINDOW_FULLSCREEN),
                            row.offsetX + this.windowFullscreenX, bottom);
                }
                if (!row.bare && this.windowCloseX >= 0) {
                    drawEndControl(LostTalesUiSheet.CLOSE,
                            LostTalesUiSheet.CLOSE_HOVER,
                            step(this.windowCloseMotion,
                                    row.locked ? null : hovered,
                                    HitKind.WINDOW_CLOSE),
                            row.offsetX + this.windowCloseX, bottom,
                            row.locked);
                }
                if (!row.bare && this.secondDividerX >= 0) {
                    drawDivider(row.offsetX + this.secondDividerX, bottom);
                }
            } finally {
                GL11.glPopMatrix();
            }
        } finally {
            LostTalesUiClip.end(clipped);
        }
        float selectedLeft = 0.0F;
        float selectedRight = 0.0F;
        if (selectedTab != null) {
            selectedLeft = row.offsetX + drawnX(row, selectedTab)
                    - SELECTED_FOOT;
            selectedRight = selectedLeft + drawnWidth(row, selectedTab)
                    + 2 * SELECTED_FOOT;
            if (partnerTab != null) {
                float partnerLeft = row.offsetX + drawnX(row, partnerTab)
                        - SELECTED_FOOT;
                float partnerRight = partnerLeft + drawnWidth(row, partnerTab)
                        + 2 * SELECTED_FOOT;
                selectedLeft = Math.min(selectedLeft, partnerLeft);
                selectedRight = Math.max(selectedRight, partnerRight);
            }
        }
        float ruleLeft = row.offsetX + row.left - STRIP_INSET;
        int ruleRowArgb = toolSurfaceArgb();
        if (selectedRight <= selectedLeft || selectedRight <= ruleLeft
                || selectedLeft >= stripRight) {
            LostTalesUiInk.fillRect(ruleLeft, bottom - 1,
                    stripRight, bottom, ruleRowArgb);
        } else {
            LostTalesUiInk.fillRect(ruleLeft, bottom - 1,
                    Math.max(ruleLeft, selectedLeft), bottom, ruleRowArgb);
            LostTalesUiInk.fillRect(
                    Math.min(stripRight, selectedRight), bottom - 1,
                    stripRight, bottom, ruleRowArgb);
        }
        LostTalesUiRules.drawRuleAround(
                row.offsetX + row.left - STRIP_INSET, stripRight,
                bottom - 1, bottom, scaled(0xFF), selectedLeft,
                selectedRight);
        if (selectedTab != null && !isCarried(row, selectedTab.tab)) {
            if (masked) {
                resumeCarriedMask();
            }
            this.rowClipBottom = row.rowBottomExact;
            if (joined != null && !isCarried(row, joined[0].tab)) {
                drawJoinedTab(font, joined[0], joined[1], row, bottom, hovered,
                        true);
            } else if (joined == null) {
                drawTab(font, selectedTab, row, bottom, hovered, true);
            }
        } else if (partnerTab != null && !isCarried(row, partnerTab.tab)) {
            this.rowClipBottom = row.rowBottomExact;
            drawTab(font, partnerTab, row, bottom, hovered, true, false);
        }
        if (masked) {
            endCarriedMask(row, bottom, stripRight);
        }
        for (int index = 0; index < tabs.size(); index++) {
            Tab tab = tabs.get(index);
            if (!isCarried(row, tab.tab)) {
                continue;
            }
            Tab[] pair = pairOf(tab);
            if (pair != null) {
                if (tab == pair[0]) {
                    boolean forward = isForward(row, pair[0].tab)
                            || isForward(row, pair[1].tab);
                    this.rowClipBottom = forward ? row.rowBottomExact
                            : row.rowBottomExact - 1.0D;
                    boolean cut = !forward
                            && LostTalesUiClip.beginRows(
                                    Minecraft.getMinecraft(), Double.NaN,
                                    this.rowClipBottom, true);
                    try {
                        drawJoinedTab(font, pair[0], pair[1], row, bottom,
                                hovered, forward);
                    } finally {
                        LostTalesUiClip.end(cut);
                    }
                }
                continue;
            }
            boolean inFront = tab.tab.equals(row.selected);
            this.rowClipBottom = inFront ? row.rowBottomExact
                    : row.rowBottomExact - 1.0D;
            boolean cut = !inFront
                    && LostTalesUiClip.beginRows(
                            Minecraft.getMinecraft(), Double.NaN,
                            this.rowClipBottom, true);
            try {
                drawTab(font, tab, row, bottom, hovered, inFront);
            } finally {
                LostTalesUiClip.end(cut);
            }
        }
        float stripLeft = row.offsetX + row.left - STRIP_INSET;
        int toolBottom = bottom + WindowPlacement.TOOL_STRIP_HEIGHT;
        int toolArgb = toolSurfaceArgb();
        this.drawnToolArgb = toolArgb;
        LostTalesUiHitBox hole = this.toolStripHole;
        if (hole == null) {
            LostTalesUiInk.fillRect(stripLeft, bottom, stripRight,
                    toolBottom, toolArgb);
        } else {
            float holeLeft = (float) hole.left;
            float holeTop = (float) hole.top;
            float holeRight = (float) (hole.left + hole.width);
            float holeBottom = (float) (hole.top + hole.height);
            LostTalesUiInk.fillRect(stripLeft, bottom, stripRight,
                    holeTop, toolArgb);
            LostTalesUiInk.fillRect(stripLeft, holeTop, holeLeft,
                    holeBottom, toolArgb);
            LostTalesUiInk.fillRect(holeRight, holeTop, stripRight,
                    holeBottom, toolArgb);
            LostTalesUiInk.fillRect(stripLeft, holeBottom, stripRight,
                    toolBottom, toolArgb);
        }
        LostTalesUiRules.drawRule(stripLeft, stripRight,
                toolBottom - 1, toolBottom, scaled(0xFF));
        regions.addWindow(row.offsetX + row.left - STRIP_INSET,
                rowTop(bottom), (int)Math.ceil(stripRight), toolBottom);
    }

    private int toolSurfaceArgb() {
        return LostTalesUiInk.argb(
                LostTalesUiInk.blend(
                        LostTalesUiTheme.secondaryRgb(),
                        this.toolGlowRgb, this.toolGlow * GLOW_TINT),
                scaled(TAB_SURFACE_ALPHA));
    }

    private static float raisedBy(Tab tab) {
        return (float)snapped(tab.lift * LIFT_PIXELS, displayStep());
    }

    private float surfaceShare() {
        return this.alphaScale
                * WindowStyle.opacity(Minecraft.getMinecraft());
    }

    private static int centredInInterior(int interiorTop, int height) {
        return interiorTop + LostTalesUiInk.centredStart(INTERIOR_HEIGHT,
                height);
    }

    private int scaled(int alpha) {
        int result = Math.round(alpha * this.alphaScale);
        return result < LostTalesUiInk.MIN_VISIBLE_ALPHA
                ? 0 : result;
    }

    private void drawStripAround(Row row, List<Tab> tabs, float left,
                                 float top, float right, float bottom,
                                 float[] holeLefts, float holeTop,
                                 int argb) {
        int count = tabs.size();
        float[] lefts = new float[count];
        float[] rights = new float[count];
        float[] tops = new float[count];
        float[] edges = new float[count * 4 + holeLefts.length * 4 + 2];
        float holeBottom = holeTop + LEAD_SIZE;
        int edgeCount = 0;
        edges[edgeCount++] = left;
        edges[edgeCount++] = right;
        for (int index = 0; index < count; index++) {
            Tab tab = tabs.get(index);
            lefts[index] = row.offsetX + drawnX(row, tab);
            rights[index] = lefts[index] + drawnWidth(row, tab);
            Tab[] pair = pairOf(tab);
            if (pair != null) {
                lefts[index] = row.offsetX + drawnX(row, pair[0]);
                rights[index] = row.offsetX + drawnX(row, pair[1])
                        + drawnWidth(row, pair[1]);
            }
            tops[index] = tabTop(row.rowBottom,
                    isForward(row, tab.tab)) - raisedBy(tab);
            float[] tabEdges = {lefts[index], lefts[index] + 1.0F,
                    rights[index] - 1.0F, rights[index]};
            for (float edge : tabEdges) {
                if (edge > left && edge < right) {
                    edges[edgeCount++] = edge;
                }
            }
        }
        for (float holeLeft : holeLefts) {
            float[] holeEdges = {holeLeft, holeLeft + 1.0F,
                    holeLeft + LEAD_SIZE - 1.0F, holeLeft + LEAD_SIZE};
            for (float edge : holeEdges) {
                if (edge > left && edge < right) {
                    edges[edgeCount++] = edge;
                }
            }
        }
        java.util.Arrays.sort(edges, 0, edgeCount);
        for (int index = 0; index + 1 < edgeCount; index++) {
            float from = edges[index];
            float to = edges[index + 1];
            if (to <= from) {
                continue;
            }
            float middle = (from + to) / 2.0F;
            float cover = bottom;
            for (int tabIndex = 0; tabIndex < count; tabIndex++) {
                if (middle < lefts[tabIndex] || middle >= rights[tabIndex]) {
                    continue;
                }
                boolean chamfer = middle < lefts[tabIndex] + 1.0F
                        || middle >= rights[tabIndex] - 1.0F;
                cover = Math.min(cover, tops[tabIndex] + (chamfer ? 1 : 0));
            }
            float holeLeft = holeUnder(holeLefts, middle);
            if (!Float.isNaN(holeLeft)) {
                boolean corner = middle < holeLeft + 1.0F
                        || middle >= holeLeft + LEAD_SIZE - 1.0F;
                float cutTop = holeTop + (corner ? 1.0F : 0.0F);
                float cutBottom = holeBottom - (corner ? 1.0F : 0.0F);
                if (Math.min(cover, cutTop) > top) {
                    LostTalesUiInk.fillRect(from, top, to,
                            Math.min(cover, cutTop), argb);
                }
                if (cover > Math.max(top, cutBottom)) {
                    LostTalesUiInk.fillRect(from,
                            Math.max(top, cutBottom), to, cover, argb);
                }
                continue;
            }
            if (cover > top) {
                LostTalesUiInk.fillRect(from, top, to, cover,
                        argb);
            }
        }
    }

    private static float holeUnder(float[] holeLefts, float x) {
        for (float holeLeft : holeLefts) {
            if (x >= holeLeft && x < holeLeft + LEAD_SIZE) {
                return holeLeft;
            }
        }
        return Float.NaN;
    }

    private void drawTab(FontRenderer font, Tab tab, Row row,
                         int rowBottom, Hit hovered, boolean selected) {
        drawTab(font, tab, row, rowBottom, hovered, selected, selected);
    }

    private void drawTab(FontRenderer font, Tab tab, Row row,
                         int rowBottom, Hit hovered, boolean selected,
                         boolean focused) {
        float left = row.offsetX + drawnX(row, tab);
        float width = drawnWidth(row, tab);
        if (width <= 0.0F) {
            return;
        }
        float right = left + width;
        float lit = litShare(row, tab, hovered);
        int top = rowBottom - HEIGHT - (selected ? LIFT : 0);
        float raised = raisedBy(tab);
        drawTabShape(left, right, top, raised, selected, lit, tab.lift,
                tab.tab.tone(), tab.glow * GLOW_TINT, scaled(0xFF),
                scaled(TAB_SURFACE_ALPHA));
        if (!selected && lit < 1.0F) {
            drawTabShade(tab, left, right, rowBottom, 1.0F - lit);
        }
        drawTabInside(font, tab, row, hovered, left, right, top, raised, lit,
                focused, focused);
    }

    private float litShare(Row row, Tab tab, Hit hovered) {
        boolean carried = isCarried(row, tab.tab);
        tab.hoverFade = WindowStyle.hoverFade(tab.hoverFade,
                carried || hovered != null && tab.tab.equals(hovered.tab),
                this.frameElapsed);
        return row.marked.contains(tab.tab) ? 1.0F : tab.hoverFade;
    }

    private void drawJoinedTab(FontRenderer font, Tab first, Tab second,
                               Row row, int rowBottom, Hit hovered,
                               boolean forward) {
        float firstLeft = row.offsetX + drawnX(row, first);
        float firstRight = firstLeft + drawnWidth(row, first);
        float secondLeft = row.offsetX + drawnX(row, second);
        float secondRight = secondLeft + drawnWidth(row, second);
        if (firstRight <= firstLeft || secondRight <= secondLeft) {
            return;
        }
        Tab front = second.tab.equals(row.selected) ? second : first;
        float firstLit = litShare(row, first, hovered);
        float secondLit = litShare(row, second, hovered);
        float lit = forward ? 1.0F : Math.max(firstLit, secondLit);
        int top = rowBottom - HEIGHT - (forward ? LIFT : 0);
        float raised = Math.max(raisedBy(first), raisedBy(second));
        drawTabShape(firstLeft, secondRight, top, raised, forward, lit,
                Math.max(first.lift, second.lift), front.tab.tone(),
                Math.max(first.glow, second.glow) * GLOW_TINT, scaled(0xFF),
                scaled(TAB_SURFACE_ALPHA));
        if (!forward && lit < 1.0F) {
            drawTabShade(first, firstLeft, firstRight, rowBottom, 1.0F - lit);
            drawTabShade(second, secondLeft, secondRight, rowBottom,
                    1.0F - lit);
        }
        float seam = secondLeft - TAB_GAP;
        int seamX = (int)Math.floor(seam);
        GL11.glPushMatrix();
        GL11.glTranslatef(seam - seamX, -raised, 0.0F);
        try {
            drawDivider(seamX, rowBottom);
        } finally {
            GL11.glPopMatrix();
        }
        drawTabInside(font, first, row, hovered, firstLeft, firstRight, top,
                raised, forward ? firstLit : lit, forward && first == front,
                forward);
        drawTabInside(font, second, row, hovered, secondLeft, secondRight,
                top, raised, forward ? secondLit : lit,
                forward && second == front, forward);
    }

    private static List<Tab[]> joinedPairs(Row row, List<Tab> tabs) {
        List<Tab[]> pairs = null;
        for (int index = 0; index + 1 < tabs.size(); index++) {
            Tab left = tabs.get(index);
            Tab right = tabs.get(index + 1);
            if (isPair(row.splitPairs, left.tab, right.tab)
                    && isCarried(row, left.tab) == isCarried(row, right.tab)) {
                if (pairs == null) {
                    pairs = new ArrayList<Tab[]>(2);
                }
                pairs.add(new Tab[] {left, right});
                index++;
            }
        }
        return pairs == null ? Collections.<Tab[]>emptyList() : pairs;
    }

    private Tab[] pairOf(Tab tab) {
        for (Tab[] pair : this.joinedPairs) {
            if (pair[0] == tab || pair[1] == tab) {
                return pair;
            }
        }
        return null;
    }

    private void drawTabInside(FontRenderer font, Tab tab, Row row,
                               Hit hovered, float left, float right, int top,
                               float raised, float lit, boolean focused,
                               boolean keepsCross) {
        float width = right - left;
        int channelRgb = tab.tab.tone();
        GL11.glPushMatrix();
        GL11.glTranslatef(0.0F, -raised, 0.0F);
        try {
            drawAccent(left + BORDER_WIDTH, right - BORDER_WIDTH,
                    top + ACCENT_ROW, channelRgb, scaled(0xFF));
            double laidWidth = tab.laidWidth(width);
            float contentShare = laidWidth > width
                    ? (float)Math.max(0.0D, Math.min(1.0D, width / laidWidth))
                    : 1.0F;
            int textAlpha = Math.round(scaled(0xFF) * contentShare);
            int labelRgb = LostTalesUiInk.blend(
                    LostTalesUiInk.IVORY, channelRgb,
                    focused ? 1.0F : lit);
            float closeFade = closeShare(row, keepsCross);
            float optionsFade = row.bare ? 0.0F : this.optionsShown.clamped();
            float draftFade = tab.draft ? this.draftShown.clamped() : 0.0F;
            TabRoom room = roomFor(laidWidth, iconWidth(tab.tab),
                    tab.labelWidth, drawnDraftWidth(tab, roomPhase(draftFade)),
                    roomPhase(closeFade), roomPhase(optionsFade));
            boolean labelHovered = hovered != null
                    && hovered.kind == HitKind.TAB
                    && tab.tab.equals(hovered.tab);
            tab.nameSlide.step(labelHovered, LostTalesUiCutName.overflow(
                    tab.labelWidth, (float)room.labelRoom), this.frameElapsed);
            // A scissor replaces the one before it, so the row's lower cut goes with it.
            boolean clipped = LostTalesUiClip.begin(
                    Minecraft.getMinecraft(), clipX(left),
                    clipX(right - BORDER_WIDTH), Double.NaN,
                    this.rowClipBottom, true);
            try {
                drawTabContents(font, tab, hovered, left, right,
                        top + INTERIOR_TOP, room, inkPhase(draftFade),
                        labelRgb, textAlpha);
                drawTabClose(tab, hovered, room, inkPhase(closeFade), left,
                        top + INTERIOR_TOP, textAlpha);
                drawTabOptions(tab, hovered, room, inkPhase(optionsFade),
                        left, top + INTERIOR_TOP, textAlpha);
            } finally {
                LostTalesUiClip.end(clipped);
            }
        } finally {
            GL11.glPopMatrix();
        }
    }

    private void drawTabContents(FontRenderer font, Tab tab, Hit hovered,
                                 float left, float right, int interiorTop,
                                 TabRoom room, float draftShare,
                                 int labelRgb, int textAlpha) {
        // The font draws at whole coordinates, so the matrix carries the fraction and the glyphs
        // land on the same pixels as the tab artwork.
        int wholeLeft = (int)Math.floor(left);
        float fraction = left - wholeLeft;
        int textX = wholeLeft + PADDING_X;
        int textY = centredInInterior(interiorTop, CAP_HEIGHT);
        double contentRight = Math.min(right - BORDER_WIDTH,
                left + room.contentRight);
        if (tab.icon) {
            drawTabIcon(tab, textX, fraction, interiorTop, textAlpha, left,
                    contentRight);
            textX += TabIcons.SLOT + TabIcons.GAP;
        }
        drawTabLabel(font, tab, textX, fraction, textY, labelRgb, textAlpha,
                left, right, room.labelRoom);
        drawTabDraft(tab, hovered, textX + fraction + room.labelRoom, textY,
                textAlpha, draftShare, left, contentRight);
    }

    private void drawTabIcon(final Tab tab, final int x, final float fraction,
                             int interiorTop, final int alpha, float tabLeft,
                             double contentRight) {
        double iconLeft = x + fraction;
        double iconRight = iconLeft + TabIcons.SLOT;
        final TabMark mark = TabMark.of(tab.tab);
        if (iconLeft >= contentRight) {
            return;
        }
        final int y = centredInInterior(interiorTop, TabIcons.SIZE);
        final float visible = (float)Math.max(0.0D, Math.min(1.0D,
                (contentRight - iconLeft) / TabIcons.SLOT));
        LostTalesUiFading.FadingPainter painter =
                new LostTalesUiFading.FadingPainter() {
                    @Override
                    public void paint(float share) {
                        int shown = Math.round(alpha * visible * share);
                        if (shown < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
                            return;
                        }
                        GL11.glPushMatrix();
                        GL11.glTranslatef(fraction, 0.0F, 0.0F);
                        try {
                            tab.tab.drawIcon(Minecraft.getMinecraft(), x,
                                    y, shown, mark);
                        } finally {
                            GL11.glPopMatrix();
                        }
                    }
                };
        if (iconRight <= contentRight) {
            painter.paint(1.0F);
            return;
        }
        double clipLeft = Math.max(tabLeft, iconLeft);
        float depth = LostTalesUiFading.sideFadeDepth(
                contentRight - clipLeft);
        LostTalesUiFading.drawFading(Minecraft.getMinecraft(),
                clipX(clipLeft), clipX(contentRight), Double.NaN,
                this.rowClipBottom, depth, 0.0F,
                LostTalesUiFading.sideFadeStrength(
                        iconRight - contentRight, depth), painter);
    }

    private void drawTabLabel(FontRenderer font, Tab tab, int textX,
                              float fraction, int textY, int labelRgb,
                              int textAlpha, float tabLeft, float tabRight,
                              double labelRoom) {
        String text = tab.muted ? "§o" + tab.label : tab.label;
        if (tab.labelWidth <= labelRoom) {
            drawWords(font, text, textX, fraction, textY, labelRgb,
                    textAlpha);
            return;
        }
        float roomLeft = textX + fraction;
        float room = (float)Math.min(labelRoom,
                tabRight - BORDER_WIDTH - roomLeft);
        LostTalesUiCutName.drawTextSlid(font, text, roomLeft, textY, room,
                labelRgb, textAlpha, tab.nameSlide.offset());
    }

    private void drawStripShade(Row row, List<Tab> tabs, float left,
                                float right, int bottom) {
        int alpha = scaled(LostTalesUiRules.EDGE_FADE_ALPHA);
        List<Tab> ordered = new ArrayList<Tab>(tabs);
        final Row drawnIn = row;
        Collections.sort(ordered, new Comparator<Tab>() {
            @Override
            public int compare(Tab a, Tab b) {
                return Float.compare(drawnX(drawnIn, a), drawnX(drawnIn, b));
            }
        });
        float cursor = left;
        for (Tab tab : ordered) {
            float tabLeft = row.offsetX + drawnX(row, tab);
            float tabRight = Math.min(right, tabLeft + drawnWidth(row, tab));
            if (tabRight <= cursor) {
                continue;
            }
            Tab[] pair = pairOf(tab);
            if (tabLeft > cursor && !(pair != null && tab == pair[1])) {
                LostTalesUiRules.drawEdgeFade(left, right, cursor,
                        tabLeft, bottom - 1, rowTop(bottom),
                        WindowStyle.TOP_EDGE_FADE_HEIGHT,
                        alpha, LostTalesUiTheme.primaryRgb(), false);
            }
            cursor = tabRight;
        }
        if (cursor < right) {
            LostTalesUiRules.drawEdgeFade(left, right, cursor,
                    right, bottom - 1, rowTop(bottom),
                    WindowStyle.TOP_EDGE_FADE_HEIGHT, alpha,
                    LostTalesUiTheme.primaryRgb(), false);
        }
    }

    private void drawTabShade(Tab tab, float left, float right,
                              int rowBottom, float share) {
        LostTalesUiRules.drawBellFade(left, right, rowBottom - 1,
                rowTop(rowBottom),
                WindowStyle.TOP_EDGE_FADE_HEIGHT,
                scaled(Math.round(LostTalesUiRules.EDGE_FADE_ALPHA
                        * share)),
                tab.tab.tone());
    }

    private static int tabSurfaceRgb(boolean selected, float lit) {
        return selected ? LostTalesUiTheme.secondaryRgb()
                : LostTalesUiInk.blend(
                        LostTalesUiTheme.primaryRgb(),
                        LostTalesUiTheme.secondaryRgb(), lit);
    }

    private double clipX(double rowX) {
        return rowX + this.clipFractionX;
    }

    private static void drawWords(FontRenderer font, String text, int x,
                                  float fraction, int y, int rgb, int alpha) {
        GL11.glPushMatrix();
        GL11.glTranslatef(fraction, 0.0F, 0.0F);
        try {
            LostTalesUiInk.drawText(font, text, x, y, rgb, alpha);
        } finally {
            GL11.glPopMatrix();
        }
    }

    private void drawTabDraft(Tab tab, Hit hovered, double exactX, int textY,
                              int textAlpha, float draftShare, float tabLeft,
                              double contentRight) {
        if (this.bare) {
            return;
        }
        int draftAlpha = Math.round(textAlpha * draftShare);
        if (draftAlpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        double placed = snapped(exactX, displayStep());
        int textX = (int)Math.floor(placed) + COUNTER_GAP;
        float fraction = (float)(placed - Math.floor(placed));
        boolean clipped = LostTalesUiClip.begin(
                Minecraft.getMinecraft(), clipX(tabLeft), clipX(contentRight),
                Double.NaN, this.rowClipBottom, true);
        GL11.glPushMatrix();
        GL11.glTranslatef(fraction, 0.0F, 0.0F);
        try {
            LostTalesUiButton.drawGlyph(LostTalesUiSheet.DRAFT,
                    LostTalesUiSheet.DRAFT_HOVER,
                    step(tab.draftMotion, hovered, tab, HitKind.DRAFT),
                    textX, textY + 1, draftAlpha);
        } finally {
            GL11.glPopMatrix();
            LostTalesUiClip.end(clipped);
        }
    }

    private void drawTabClose(Tab tab, Hit hovered, TabRoom room,
                              float closeShare, float left, int interiorTop,
                              int controlAlpha) {
        if (this.bare) {
            return;
        }
        int closeAlpha = Math.round(controlAlpha * closeShare);
        if (closeAlpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        drawTabControl(LostTalesUiSheet.CLOSE, LostTalesUiSheet.CLOSE_HOVER,
                step(tab.closeMotion, this.locked ? null : hovered, tab,
                        HitKind.CLOSE),
                (float)snappedLeft(left + room.closeLeft, displayStep()),
                centredInInterior(interiorTop, CONTROL_SIZE),
                heldAlpha(closeAlpha, this.locked));
    }

    private void drawTabOptions(Tab tab, Hit hovered, TabRoom room,
                                float optionsShare, float left,
                                int interiorTop, int controlAlpha) {
        if (this.bare) {
            return;
        }
        int alpha = Math.round(controlAlpha * optionsShare);
        if (alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        boolean open = tab.tab.equals(this.optionsOpen);
        LostTalesUiButtonMotion motion = tab.optionsMotion;
        boolean under = hovered != null
                && hovered.kind == HitKind.OPTIONS
                && tab.tab.equals(hovered.tab);
        motion.advance(System.nanoTime(), open || under, under,
                under && Mouse.isButtonDown(0));
        float x = (float)snappedLeft(left + room.optionsLeft, displayStep());
        int y = centredInInterior(interiorTop, CONTROL_SIZE)
                + LostTalesUiInk.centredStart(CONTROL_SIZE, OPTIONS_HEIGHT);
        LostTalesUiButton.drawGlyph(LostTalesUiSheet.MORE,
                LostTalesUiSheet.MORE_HOVER, motion, x, y, alpha);
    }

    private static int pieceHeight(boolean selected) {
        return selected ? LostTalesUiSheet.TAB_SELECTED_LEFT.getHeight()
                : PIECE_HEIGHT;
    }

    private boolean beginCarriedMask(Row row, List<Tab> tabs, int rowBottom,
                                     float stripRight) {
        boolean any = false;
        for (int index = 0; index < tabs.size() && !any; index++) {
            any = isCarried(row, tabs.get(index).tab);
        }
        if (!any) {
            return false;
        }
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glColorMask(false, false, false, false);
        GL11.glDepthMask(true);
        GL11.glDepthFunc(GL11.GL_ALWAYS);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        maskQuad(tessellator, row.offsetX + row.left - STRIP_INSET,
                rowTop(rowBottom) - LIFT_PIXELS, stripRight, rowBottom,
                MASK_FAR);
        for (int index = 0; index < tabs.size(); index++) {
            Tab tab = tabs.get(index);
            if (!isCarried(row, tab.tab)) {
                continue;
            }
            boolean inFront = isForward(row, tab.tab);
            float left = row.offsetX + drawnX(row, tab);
            float right = left + drawnWidth(row, tab);
            Tab[] pair = pairOf(tab);
            if (pair != null && tab == pair[0]) {
                inFront = inFront || isForward(row, pair[1].tab);
                right = row.offsetX + drawnX(row, pair[1])
                        + drawnWidth(row, pair[1]);
            } else if (pair != null) {
                continue;
            }
            float top = tabTop(rowBottom, inFront) - raisedBy(tab);
            float bottom = tabTop(rowBottom, inFront) + pieceHeight(inFront);
            maskQuad(tessellator, left + 1.0F, top, right - 1.0F, top + 1.0F,
                    MASK_NEAR);
            maskQuad(tessellator, left, top + 1.0F, right, bottom, MASK_NEAR);
        }
        tessellator.draw();
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColorMask(true, true, true, true);
        resumeCarriedMask();
        return true;
    }

    private static void resumeCarriedMask() {
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
    }

    private void endCarriedMask(Row row, int rowBottom, float stripRight) {
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glColorMask(false, false, false, false);
        GL11.glDepthMask(true);
        GL11.glDepthFunc(GL11.GL_ALWAYS);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        maskQuad(tessellator, row.offsetX + row.left - STRIP_INSET,
                rowTop(rowBottom) - LIFT_PIXELS, stripRight, rowBottom,
                MASK_FAR);
        tessellator.draw();
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColorMask(true, true, true, true);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
    }

    private static void maskQuad(Tessellator tessellator, float left,
                                 float top, float right, float bottom,
                                 double z) {
        if (right <= left || bottom <= top) {
            return;
        }
        tessellator.addVertex(left, bottom, z);
        tessellator.addVertex(right, bottom, z);
        tessellator.addVertex(right, top, z);
        tessellator.addVertex(left, top, z);
    }

    private static void drawTabShape(float left, float right, int top,
                                     float raised, boolean selected,
                                     float lit, float lifted,
                                     int glowRgb, float glow,
                                     int spriteAlpha, int interiorAlpha) {
        LostTalesUiSheet leftPiece;
        LostTalesUiSheet rightPiece;
        LostTalesUiSheet leftLit = null;
        LostTalesUiSheet rightLit = null;
        int surfaceRgb = LostTalesUiInk.blend(
                tabSurfaceRgb(selected, lit), glowRgb, glow);
        float warmed = selected
                ? Math.max(0.0F, Math.min(1.0F, lifted)) : 0.0F;
        int tipRgb;
        if (selected) {
            leftPiece = LostTalesUiSheet.TAB_SELECTED_LEFT;
            rightPiece = LostTalesUiSheet.TAB_SELECTED_RIGHT;
            tipRgb = TIP_LIT_RGB;
        } else {
            leftPiece = LostTalesUiSheet.TAB_LEFT;
            rightPiece = LostTalesUiSheet.TAB_RIGHT;
            leftLit = LostTalesUiSheet.TAB_HOVER_LEFT;
            rightLit = LostTalesUiSheet.TAB_HOVER_RIGHT;
            tipRgb = LostTalesUiInk.blend(TIP_RGB, TIP_LIT_RGB,
                    lit);
        }
        float spanLeft = left + BORDER_WIDTH;
        float spanRight = right - BORDER_WIDTH;
        int height = leftPiece.getHeight();
        // One layer whose shade changes. A hover layer stacked on the resting one would get darker
        // than the selected tab.
        float shapeTop = top - raised;
        LostTalesUiInk.fillRect(left + 1, shapeTop, right - 1,
                shapeTop + 1,
                LostTalesUiInk.argb(surfaceRgb, interiorAlpha));
        LostTalesUiInk.fillRect(left, shapeTop + 1, right,
                top + height,
                LostTalesUiInk.argb(surfaceRgb, interiorAlpha));
        if (spanRight > spanLeft) {
            LostTalesUiInk.fillRect(spanLeft,
                    shapeTop + TIP_ROW, spanRight, shapeTop + TIP_ROW + 1,
                    LostTalesUiInk.argb(tipRgb, spriteAlpha));
        }
        // The alpha test sees texture and vertex alpha multiplied, so the threshold is scaled by
        // each piece's share.
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        try {
            GL11.glAlphaFunc(GL11.GL_GREATER,
                    TAB_INK_THRESHOLD * spriteAlpha / 255.0F);
            float leftX = selected ? left - SELECTED_FOOT : left;
            drawRisenPiece(leftPiece, leftX, top, raised, 0, spriteAlpha);
            drawRisenPiece(rightPiece, spanRight, top, raised, 0,
                    spriteAlpha);
            int over = Math.round(spriteAlpha * lit);
            if (leftLit != null
                    && over >= LostTalesUiInk.MIN_VISIBLE_ALPHA) {
                GL11.glAlphaFunc(GL11.GL_GREATER,
                        TAB_INK_THRESHOLD * over / 255.0F);
                drawRisenPiece(leftLit, left, top, raised, 0, over);
                drawRisenPiece(rightLit, spanRight, top, raised, 0, over);
            }
            int warm = Math.round(spriteAlpha * warmed);
            if (warm >= LostTalesUiInk.MIN_VISIBLE_ALPHA) {
                GL11.glAlphaFunc(GL11.GL_GREATER,
                        TAB_INK_THRESHOLD * warm / 255.0F);
                drawRisenPiece(LostTalesUiSheet.TAB_LIFTED_LEFT, leftX, top,
                        raised, 1, warm);
                drawRisenPiece(LostTalesUiSheet.TAB_LIFTED_RIGHT, spanRight,
                        top, raised, 1, warm);
            }
        } finally {
            // Vanilla's GUI alpha threshold.
            GL11.glAlphaFunc(GL11.GL_GREATER, 0.1F);
        }
    }

    static final int DENT_HEIGHT =
            LostTalesUiSheet.TAB_SELECTED_LEFT.getHeight();
    static final int DENT_BODY_HEIGHT = DENT_HEIGHT - TIP_ROW - 1;
    static final int DENT_BORDER = BORDER_WIDTH;

    static void drawDentShape(float left, float right, int top,
                              int spriteAlpha, int interiorAlpha) {
        int surface = LostTalesUiInk.argb(tabSurfaceRgb(true, 0.0F),
                interiorAlpha);
        int bottom = top + DENT_HEIGHT;
        LostTalesUiInk.fillRect(left, top, right, bottom - 1, surface);
        LostTalesUiInk.fillRect(left + 1, bottom - 1, right - 1, bottom,
                surface);
        float spanLeft = left + BORDER_WIDTH;
        float spanRight = right - BORDER_WIDTH;
        if (spanRight > spanLeft) {
            LostTalesUiInk.fillRect(spanLeft, bottom - 1 - TIP_ROW, spanRight,
                    bottom - TIP_ROW, LostTalesUiInk.argb(TIP_LIT_RGB,
                            spriteAlpha));
        }
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        try {
            GL11.glAlphaFunc(GL11.GL_GREATER,
                    TAB_INK_THRESHOLD * spriteAlpha / 255.0F);
            LostTalesUiSheet.drawFlipped(LostTalesUiSheet.TAB_SELECTED_LEFT,
                    left - SELECTED_FOOT, top, spriteAlpha);
            LostTalesUiSheet.drawFlipped(LostTalesUiSheet.TAB_SELECTED_RIGHT,
                    spanRight, top, spriteAlpha);
        } finally {
            GL11.glAlphaFunc(GL11.GL_GREATER, 0.1F);
        }
    }

    private static void drawRisenPiece(LostTalesUiSheet piece, float x,
                                       int top, float raised, int extraRows,
                                       int alpha) {
        int u = piece.getTextureU();
        int v = piece.getTextureV();
        int width = piece.getWidth();
        LostTalesUiSheet.draw(u, v, width, LIFT_SEAM_ROW, x, top - raised,
                alpha);
        if (raised > 0.0F) {
            LostTalesUiSheet.drawStretched(u, v + LIFT_SEAM_ROW, width, 1, x,
                    top + LIFT_SEAM_ROW - raised, width, raised, alpha);
        }
        int below = LIFT_SEAM_ROW + extraRows;
        LostTalesUiSheet.draw(u, v + below, width, piece.getHeight() - below,
                x, top + LIFT_SEAM_ROW, alpha);
    }

    private static void drawAccent(float left, float right, int y, int rgb,
                                   int alpha) {
        if (right <= left || alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        float centre = (left + right) / 2.0F;
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        OpenGlHelper.glBlendFunc(770, 771, 1, 0);
        GL11.glShadeModel(GL11.GL_SMOOTH);
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.setColorRGBA_I(rgb, alpha);
        tessellator.addVertex(centre, y + 1, 0.0D);
        tessellator.addVertex(centre, y, 0.0D);
        tessellator.setColorRGBA_I(rgb, 0);
        tessellator.addVertex(left, y, 0.0D);
        tessellator.addVertex(left, y + 1, 0.0D);
        tessellator.setColorRGBA_I(rgb, 0);
        tessellator.addVertex(right, y + 1, 0.0D);
        tessellator.addVertex(right, y, 0.0D);
        tessellator.setColorRGBA_I(rgb, alpha);
        tessellator.addVertex(centre, y, 0.0D);
        tessellator.addVertex(centre, y + 1, 0.0D);
        tessellator.draw();
        GL11.glShadeModel(GL11.GL_FLAT);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private static float drawnX(Row row, Tab tab) {
        return row.left + tab.drawnLeftOffset;
    }

    private static float drawnWidth(Row row, Tab tab) {
        return tab.drawnWidthSnapped;
    }

    public static double displayStep() {
        return 1.0D / LostTalesDisplayPixels.scaleFactor();
    }

    public static double snapped(double value, double step) {
        return Math.round(value / step) * step;
    }

    static double snappedLeft(double value, double step) {
        return LostTalesDisplayPixels.floor(value, 1.0D / step);
    }

    private void advanceRow(List<Tab> tabs, Row row) {
        long now = System.nanoTime();
        double elapsed = this.lastFrameNanos == 0L ? 0.0D
                : (now - this.lastFrameNanos) / 1.0E9D;
        this.lastFrameNanos = now;
        this.frameElapsed = elapsed;
        this.frameNanos = now;
        measureRun(tabs, row);
        List<WindowPage> carried = carriedTabs(tabs, row);
        boolean immediate = !Motions.enabled() || row.resizing
                || row.gliding;
        double step = displayStep();
        boolean landed = false;
        for (int index = 0; index < tabs.size(); index++) {
            Tab tab = tabs.get(index);
            boolean held = carried.contains(tab.tab);
            if (!held && this.carriedLastFrame.contains(tab.tab)) {
                tab.glow = 1.0F;
                tab.setOut();
                if (!landed || tab.tab.equals(row.selected)) {
                    this.toolGlowRgb =
                            tab.tab.tone();
                }
                landed = true;
            }
            place(tab, row, held, immediate, now, step);
            advanceBeats(tab, held, elapsed);
        }
        if (landed) {
            this.toolGlow = 1.0F;
        }
        this.toolGlow = faded(this.toolGlow, elapsed);
        this.carriedLastFrame = carried;
        for (int index = this.leavingTabs.size() - 1; index >= 0; index--) {
            Tab tab = this.leavingTabs.get(index);
            place(tab, row, false, immediate, now, step);
            advanceBeats(tab, false, elapsed);
            if (tab.leg.isSettled()) {
                this.leavingTabs.remove(index);
            }
        }
        if (immediate) {
            this.sharedLeg.settle(true);
        }
        this.sharedDrawn = this.sharedFrom + (this.sharedTo - this.sharedFrom)
                * this.sharedLeg.advance(now, true);
        advanceButtons(now);
        this.drawnTabsRight = drawnTabsRight(tabs, row);
        placeLeftRun();
    }

    private void place(Tab tab, Row row, boolean carried, boolean immediate,
                       long now, double step) {
        if (carried) {
            tab.leftExact = drawnRunLeft(row) + tab.runOffset - row.left;
            tab.widthExact = tab.exactWidth;
            snapEdges(tab, step);
            return;
        }
        if (immediate) {
            tab.leg.settle(true);
        }
        glide(tab, tab.leg.advance(now, true), step);
        if (tab.leg.isSettled()) {
            tab.joining = false;
        }
    }

    static void glide(Tab tab, float share, double step) {
        tab.leftExact = tab.fromLeft + (tab.toLeft - tab.fromLeft) * share;
        tab.widthExact = tab.fromWidth
                + (tab.exactWidth - tab.fromWidth) * share;
        snapEdges(tab, step);
    }

    private static void snapEdges(Tab tab, double step) {
        double leftEdge = snapped(tab.leftExact, step);
        double rightEdge = snapped(tab.leftExact + tab.widthExact, step);
        tab.drawnLeftOffset = (float)leftEdge;
        tab.drawnWidthSnapped = (float)Math.max(0.0D, rightEdge - leftEdge);
    }

    private static void advanceBeats(Tab tab, boolean carried,
                                     double elapsed) {
        long liftNanos = Motions.travelNanos(MotionIds.WINDOW_TAB_LIFT);
        float rise = liftNanos <= 0L ? 1.0F
                : (float)(elapsed * 1.0E9D / liftNanos);
        tab.lift = carried ? Math.min(1.0F, tab.lift + rise)
                : Math.max(0.0F, tab.lift - rise);
        tab.glow = faded(tab.glow, elapsed);
    }

    private static float faded(float glow, double elapsed) {
        long glowNanos = Motions.nanos(MotionIds.WINDOW_TAB_GLOW);
        return glowNanos <= 0L ? 0.0F : Math.max(0.0F,
                glow - (float)(elapsed * 1.0E9D / glowNanos));
    }

    private void advanceButtons(long now) {
        this.draftShown.advance(now, draftStands(this.sharedDrawn));
        this.optionsShown.advance(now, optionsStands(this.sharedDrawn));
        this.closeShown.advance(now, closeStands(this.sharedDrawn));
    }

    static float roomPhase(float fade) {
        return Math.max(0.0F, Math.min(1.0F, fade * 2.0F));
    }

    static float inkPhase(float fade) {
        return Math.max(0.0F, Math.min(1.0F, fade * 2.0F - 1.0F));
    }

    static boolean draftStands(double width) {
        return width >= DEFAULT_TAB_WIDTH * DRAFT_SHARE - 1.0E-6D;
    }

    static boolean optionsStands(double width) {
        return width >= DEFAULT_TAB_WIDTH * OPTIONS_SHARE - 1.0E-6D;
    }

    static boolean closeStands(double width) {
        return width >= DEFAULT_TAB_WIDTH * CLOSE_SHARE - 1.0E-6D;
    }

    static boolean isForward(Row row, WindowPage tab) {
        return tab.equals(row.selected) || tab.equals(row.splitPartner);
    }

    private float closeShare(Row row, boolean selected) {
        if (!row.closable) {
            return 0.0F;
        }
        return selected ? 1.0F : this.closeShown.clamped();
    }

    private static double drawnDraftWidth(Tab tab, float draftShare) {
        return tab.draft ? (COUNTER_GAP + DRAFT_WIDTH) * draftShare : 0.0D;
    }

    private static List<WindowPage> carriedTabs(List<Tab> tabs, Row row) {
        List<WindowPage> carried = null;
        for (int index = 0; index < tabs.size(); index++) {
            if (isCarried(row, tabs.get(index).tab)) {
                if (carried == null) {
                    carried = new ArrayList<WindowPage>(2);
                }
                carried.add(tabs.get(index).tab);
            }
        }
        return carried == null ? Collections.<WindowPage>emptyList() : carried;
    }

    private List<Tab> withLeaving(List<Tab> tabs) {
        if (this.leavingTabs.isEmpty()) {
            return tabs;
        }
        List<Tab> all = new ArrayList<Tab>(this.leavingTabs.size()
                + tabs.size());
        all.addAll(this.leavingTabs);
        all.addAll(tabs);
        return all;
    }

    private static boolean pointerOnRow(Row row, double mouseX,
                                        double mouseY) {
        if (Double.isNaN(mouseX) || Double.isNaN(mouseY)
                || !inRowBand(row, mouseY)) {
            return false;
        }
        double localX = mouseX - row.offsetX - row.fractionX;
        return localX >= row.left - STRIP_INSET && localX < row.right;
    }

    public void holdWidthsForClose() {
        if (!this.cachedTabs.isEmpty()) {
            this.heldWidth = this.sharedTo;
        }
    }

    private float drawnTabsRight(List<Tab> tabs, Row row) {
        float right = row.left + LEAD_RUN;
        boolean pushing = isPushingControls(tabs, row);
        for (int index = 0; index < tabs.size(); index++) {
            Tab tab = tabs.get(index);
            if (isCarried(row, tab.tab)) {
                float slotRight = (float)(row.left + tab.toLeft
                        + tab.exactWidth);
                right = Math.max(right, pushing ? Math.max(slotRight,
                        drawnX(row, tab) + drawnWidth(row, tab)) : slotRight);
                continue;
            }
            right = Math.max(right,
                    drawnX(row, tab) + drawnWidth(row, tab));
        }
        for (int index = 0; index < this.leavingTabs.size(); index++) {
            Tab tab = this.leavingTabs.get(index);
            right = Math.max(right, row.left + tab.drawnLeftOffset
                    + tab.drawnWidthSnapped);
        }
        return right;
    }

    private boolean isPushingControls(List<Tab> tabs, Row row) {
        return !tabs.isEmpty()
                && isCarried(row, tabs.get(tabs.size() - 1).tab);
    }

    private static boolean isCarried(Row row, WindowPage tab) {
        return tab != null && row.draggedLeft != Integer.MIN_VALUE
                && (tab.equals(row.dragging)
                        || row.draggedGroup.contains(tab));
    }

    private void placeLeftRun() {
        float edge = this.drawnTabsRight;
        int whole = (int)Math.floor(edge);
        this.newPageRunFraction = edge - whole;
        this.tabDividerX = whole + EDGE_GAP;
        this.newPageX = this.tabDividerX + DIVIDER_WIDTH + EDGE_GAP;
    }

    private int draggedRunLeft(Row row) {
        int wanted = row.draggedLeft - this.draggedPressedOffset;
        return Math.max(row.left + LEAD_RUN,
                Math.min(carryLimit(row) - this.draggedRunWidth, wanted));
    }

    private int carryLimit(Row row) {
        return this.tabsLimit;
    }

    private void measureRun(List<Tab> tabs, Row row) {
        int offset = 0;
        this.draggedPressedOffset = 0;
        for (int index = 0; index < tabs.size(); index++) {
            Tab tab = tabs.get(index);
            if (!isCarried(row, tab.tab)) {
                continue;
            }
            tab.runOffset = offset;
            if (tab.tab.equals(row.dragging)) {
                this.draggedPressedOffset = offset;
            }
            offset += tab.width + TAB_GAP;
        }
        this.draggedRunWidth = offset == 0 ? 0 : offset - TAB_GAP;
    }

    int runWidth(FontRenderer font, Row row, List<WindowPage> group) {
        int width = -TAB_GAP;
        for (Tab tab : layout(font, row)) {
            if (group.contains(tab.tab)) {
                width += tab.width + TAB_GAP;
            }
        }
        return Math.max(0, width);
    }

    private double drawnRunLeft(Row row) {
        double pointer = Double.isNaN(row.draggedLeftExact)
                ? row.draggedLeft : row.draggedLeftExact;
        return Math.max(row.left + LEAD_RUN, Math.min(
                carryLimit(row) - this.draggedRunWidth,
                pointer - this.draggedPressedOffset));
    }

    // Measured without the dragged tabs, so the slots don't move while they pass. Otherwise the row
    // would shake.
    int slideIndexAt(FontRenderer font, Row row, List<WindowPage> group) {
        List<Tab> tabs = layout(font, row);
        measureRun(tabs, row);
        boolean holdsDragged = false;
        int others = 0;
        for (int index = 0; index < tabs.size(); index++) {
            if (tabs.get(index).tab.equals(row.dragging)) {
                holdsDragged = true;
            }
            if (!group.contains(tabs.get(index).tab)) {
                others++;
            }
        }
        if (!holdsDragged) {
            return -1;
        }
        if (row.dragging == null || !row.dragging.equals(this.reorderOwner)) {
            this.reorderOwner = row.dragging;
            this.reorderLatch.clear();
        }
        int[] restLeft = new int[others];
        int[] widths = new int[others];
        int[] held = new int[others];
        int cursor = row.left + LEAD_RUN;
        int at = 0;
        int runAt = -1;
        for (int index = 0; index < tabs.size(); index++) {
            Tab tab = tabs.get(index);
            if (group.contains(tab.tab)) {
                if (runAt < 0) {
                    runAt = at;
                }
                continue;
            }
            int width = tab.width;
            held[at] = 1;
            if (index + 1 < tabs.size()
                    && !group.contains(tabs.get(index + 1).tab)
                    && isPair(row.splitPairs, tab.tab,
                            tabs.get(index + 1).tab)) {
                width += TAB_GAP + tabs.get(index + 1).width;
                held[at] = 2;
                index++;
            }
            restLeft[at] = cursor;
            widths[at] = width;
            cursor += width + TAB_GAP;
            at++;
        }
        restLeft = java.util.Arrays.copyOf(restLeft, at);
        widths = java.util.Arrays.copyOf(widths, at);
        int leading = 0;
        for (int index = 0; index < tabs.get(0).rowIndex
                && index < row.tabs.size(); index++) {
            if (!group.contains(row.tabs.get(index))) {
                leading++;
            }
        }
        int place = reorderSlot(draggedRunLeft(row), runAt < 0 ? at : runAt,
                restLeft, widths, TAB_GAP, this.reorderLatch);
        int before = 0;
        for (int index = 0; index < place; index++) {
            before += held[index];
        }
        return leading + before;
    }

    public static final class ReorderLatch {
        int boundary = -1;
        boolean rightward;
        int crossedAt;

        void clear() {
            this.boundary = -1;
        }
    }

    public static int reorderSlot(int left, int current, int[] restLeft,
                           int[] width, int gap, ReorderLatch latch) {
        int best = 0;
        for (int index = 0; index < width.length; index++) {
            int slot = index + 1;
            int third = width[index] / SWAP_SHARE;
            int enter = restLeft[index] + third + SWAP_GUARD;
            int keep = restLeft[index] + width[index] + gap - third
                    - SWAP_GUARD;
            int threshold;
            if (latch.boundary == index) {
                if (latch.rightward) {
                    if (left >= keep + SWAP_UNDO) {
                        latch.clear();
                        threshold = keep;
                    } else {
                        threshold = Math.min(keep,
                                latch.crossedAt - SWAP_UNDO);
                    }
                } else {
                    if (left <= enter - SWAP_UNDO) {
                        latch.clear();
                        threshold = enter;
                    } else {
                        threshold = Math.max(enter,
                                latch.crossedAt + SWAP_UNDO);
                    }
                }
            } else {
                threshold = slot > current ? enter : keep;
            }
            if (left >= threshold) {
                best = slot;
            }
        }
        if (best != current) {
            latch.boundary = best > current ? best - 1 : best;
            latch.rightward = best > current;
            latch.crossedAt = left;
        }
        return best;
    }

    private void drawTabControl(LostTalesUiSheet resting,
                                LostTalesUiSheet hovered,
                                LostTalesUiButtonMotion motion, float x,
                                int y, int alpha) {
        LostTalesUiButton.drawGlyph(resting, hovered, motion,
                x + (CONTROL_SIZE - resting.getWidth()) / 2,
                y + (CONTROL_SIZE - resting.getHeight()) / 2, alpha);
    }

    static int centredInStrip(int rowBottom, int height) {
        return rowTop(rowBottom) + (ROW_HEIGHT - 1 - height) / 2;
    }

    static int tabTop(int rowBottom, boolean selected) {
        return rowBottom - HEIGHT - (selected ? LIFT : 0);
    }

    static LostTalesUiHitBox viewsBox(int rowLeft, int rowBottom) {
        return new LostTalesUiHitBox(rowLeft + VIEWS_LEFT,
                centredInStrip(rowBottom, LEAD_SIZE), LEAD_SIZE, LEAD_SIZE);
    }

    static LostTalesUiHitBox searchBox(int rowLeft, int rowBottom) {
        return new LostTalesUiHitBox(rowLeft + SEARCH_LEFT,
                centredInStrip(rowBottom, LEAD_SIZE), LEAD_SIZE,
                LEAD_SIZE);
    }

    static LostTalesUiHitBox endControlInk(int x, int width, int height,
                                    int rowBottom) {
        return new LostTalesUiHitBox(x, centredInStrip(rowBottom, height), width,
                height);
    }

    static LostTalesUiHitBox endControlBox(int x, int width, int height,
                                    int rowBottom) {
        return endControlInk(x, width, height, rowBottom)
                .grown(END_CONTROL_SLACK);
    }

    private static int lockTop(int rowBottom) {
        return centredInStrip(rowBottom, LockAnimation.SHUT_HEIGHT)
                - (LockAnimation.HEIGHT - LockAnimation.SHUT_HEIGHT);
    }

    static LostTalesUiHitBox lockBox(int x, int rowBottom) {
        return new LostTalesUiHitBox(x, lockTop(rowBottom), LOCK_WIDTH,
                LockAnimation.HEIGHT).grown(END_CONTROL_SLACK);
    }

    static LostTalesUiHitBox tabControlBox(double x, int tabTop) {
        return new LostTalesUiHitBox(x,
                centredInInterior(tabTop + INTERIOR_TOP, CONTROL_SIZE),
                CONTROL_SIZE, CONTROL_SIZE);
    }

    static LostTalesUiHitBox gripGlyphBox(int rowRight, int rowBottom) {
        return new LostTalesUiHitBox(rowRight - GRIP_INSET - GRIP_WIDTH,
                centredInStrip(rowBottom, LostTalesUiSheet.GRIP.getHeight()),
                GRIP_WIDTH, LostTalesUiSheet.GRIP.getHeight());
    }

    private void drawLock(int x, int rowBottom, boolean locked,
                          boolean hovered, LostTalesUiButtonMotion motion) {
        // The resting shape is centred, not the swing box, otherwise the resting lock would sit a
        // row too low.
        LostTalesUiButton.beginPose(motion, x, lockTop(rowBottom),
                LOCK_WIDTH, LockAnimation.HEIGHT);
        try {
            this.lockAnimation.draw(x, lockTop(rowBottom), locked, hovered,
                    scaled(0xFF));
        } finally {
            LostTalesUiButton.endPose();
        }
    }

    private void drawEndControl(LostTalesUiSheet resting, LostTalesUiSheet hovered,
                                LostTalesUiButtonMotion motion, int x,
                                int rowBottom, boolean held) {
        LostTalesUiHitBox ink = endControlInk(x, resting.getWidth(),
                resting.getHeight(), rowBottom);
        LostTalesUiButton.drawGlyph(resting, hovered, motion,
                (float)ink.left, (float)ink.top,
                heldAlpha(scaled(0xFF), held));
    }

    private static int heldAlpha(int alpha, boolean held) {
        return held ? Math.round(alpha * WindowStyle.UNAVAILABLE_OPACITY)
                : alpha;
    }

    private void drawFullscreenControl(float share, boolean locked,
                                       LostTalesUiButtonMotion motion,
                                       int x, int rowBottom) {
        float y = (float)endControlInk(x, FULLSCREEN_WIDTH,
                LostTalesUiSheet.FULLSCREEN.getHeight(), rowBottom).top;
        if (locked) {
            LostTalesUiSheet glyph = share >= 0.5F
                    ? LostTalesUiSheet.FULLSCREEN_EXIT
                    : LostTalesUiSheet.FULLSCREEN;
            LostTalesUiSheet.drawPairWithShadow(glyph, glyph, 0.0F, x,
                    Math.round(y), heldAlpha(scaled(0xFF), true));
            return;
        }
        LostTalesUiButton.drawCrossingGlyphs(LostTalesUiSheet.FULLSCREEN,
                LostTalesUiSheet.FULLSCREEN_HOVER,
                LostTalesUiSheet.FULLSCREEN_EXIT,
                LostTalesUiSheet.FULLSCREEN_EXIT_HOVER, motion, share, x, y,
                scaled(0xFF));
    }

    private static boolean onControl(Hit hovered, Tab tab, HitKind kind) {
        return hovered != null && hovered.kind == kind
                && hovered.tab != null && hovered.tab.equals(tab.tab);
    }

    private LostTalesUiButtonMotion step(LostTalesUiButtonMotion motion, Hit hovered,
                                  HitKind kind) {
        return step(motion, hovered, kind, false);
    }

    private LostTalesUiButtonMotion step(LostTalesUiButtonMotion motion, Hit hovered,
                                  HitKind kind, boolean litByState) {
        boolean on = hovered != null && hovered.kind == kind;
        motion.advance(this.frameNanos, on || litByState, on,
                on && Mouse.isButtonDown(0));
        return motion;
    }

    private LostTalesUiButtonMotion step(LostTalesUiButtonMotion motion,
                                         Hit hovered, Tab tab, HitKind kind) {
        motion.advance(this.frameNanos, onControl(hovered, tab, kind));
        return motion;
    }

    private void drawDivider(int x, int rowBottom) {
        WindowStyle.drawDivider(x,
                centredInStrip(rowBottom, DIVIDER_HEIGHT), DIVIDER_HEIGHT,
                scaled(WindowStyle.DIVIDER_ALPHA));
    }

    private void drawViews(int left, int top) {
        float lit = this.viewsMotion.lit();
        LostTalesUiFramedButton.drawSurface(left, top, LEAD_SIZE, LEAD_SIZE,
                lit, scaled(TAB_SURFACE_ALPHA));
        LostTalesUiSheet glyph = ViewsWindow.ICON;
        float x = left + LostTalesUiInk.centredStart(LEAD_SIZE,
                glyph.getWidth());
        float y = top + LostTalesUiInk.centredStart(LEAD_SIZE,
                glyph.getHeight());
        LostTalesUiButton.beginPose(this.viewsMotion, x, y,
                glyph.getWidth(), glyph.getHeight());
        try {
            LostTalesUiInk.beginContent();
            LostTalesUiSheet.drawPairWithShadow(glyph, ViewsWindow.ICON_LIT,
                    lit, x, y, scaled(0xFF));
        } finally {
            LostTalesUiButton.endPose();
        }
        LostTalesUiFramedButton.drawInk(left, top, LEAD_SIZE, LEAD_SIZE,
                lit, scaled(0xFF));
    }

    private void drawSearch(int left, int top, boolean open,
                            boolean hovered) {
        float lit = this.searchMotion.lit();
        LostTalesUiFramedButton.drawSurface(left, top, LEAD_SIZE, LEAD_SIZE,
                lit, scaled(TAB_SURFACE_ALPHA));
        this.searchChevron.advance(open, hovered || open);
        LostTalesUiButton.beginPose(this.searchMotion, left, top, LEAD_SIZE,
                LEAD_SIZE);
        try {
            this.searchChevron.draw(left, top, LEAD_SIZE, LEAD_SIZE,
                    scaled(0xFF));
        } finally {
            LostTalesUiButton.endPose();
        }
        LostTalesUiFramedButton.drawInk(left, top, LEAD_SIZE, LEAD_SIZE,
                lit, scaled(0xFF));
    }

    private void drawGrip(int left, int right, int rowBottom, float fade,
                          boolean held) {
        if (right - left < MIN_GRIP_WIDTH) {
            return;
        }
        LostTalesUiHitBox glyph = gripGlyphBox(right, rowBottom);
        LostTalesUiSheet.drawPairWithShadow(LostTalesUiSheet.GRIP,
                LostTalesUiSheet.GRIP_HOVER, held ? 0.0F : fade,
                (int)glyph.left, (int)glyph.top,
                heldAlpha(scaled(0xFF), held));
    }

    List<Tab> layout(FontRenderer font, Row row) {
        if (font == null || row == null || row.tabs == null
                || row.tabs.isEmpty()) {
            this.cachedTabs = Collections.emptyList();
            this.lockX = -1;
            this.newPageX = -1;
            this.windowMenuX = -1;
            this.windowFullscreenX = -1;
            this.windowCloseX = -1;
            this.tabDividerX = -1;
            this.firstDividerX = -1;
            this.secondDividerX = -1;
            this.tabsRight = row == null ? 0 : row.left + LEAD_RUN;
            this.controlsRight = this.tabsRight;
            return this.cachedTabs;
        }
        boolean showClose = row.closable;
        if (isLayoutCurrent(font, row, showClose)) {
            return this.cachedTabs;
        }
        List<WindowPage> channels = row.tabs;
        int count = channels.size();
        TabMark newPageMark = row.closedMark;
        int newPageRun = newPageRunWidth();
        int windowRun = WINDOW_CONTROLS_WIDTH;
        int endControls = newPageRun + END_CONTROL_GAP + windowRun
                + MIN_GRIP_WIDTH;
        double edge = row.rightExact > 0.0D ? row.rightExact : row.right;
        this.endEdge = (int)Math.floor(edge);
        this.endFraction = (float)snapped(edge - this.endEdge, displayStep());
        int limit = this.endEdge - endControls;
        this.tabsLimit = limit;
        double rowRoom = edge - endControls - row.left - LEAD_RUN;
        int[] labelWidths = new int[count];
        for (int index = 0; index < count; index++) {
            labelWidths[index] = font.getStringWidth(
                    this.cachedLabels.get(channels.get(index)));
        }
        List<int[]> places = places(channels, row.splitPairs);
        int selectedPlace = 0;
        for (int at = 0; at < places.size(); at++) {
            int[] place = places.get(at);
            for (int index = place[0]; index <= place[1]; index++) {
                if (channels.get(index).equals(row.selected)) {
                    selectedPlace = at;
                }
            }
        }
        int first = 0;
        int last = places.size() - 1;
        double width = uniformTabWidth(rowRoom, last - first + 1);
        while (width < narrowestPlaceWidth(channels, places, first, last)
                && first < last) {
            if (last > selectedPlace) {
                last--;
            } else if (first < selectedPlace) {
                first++;
            } else {
                break;
            }
            width = uniformTabWidth(rowRoom, last - first + 1);
        }
        if (!Double.isNaN(this.heldWidth)) {
            if (!this.cachedChannels.containsAll(channels)) {
                this.heldWidth = Double.NaN;
            } else {
                width = Math.min(width, this.heldWidth);
            }
        }
        boolean firstSight = this.cachedChannels.isEmpty();
        List<Tab> tabs = new ArrayList<Tab>(count);
        Tab previous = null;
        double cursor = row.left + LEAD_RUN;
        for (int at = first; at <= last; at++) {
            int[] place = places.get(at);
            if (place[0] == place[1]) {
                previous = layTab(row, channels.get(place[0]), place[0],
                        labelWidths[place[0]], cursor, width, width,
                        showClose, firstSight, previous, tabs);
            } else {
                double half = splitHalf(width);
                previous = layTab(row, channels.get(place[0]), place[0],
                        labelWidths[place[0]], cursor, half, width,
                        showClose, firstSight, previous, tabs);
                previous = layTab(row, channels.get(place[1]), place[1],
                        labelWidths[place[1]], cursor + half + TAB_GAP,
                        width - half - TAB_GAP, width, showClose,
                        firstSight, previous, tabs);
            }
            cursor += width + TAB_GAP;
        }
        for (int at = 0; at < this.cachedTabs.size(); at++) {
            Tab was = this.cachedTabs.get(at);
            if (find(tabs, was.tab) != null
                    || WindowLayout.windowOf(was.tab) != null
                    || replacedIn(tabs, was.tab)) {
                continue;
            }
            Tab before = null;
            for (int back = at - 1; back >= 0 && before == null; back--) {
                before = find(tabs, this.cachedTabs.get(back).tab);
            }
            was.toLeft = before == null ? LEAD_RUN
                    : before.toLeft + before.exactWidth + TAB_GAP;
            was.exactWidth = -TAB_GAP;
            was.leavingWidth = Math.max(0.0D, was.widthExact);
            was.setOut();
            this.leavingTabs.add(was);
        }
        if (firstSight) {
            this.sharedFrom = width;
            this.sharedTo = width;
            this.sharedDrawn = width;
            this.sharedLeg.settle(true);
            this.drawnTabsRight = drawnTabsRight(tabs, row);
        } else if (Math.abs(width - this.sharedTo) > 1.0E-6D) {
            this.sharedFrom = this.sharedDrawn;
            this.sharedTo = width;
            this.sharedLeg.settle(false);
        }
        this.tabsRight = tabs.isEmpty()
                ? row.left + LEAD_RUN : (int)Math.round(cursor - TAB_GAP);
        this.newPageMark = newPageMark;
        this.newPageWidth = PLUS_WIDTH
                + (newPageMark.isNone() ? 0 : COUNTER_GAP + newPageMark.width());
        placeLeftRun();
        int leftX = this.tabsRight + END_CONTROL_GAP + newPageRun;
        int controlX = Math.max(leftX - 1,
                this.endEdge - MIN_GRIP_WIDTH - windowRun);
        this.lockX = controlX;
        controlX += LOCK_WIDTH + EDGE_GAP;
        this.firstDividerX = controlX;
        controlX += DIVIDER_WIDTH + EDGE_GAP;
        this.windowMenuX = controlX;
        controlX += MORE_WIDTH + END_CONTROL_GAP;
        this.windowFullscreenX = controlX;
        controlX += FULLSCREEN_WIDTH + END_CONTROL_GAP;
        this.windowCloseX = controlX;
        controlX += CLOSE_WIDTH + EDGE_GAP;
        this.secondDividerX = controlX;
        controlX += DIVIDER_WIDTH + EDGE_GAP;
        this.controlsRight = controlX;
        this.cachedTabs = Collections.unmodifiableList(tabs);
        this.cachedChannels = new ArrayList<WindowPage>(channels);
        this.cachedSelected = row.selected;
        this.cachedPartner = row.splitPartner;
        this.cachedPairs = row.splitPairs;
        this.cachedFont = font;
        this.cachedLeft = row.left;
        this.cachedRight = row.right;
        this.cachedRightExact = row.rightExact;
        this.cachedShowClose = showClose;
        return this.cachedTabs;
    }

    private Tab layTab(Row row, WindowPage channel, int index,
                       int labelWidth, double left, double tabWidth,
                       double placeWidth, boolean showClose,
                       boolean firstSight, Tab previous, List<Tab> tabs) {
        int x = (int)Math.round(left);
        boolean selected = channel.equals(row.selected);
        String label = this.cachedLabels.get(channel);
        boolean icon = channel.hasIcon();
        int wholeWidth = (int)Math.round(left + tabWidth) - x;
        boolean draft = isTrue(this.cachedDraft.get(channel));
        float closeShare = !showClose ? 0.0F
                : selected || channel.equals(row.splitPartner)
                        || closeStands(placeWidth) ? 1.0F : 0.0F;
        float optionsShare = !row.bare && optionsStands(placeWidth)
                ? 1.0F : 0.0F;
        boolean draftShown = draft && draftStands(placeWidth);
        TabRoom settled = roomFor(wholeWidth, iconWidth(channel), labelWidth,
                draftShown ? COUNTER_GAP + DRAFT_WIDTH : 0, closeShare,
                optionsShare);
        int closeX = closeShare > 0.0F
                ? x + (int)Math.floor(settled.closeLeft) : -1;
        int optionsX = optionsShare > 0.0F
                ? x + (int)Math.floor(settled.optionsLeft) : -1;
        int draftX = draftShown ? draftLeft(x, icon,
                (int)Math.floor(settled.labelRoom)) : -1;
        Tab built = new Tab(channel, index, icon, label, labelWidth,
                draft, x, wholeWidth, closeX, optionsX, draftX,
                isTrue(this.cachedMuted.get(channel)));
        built.toLeft = left - row.left;
        built.exactWidth = tabWidth;
        Tab was = find(this.cachedTabs, channel);
        boolean turned = false;
        if (was == null) {
            was = find(this.cachedTabs, WindowLayout.replacedBy(channel));
            turned = was != null;
        }
        if (was == null) {
            was = find(this.leavingTabs, channel);
            this.leavingTabs.remove(was);
        }
        if (was != null) {
            built.carryOn(was);
            if (turned) {
                built.nameSlide.reset();
            }
            if (Math.abs(was.toLeft - built.toLeft) > 1.0E-6D
                    || Math.abs(was.exactWidth - built.exactWidth)
                            > 1.0E-6D) {
                built.setOut();
            }
        } else if (firstSight) {
            built.standAt(built.toLeft, tabWidth, displayStep());
            built.leg.settle(true);
        } else {
            double start = previous == null ? LEAD_RUN
                    : previous.leftExact + previous.widthExact + TAB_GAP;
            built.standAt(start, -TAB_GAP, displayStep());
            built.joining = true;
            built.leg.settle(false);
        }
        tabs.add(built);
        return built;
    }

    static List<int[]> places(List<WindowPage> tabs,
                              Map<WindowPage, WindowPage> pairs) {
        List<int[]> places = new ArrayList<int[]>(tabs.size());
        for (int index = 0; index < tabs.size(); index++) {
            if (index + 1 < tabs.size()
                    && isPair(pairs, tabs.get(index), tabs.get(index + 1))) {
                places.add(new int[] {index, index + 1});
                index++;
            } else {
                places.add(new int[] {index, index});
            }
        }
        return places;
    }

    static boolean isPair(Map<WindowPage, WindowPage> pairs, WindowPage first,
                          WindowPage second) {
        return second != null && second.equals(pairs.get(first));
    }

    static double splitHalf(double width) {
        return Math.max(0.0D, (width - TAB_GAP) / 2.0D);
    }

    static double uniformTabWidth(double rowRoom, int shown) {
        if (shown <= 0) {
            return 0.0D;
        }
        return Math.max(0.0D, Math.min(DEFAULT_TAB_WIDTH,
                (rowRoom - TAB_GAP * (shown - 1)) / shown));
    }

    private static int narrowestPlaceWidth(List<WindowPage> channels,
                                           List<int[]> places, int first,
                                           int last) {
        int narrowest = 0;
        for (int at = first; at <= last; at++) {
            int[] place = places.get(at);
            int least = -TAB_GAP;
            for (int index = place[0]; index <= place[1]; index++) {
                least += minimumTabWidth(channels.get(index)) + TAB_GAP;
            }
            narrowest = Math.max(narrowest, least);
        }
        return narrowest;
    }

    static final class TabRoom {
        final double closeLeft;
        final double optionsLeft;
        final double contentRight;
        final double labelRoom;

        TabRoom(double closeLeft, double optionsLeft, double contentRight,
                double labelRoom) {
            this.closeLeft = closeLeft;
            this.optionsLeft = optionsLeft;
            this.contentRight = contentRight;
            this.labelRoom = labelRoom;
        }
    }

    static TabRoom roomFor(double width, int iconWidth, int labelWidth,
                           double draftWidth, float closeShare,
                           float optionsShare) {
        double close = CONTROL_GAP + CONTROL_SIZE;
        double closeLeft = width - PADDING_X - CONTROL_SIZE;
        double optionsLeft = width - PADDING_X - OPTIONS_WIDTH
                - (OPTIONS_GAP + CONTROL_SIZE) * closeShare;
        double options = CONTROL_GAP + OPTIONS_WIDTH
                + (OPTIONS_GAP - CONTROL_GAP) * closeShare;
        double contentRight = width - PADDING_X - close * closeShare
                - options * optionsShare;
        double labelRoom = Math.max(0.0D, Math.min(labelWidth,
                contentRight - PADDING_X - iconWidth - draftWidth));
        return new TabRoom(closeLeft, optionsLeft, contentRight, labelRoom);
    }

    static LostTalesUiHitBox optionsBox(int optionsX, int tabTop) {
        return new LostTalesUiHitBox(optionsX,
                centredInInterior(tabTop + INTERIOR_TOP, CONTROL_SIZE),
                OPTIONS_WIDTH, CONTROL_SIZE);
    }

    static int draftLeft(int tabLeft, boolean iconShown, int labelRoom) {
        return tabLeft + PADDING_X
                + (iconShown ? TabIcons.SLOT + TabIcons.GAP
                        : 0)
                + labelRoom + COUNTER_GAP;
    }

    static LostTalesUiHitBox draftBox(int draftX, int tabTop) {
        return tabControlBox(draftX - (CONTROL_SIZE - DRAFT_WIDTH) / 2,
                tabTop);
    }

    static int minimumTabWidth(WindowPage tab) {
        int icon = tab.hasIcon() ? TabIcons.SLOT : 0;
        return PADDING_X * 2 + Math.max(icon, CONTROL_SIZE);
    }

    static int reservedRowWidth(int[] minimumWidths) {
        int minimums = 0;
        for (int index = 0; index < minimumWidths.length; index++) {
            minimums += minimumWidths[index];
        }
        return minimums;
    }

    private static Tab find(List<Tab> tabs, WindowPage channel) {
        if (channel == null) {
            return null;
        }
        for (int index = 0; index < tabs.size(); index++) {
            if (tabs.get(index).tab.equals(channel)) {
                return tabs.get(index);
            }
        }
        return null;
    }

    private static boolean replacedIn(List<Tab> tabs, WindowPage old) {
        for (int index = 0; index < tabs.size(); index++) {
            if (old.equals(WindowLayout.replacedBy(tabs.get(index).tab))) {
                return true;
            }
        }
        return false;
    }

    private static int iconWidth(WindowPage tab) {
        return tab.hasIcon() ? TabIcons.SLOT + TabIcons.GAP : 0;
    }

    private static final int WINDOW_CONTROLS_WIDTH = LOCK_WIDTH
            + EDGE_GAP + DIVIDER_WIDTH + EDGE_GAP + MORE_WIDTH
            + END_CONTROL_GAP + FULLSCREEN_WIDTH + END_CONTROL_GAP
            + CLOSE_WIDTH + EDGE_GAP + DIVIDER_WIDTH + EDGE_GAP;

    private static int newPageRunWidth() {
        return EDGE_GAP + DIVIDER_WIDTH + EDGE_GAP
                + PLUS_WIDTH + COUNTER_GAP + NEW_PAGE_MARK_WIDTH;
    }

    // Kept clear however many tabs there are, so the tabs don't reflow when something goes unread.
    private static int endControlsWidth() {
        return newPageRunWidth() + END_CONTROL_GAP + WINDOW_CONTROLS_WIDTH
                + MIN_GRIP_WIDTH;
    }

    static int boxWidthForNarrowestRow(Minecraft minecraft,
                                       Window window) {
        if (minecraft == null || minecraft.fontRenderer == null
                || window == null) {
            return 0;
        }
        List<WindowPage> tabs = WindowFrame.visibleTabs(window);
        if (tabs.isEmpty()) {
            return 0;
        }
        return Math.max(WindowPlacement.MIN_BOX_WIDTH, leastBoxWidth(tabs));
    }

    private static int leastBoxWidth(List<WindowPage> tabs) {
        return STRIP_INSET * 2 + LEAD_RUN + endControlsWidth()
                + TAB_GAP * (tabs.size() - 1) + reservedRowWidth(tabs);
    }

    private static int reservedRowWidth(List<WindowPage> tabs) {
        int[] minimum = new int[tabs.size()];
        for (int index = 0; index < tabs.size(); index++) {
            minimum[index] = minimumTabWidth(tabs.get(index));
        }
        return reservedRowWidth(minimum);
    }

    private boolean isLayoutCurrent(FontRenderer font, Row row,
                                    boolean showClose) {
        boolean current = font == this.cachedFont
                && row.left == this.cachedLeft
                && row.right == this.cachedRight
                && row.rightExact == this.cachedRightExact
                && (row.selected == null ? this.cachedSelected == null
                        : row.selected.equals(this.cachedSelected))
                && (row.splitPartner == null ? this.cachedPartner == null
                        : row.splitPartner.equals(this.cachedPartner))
                && row.splitPairs.equals(this.cachedPairs)
                && showClose == this.cachedShowClose
                && row.closedMark.equals(this.newPageMark)
                && row.tabs.equals(this.cachedChannels);
        for (int index = 0; index < row.tabs.size(); index++) {
            WindowPage tab = row.tabs.get(index);
            String label = tab.title();
            boolean muted = tab.isMuted();
            boolean draft = tab.hasDraft();
            Boolean cachedMute = this.cachedMuted.get(tab);
            Boolean cachedDraftMark = this.cachedDraft.get(tab);
            if (!label.equals(this.cachedLabels.get(tab))
                    || cachedMute == null
                    || muted != cachedMute.booleanValue()
                    || cachedDraftMark == null
                    || draft != cachedDraftMark.booleanValue()) {
                this.cachedLabels.put(tab, label);
                this.cachedMuted.put(tab, Boolean.valueOf(muted));
                this.cachedDraft.put(tab, Boolean.valueOf(draft));
                current = false;
            }
        }
        if (!current) {
            this.cachedLabels.keySet().retainAll(row.tabs);
            this.cachedMuted.keySet().retainAll(row.tabs);
            this.cachedDraft.keySet().retainAll(row.tabs);
        }
        return current;
    }

    private static boolean isTrue(Boolean value) {
        return value != null && value.booleanValue();
    }

    static boolean rowHasRoomFor(Minecraft minecraft, Window window,
                                 List<? extends WindowPage> candidates) {
        if (minecraft == null || minecraft.fontRenderer == null
                || window == null || candidates == null) {
            return true;
        }
        List<WindowPage> tabs = new ArrayList<WindowPage>(
                WindowFrame.visibleTabs(window));
        for (WindowPage candidate : candidates) {
            if (candidate != null && !tabs.contains(candidate)) {
                tabs.add(candidate);
            }
        }
        if (tabs.isEmpty()) {
            return true;
        }
        net.minecraft.client.gui.ScaledResolution resolution =
                new net.minecraft.client.gui.ScaledResolution(minecraft,
                        minecraft.displayWidth, minecraft.displayHeight);
        WindowPlacement.Box box = WindowPlacement.restingBounds(
                window, minecraft, resolution.getScaledWidth(),
                resolution.getScaledHeight());
        return leastBoxWidth(tabs) <= box.width;
    }

    static final class Tab {
        final WindowPage tab;
        final int rowIndex;
        final boolean icon;
        final String label;
        final int labelWidth;
        LostTalesUiCutName.Slide nameSlide = new LostTalesUiCutName.Slide();
        final boolean draft;
        final int x;
        double toLeft;
        double exactWidth;
        double fromLeft;
        double fromWidth;
        double leftExact;
        double widthExact;
        float drawnWidthSnapped;
        float drawnLeftOffset;
        MotionTransition leg = new MotionTransition(MotionIds.WINDOW_TAB_MOVE,
                true);
        boolean joining;
        double leavingWidth;
        float lift;
        float glow;
        int runOffset;
        float hoverFade;
        LostTalesUiButtonMotion closeMotion =
                new LostTalesUiButtonMotion(
                        LostTalesUiButtonMotion.Character.SNAP);
        LostTalesUiButtonMotion draftMotion =
                new LostTalesUiButtonMotion(
                        LostTalesUiButtonMotion.Character.LIFT);
        LostTalesUiButtonMotion optionsMotion =
                new LostTalesUiButtonMotion(
                        LostTalesUiButtonMotion.Character.LIFT);
        final int width;
        final int closeX;
        final int optionsX;
        final int draftX;
        final boolean muted;

        Tab(WindowPage tab, int rowIndex, boolean icon, String label,
            int labelWidth, boolean draft, int x, int width,
            int closeX, int optionsX, int draftX, boolean muted) {
            this.tab = tab;
            this.rowIndex = rowIndex;
            this.icon = icon;
            this.label = label;
            this.labelWidth = labelWidth;
            this.draft = draft;
            this.x = x;
            this.width = width;
            this.exactWidth = width;
            this.closeX = closeX;
            this.optionsX = optionsX;
            this.draftX = draftX;
            this.muted = muted;
        }

        void carryOn(Tab was) {
            this.leg = was.leg;
            this.joining = was.joining;
            this.fromLeft = was.fromLeft;
            this.fromWidth = was.fromWidth;
            this.leftExact = was.leftExact;
            this.widthExact = was.widthExact;
            this.drawnLeftOffset = was.drawnLeftOffset;
            this.drawnWidthSnapped = was.drawnWidthSnapped;
            this.lift = was.lift;
            this.glow = was.glow;
            this.hoverFade = was.hoverFade;
            this.closeMotion = was.closeMotion;
            this.draftMotion = was.draftMotion;
            this.optionsMotion = was.optionsMotion;
            this.nameSlide = was.nameSlide;
        }

        void standAt(double left, double width, double step) {
            this.fromLeft = left;
            this.fromWidth = width;
            this.leftExact = left;
            this.widthExact = width;
            snapEdges(this, step);
        }

        void setOut() {
            this.fromLeft = this.leftExact;
            this.fromWidth = this.widthExact;
            this.leg.settle(false);
        }

        double laidWidth(double drawnWidth) {
            if (this.leavingWidth > 0.0D) {
                return this.leavingWidth;
            }
            return this.joining ? Math.max(drawnWidth, this.exactWidth)
                    : drawnWidth;
        }
    }
}
