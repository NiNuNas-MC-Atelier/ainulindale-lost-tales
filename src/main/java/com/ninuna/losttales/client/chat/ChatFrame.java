package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.MotionTransition;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.client.window.Window;
import com.ninuna.losttales.client.window.WindowFrame;
import com.ninuna.losttales.client.window.WindowPlacement;
import com.ninuna.losttales.gui.style.LostTalesUiButtonMotion;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.ChatLine;

public final class ChatFrame extends WindowFrame {
    final boolean beside;
    private ChatFrame besideFrame;

    ChatFrame(String windowId) {
        this(windowId, false);
    }

    private ChatFrame(String windowId, boolean beside) {
        super(windowId);
        this.beside = beside;
    }

    ChatFrame besideFrame() {
        if (this.page != null) {
            return this;
        }
        if (this.besideFrame == null) {
            this.besideFrame = new ChatFrame(this.windowId, true);
        }
        return this.besideFrame;
    }

    static void install() {
        WindowFrame.setMaker(new WindowFrame.Maker() {
            @Override
            public WindowFrame make(String windowId) {
                return new ChatFrame(windowId);
            }
        });
    }

    public static List<ChatFrame> drawn() {
        List<ChatFrame> frames = new java.util.ArrayList<ChatFrame>();
        for (WindowFrame frame : WindowFrame.drawnFrames()) {
            frames.add((ChatFrame)frame);
        }
        return frames;
    }

    @Override
    public void begin(WindowPlacement.Box box, float chatScale,
                      float openingMotionX, float openingMotionY) {
        super.begin(box, chatScale, openingMotionX, openingMotionY);
        this.renderedScrollLines = 0.0D;
        layLinesWhole();
    }

    @Override
    public void beginAs(WindowFrame front) {
        super.beginAs(front);
        layLinesWhole();
    }

    private double linesLift;
    private boolean inHalf;

    public double linesBaseline() {
        return drawnBaseline() - this.linesLift;
    }

    boolean isInHalf() {
        return this.inHalf;
    }

    void layLinesIn(double top, double restingY) {
        this.inHalf = true;
        this.linesLift = drawnBaseline() - restingY;
        this.room = Math.max(0.0D,
                restingY - (top + WindowPlacement.HISTORY_TOP_MARGIN));
    }

    private void layLinesWhole() {
        this.inHalf = false;
        this.linesLift = 0.0D;
    }

    @Override
    protected void pageShown() {
        this.view = null;
        this.lines = Collections.<ChatLine>emptyList();
        this.renderedScrollLines = 0.0D;
        this.historyMoving = false;
        this.members.clearDrawn();
        clearMarks();
        clearAvatars();
    }

    public static ChatFrame of(Window window) {
        return (ChatFrame)WindowFrame.of(window);
    }

    public static ChatFrame find(String windowId) {
        return (ChatFrame)WindowFrame.find(windowId);
    }

    public static ChatFrame drawnAt(double mouseX, double mouseY) {
        return (ChatFrame)WindowFrame.drawnAt(mouseX, mouseY);
    }

    public final ChatLineBands bands = new ChatLineBands();

    public final ChatMemberList.State members = new ChatMemberList.State();

    public final ChatStackRows rows = new ChatStackRows();

    public final ChatRowGlide glide = new ChatRowGlide();

    public List<ChatLine> lines = Collections.emptyList();

    public int dividerLineIndex = -1;

    public int dividerDateLineIndex = -1;

    private List<ChatLine> dividerSource;

    private int dividerSourceSize;

    private int dividerSourceLineId;

    public ConversationPage view;

    public double renderedScrollLines;

    public boolean historyMoving;

    private final MotionTransition areaMotion =
            new MotionTransition(MotionIds.CHAT_WINDOW_AREA, true);

    private final MotionTransition membersMotion =
            new MotionTransition(MotionIds.CHAT_WINDOW_MEMBERS, true);

    private ConversationPage panelsOf;

    private final LineBoxes marks = new LineBoxes();

    private final LineBoxes avatars = new LineBoxes();

    public float jumpPillLeft;

    public float jumpPillTop;

    public float jumpPillRight;

    public float jumpPillBottom;

    public final MotionTransition jumpMotion =
            new MotionTransition(MotionIds.CHAT_JUMP_SHOW, true);

    public float toolbarLeft;

    public float toolbarTop;

    public float toolbarRight;

    public float toolbarBottom;

    public float toolbarCellsLeft;

    public float toolbarCellWidth;

    public int[] toolbarKinds = NO_KINDS;

    public String[] toolbarWhy = NO_REASONS;

    public String toolbarWhy(int kind) {
        for (int index = 0; index < this.toolbarKinds.length
                && index < this.toolbarWhy.length; index++) {
            if (this.toolbarKinds[index] == kind) {
                return this.toolbarWhy[index];
            }
        }
        return "";
    }

    public int toolbarChatLineId;

    public int hoveredToolbarKind = -1;

    private final LostTalesUiButtonMotion[] toolbarMotions =
            newToolbarMotions();

    private static LostTalesUiButtonMotion[] newToolbarMotions() {
        LostTalesUiButtonMotion[] motions = new LostTalesUiButtonMotion[
                LostTalesChatOverlayRenderer.TOOLBAR_KINDS.length + 1];
        for (int kind = 0; kind < motions.length; kind++) {
            motions[kind] = new LostTalesUiButtonMotion(
                    kind == LostTalesChatOverlayRenderer.TOOLBAR_COPY
                            ? LostTalesUiButtonMotion.Character.SNAP
                            : LostTalesUiButtonMotion.Character.LIFT);
        }
        return motions;
    }

    private int toolbarFadesLineId;

    private final MotionTransition toolbarShow =
            new MotionTransition(MotionIds.CHAT_TOOLBAR_SHOW);

    private boolean toolbarWaiting;

    private long toolbarRestSince;

    private int toolbarRestLineId;

    private static final int[] NO_KINDS = new int[0];

    private static final String[] NO_REASONS = new String[0];

    boolean toolbarContains(double x, double y) {
        return this.drawn && this.toolbarKinds.length > 0
                && LostTalesUiHitBox.contains(x, y, this.toolbarLeft, this.toolbarTop,
                        this.toolbarRight - this.toolbarLeft,
                        this.toolbarBottom - this.toolbarTop);
    }

    public int toolbarKindAt(double x, double y) {
        if (!toolbarContains(x, y)) {
            return -1;
        }
        int index = (int)Math.floor((x - this.toolbarCellsLeft)
                / Math.max(0.001F, this.toolbarCellWidth));
        return this.toolbarKinds[Math.max(0,
                Math.min(this.toolbarKinds.length - 1, index))];
    }

    public float toolbarCellLeft(int kind) {
        for (int index = 0; index < this.toolbarKinds.length; index++) {
            if (this.toolbarKinds[index] == kind) {
                return this.toolbarCellsLeft + index * this.toolbarCellWidth;
            }
        }
        return this.toolbarLeft;
    }

    public float toolbarShare(int hoveredLineId, boolean historyMoving, long nowNanos) {
        if (historyMoving) {
            this.toolbarWaiting = true;
            this.toolbarRestSince = 0L;
            this.toolbarShow.settle(false);
            return 0.0F;
        }
        if (this.toolbarWaiting) {
            if (hoveredLineId == 0 || hoveredLineId != this.toolbarRestLineId
                    || this.toolbarRestSince == 0L) {
                this.toolbarRestLineId = hoveredLineId;
                this.toolbarRestSince = hoveredLineId == 0 ? 0L : nowNanos;
                return 0.0F;
            }
            long rest = (long)(Motions.param(MotionIds.CHAT_TOOLBAR_SHOW,
                    "rest", 150.0F) * 1000000.0F);
            if (nowNanos - this.toolbarRestSince < rest) {
                return 0.0F;
            }
            this.toolbarWaiting = false;
        }
        return this.toolbarShow.advance(nowNanos, true);
    }

    public void startToolbarFades(int chatLineId) {
        if (chatLineId != this.toolbarFadesLineId) {
            System.arraycopy(newToolbarMotions(), 0, this.toolbarMotions, 0,
                    this.toolbarMotions.length);
            this.toolbarFadesLineId = chatLineId;
        }
    }

    public LostTalesUiButtonMotion toolbarMotion(int kind, long nowNanos) {
        if (kind < 0 || kind >= this.toolbarMotions.length) {
            return this.toolbarMotions[0];
        }
        boolean on = kind == this.hoveredToolbarKind;
        this.toolbarMotions[kind].advance(nowNanos, on);
        return this.toolbarMotions[kind];
    }

    public boolean jumpHovered;

    public final LostTalesUiButtonMotion jumpButtonMotion =
            new LostTalesUiButtonMotion(
                    LostTalesUiButtonMotion.Character.LIFT);

    public float scrollbarLeft;

    public float scrollbarRight;

    public float scrollbarTrackTop;

    public float scrollbarTrackBottom;

    public float scrollbarThumbTop;

    public float scrollbarThumbBottom;

    public float scrollbarProgress;

    public long scrollbarNanos;

    public boolean scrollbarWanted;

    public boolean scrollbarContains(double x, double y) {
        return this.drawn && this.scrollbarRight > this.scrollbarLeft
                && x >= this.scrollbarLeft && x < this.scrollbarRight
                && y >= this.scrollbarTrackTop
                && y < this.scrollbarTrackBottom;
    }

    boolean scrollbarThumbContains(double x, double y) {
        return scrollbarContains(x, y) && y >= this.scrollbarThumbTop
                && y < this.scrollbarThumbBottom;
    }

    public boolean jumpPillContains(double x, double y) {
        return this.drawn && this.jumpPillRight > this.jumpPillLeft
                && x >= this.jumpPillLeft && x < this.jumpPillRight
                && y >= this.jumpPillTop && y < this.jumpPillBottom;
    }

    public static synchronized void noteHoveredControls(
            ChatFrame toolbarFrame, int toolbarKind,
            ChatFrame jumpFrame) {
        for (WindowFrame each : frames()) {
            ChatFrame frame = (ChatFrame)each;
            frame.hoveredToolbarKind = -1;
            frame.jumpHovered = false;
        }
        if (toolbarFrame != null) {
            toolbarFrame.hoveredToolbarKind = toolbarKind;
        }
        if (jumpFrame != null) {
            jumpFrame.jumpHovered = true;
        }
    }

    public void advancePanels(ConversationPage page) {
        if (page == null) {
            return;
        }
        boolean areaOut = !ChatLayout.isAreaHidden(page);
        boolean membersOut = !ChatLayout.isMembersHidden(page);
        if (!page.equals(this.panelsOf)) {
            this.panelsOf = page;
            this.areaMotion.settle(areaOut);
            this.membersMotion.settle(membersOut);
            return;
        }
        long now = System.nanoTime();
        this.areaMotion.advance(now, areaOut);
        this.membersMotion.advance(now, membersOut);
    }

    public float areaShare() {
        return this.areaMotion.clamped();
    }

    public float membersShare() {
        return this.membersMotion.clamped();
    }

    public void clearMarks() {
        this.marks.clear();
    }

    public void recordMark(float left, float top, float right, float bottom,
                    int chatLineId) {
        this.marks.add(left, top, right, bottom, chatLineId);
    }

    public int markLineAt(double x, double y) {
        return this.drawn ? this.marks.at(x, y) : 0;
    }

    public void clearAvatars() {
        this.avatars.clear();
    }

    public void recordAvatar(float left, float top, float right, float bottom,
                      int chatLineId) {
        this.avatars.add(left, top, right, bottom, chatLineId);
    }

    public int avatarLineAt(double x, double y) {
        return this.drawn ? this.avatars.at(x, y) : 0;
    }

    private static final class LineBoxes {
        private float[] boxes = new float[32];
        private int[] lines = new int[8];
        private int count;

        void clear() {
            this.count = 0;
        }

        void add(float left, float top, float right, float bottom,
                 int chatLineId) {
            if (right <= left || bottom <= top) {
                return;
            }
            if (this.count == this.lines.length) {
                this.lines = Arrays.copyOf(this.lines, this.count * 2);
                this.boxes = Arrays.copyOf(this.boxes, this.count * 8);
            }
            int at = this.count * 4;
            this.boxes[at] = left;
            this.boxes[at + 1] = top;
            this.boxes[at + 2] = right;
            this.boxes[at + 3] = bottom;
            this.lines[this.count++] = chatLineId;
        }

        int at(double x, double y) {
            for (int index = 0; index < this.count; index++) {
                int at = index * 4;
                if (x >= this.boxes[at] && x < this.boxes[at + 2]
                        && y >= this.boxes[at + 1]
                        && y < this.boxes[at + 3]) {
                    return this.lines[index];
                }
            }
            return 0;
        }
    }

    public void resolveDividerRow(List<ChatLine> drawnLines, Integer dividerLine) {
        int lineId = dividerLine == null ? 0 : dividerLine.intValue();
        int size = drawnLines == null ? 0 : drawnLines.size();
        if (drawnLines == this.dividerSource && size == this.dividerSourceSize
                && lineId == this.dividerSourceLineId
                && stillDivides(drawnLines, lineId)) {
            return;
        }
        this.dividerSource = drawnLines;
        this.dividerSourceSize = size;
        this.dividerSourceLineId = lineId;
        this.dividerLineIndex = lineId == 0 ? -1
                : lastRowOf(drawnLines, lineId);
        this.dividerDateLineIndex = -1;
        int rule = this.dividerLineIndex < 0 ? -1
                : ChatWindowLines.dateDividerOver(drawnLines,
                        this.dividerLineIndex);
        if (rule >= 0) {
            this.dividerDateLineIndex = rule;
            this.dividerLineIndex = -1;
        }
    }

    private boolean stillDivides(List<ChatLine> drawnLines, int lineId) {
        if (lineId == 0) {
            return this.dividerLineIndex < 0;
        }
        if (this.dividerLineIndex < 0) {
            return true;
        }
        return drawnLines != null && this.dividerLineIndex < drawnLines.size()
                && drawnLines.get(this.dividerLineIndex) != null
                && drawnLines.get(this.dividerLineIndex).getChatLineID()
                        == lineId;
    }

    // Vanilla's list runs newest first, so a message's last index is its oldest row.
    private static int lastRowOf(List<ChatLine> drawnLines, int chatLineId) {
        if (drawnLines == null) {
            return -1;
        }
        for (int index = 0; index < drawnLines.size(); index++) {
            ChatLine line = drawnLines.get(index);
            if (line == null || line.getChatLineID() != chatLineId) {
                continue;
            }
            while (index + 1 < drawnLines.size()
                    && drawnLines.get(index + 1) != null
                    && drawnLines.get(index + 1).getChatLineID()
                            == chatLineId) {
                index++;
            }
            return index;
        }
        return -1;
    }

    public int contentRows() {
        return (this.lines == null ? 0 : this.lines.size())
                + (this.dividerLineIndex >= 0 ? 1 : 0);
    }

    public void resolveRows() {
        int size = this.lines == null ? 0 : this.lines.size();
        boolean open = !isFeed();
        if (!this.rows.describes(this.lines, size, this.dividerLineIndex,
                open)) {
            this.rows.reset(this.lines, this.dividerLineIndex, open);
            this.glide.relaid(this.lines, this.rows, this.dividerLineIndex,
                    System.nanoTime());
        }
    }

    boolean isFeed() {
        return this == FEED;
    }

    private boolean rowsResolved() {
        int size = this.lines == null ? 0 : this.lines.size();
        return this.rows.describes(this.lines, size, this.dividerLineIndex,
                !isFeed())
                && this.rows.count() == contentRows();
    }

    double contentHeight() {
        if (rowsResolved()) {
            return this.rows.total();
        }
        return contentRows() * (double)LostTalesChatOverlayRenderer.LINE_HEIGHT;
    }

    double contentLines() {
        return contentHeight() / LostTalesChatOverlayRenderer.LINE_HEIGHT;
    }

    private double roomUnscaled() {
        return this.room / Math.max(1.0F, this.scale);
    }

    public double roomLines() {
        if (!rowsResolved()) {
            return this.room / (double)Math.max(1.0F,
                    LostTalesChatOverlayRenderer.LINE_HEIGHT * this.scale);
        }
        int count = this.rows.count();
        return count - this.rows.rowsAt(this.rows.total() - roomUnscaled());
    }

    public double pagePixels() {
        return Math.max(LostTalesChatOverlayRenderer.LINE_HEIGHT,
                roomUnscaled() - LostTalesChatOverlayRenderer.LINE_HEIGHT);
    }

    public double scrollCeiling() {
        if (this.room <= 0.0D) {
            return Double.POSITIVE_INFINITY;
        }
        return Math.max(0.0D, contentRows() - Math.max(1.0D, roomLines()));
    }

    // Scrolls by pixels, not rows, since blank rows between groups are shorter than a line.
    public double rowsAfterScrolling(double rows, double pixels) {
        if (!rowsResolved()) {
            return Math.max(0.0D, rows
                    + pixels / LostTalesChatOverlayRenderer.LINE_HEIGHT);
        }
        return this.rows.rowsAt(this.rows.offsetOf(rows) + pixels);
    }

    double scrollRowsForShare(double share) {
        double bounded = Math.max(0.0D, Math.min(1.0D, share));
        if (!rowsResolved()) {
            return bounded * Math.max(0.0D, contentRows() - roomLines());
        }
        double reach = Math.max(0.0D, this.rows.total() - roomUnscaled());
        return this.rows.rowsAt(bounded * reach);
    }

    private static final ChatFrame FEED = new ChatFrame("feed");

    public static ChatFrame feed() {
        return FEED;
    }

    public static synchronized void clear() {
        clearFrames();
        FEED.lines = Collections.emptyList();
        FEED.drawn = false;
        FEED.bands.reset(null, 0, 1.0F);
        FEED.dividerLineIndex = -1;
        FEED.dividerDateLineIndex = -1;
        FEED.dividerSource = null;
        FEED.dividerSourceSize = 0;
        FEED.dividerSourceLineId = 0;
        FEED.rows.reset(null, -1);
        FEED.glide.clear();
    }
}
