package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesUiFading;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiCaret;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiButton;
import com.ninuna.losttales.gui.style.LostTalesUiButtonMotion;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.MotionTransition;
import com.ninuna.losttales.gui.style.LostTalesUiTheme;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.util.StatCollector;
import org.lwjgl.input.Mouse;

public final class ToolStrip {
    public enum Part {
        PANEL,
        OPTION,
        OVERFLOW,
        SETTINGS,
        SPLIT,
        DUPLICATE,
        BORDERLESS,
        MEMBERS_TOGGLE,
        HELP,
        FIELD,
        ICON,
        PREVIOUS,
        NEXT
    }

    public static final class Panel {
        final LostTalesUiSheet glyph;
        final LostTalesUiSheet litGlyph;
        final String showKey;
        final String hideKey;

        public Panel(LostTalesUiSheet glyph, LostTalesUiSheet litGlyph,
                     String showKey, String hideKey) {
            this.glyph = glyph;
            this.litGlyph = litGlyph;
            this.showKey = showKey;
            this.hideKey = hideKey;
        }
    }

    enum Count {
        NONE,
        WALK,
        FOUND
    }

    static final int GAP = WindowStyle.BUTTON_GAP;
    static final int WELL_HEIGHT = 12;
    public static final int FIELD_HEIGHT = WELL_HEIGHT - 3;
    static final int MIN_WELL_WIDTH = 44;
    private static final int MIN_WALK_FIELD = 12;
    private static final int WELL_INSET = 2;
    private static final int END_GAP = WindowStyle.BUTTON_GAP;
    private static final int EDGE_GAP = WindowStyle.EDGE_GAP;
    private static final int SLACK = 2;
    private static final int MAX_QUERY = 64;
    private static final int DIVIDER_WIDTH = WindowStyle.DIVIDER_WIDTH;
    private static final int DIVIDER_HEIGHT = TabRow.END_CONTROL_SIZE;
    private static final int DIVIDER_ROOM = EDGE_GAP + DIVIDER_WIDTH + EDGE_GAP;
    private static final int HELP_WIDTH = LostTalesUiSheet.QUESTION.getWidth();
    private static final int HELP_HEIGHT = LostTalesUiSheet.QUESTION.getHeight();
    private static final int MEMBERS_WIDTH = LostTalesUiSheet.MEMBERS.getWidth();
    private static final int MEMBERS_HEIGHT =
            LostTalesUiSheet.MEMBERS.getHeight();
    private static final int COG_WIDTH = LostTalesUiSheet.COG.getWidth();
    private static final int COG_HEIGHT = LostTalesUiSheet.COG.getHeight();
    private static final int VIEW_WIDTH = LostTalesUiSheet.FULLSCREEN.getWidth();
    private static final int VIEW_HEIGHT =
            LostTalesUiSheet.FULLSCREEN.getHeight();
    private static final int SPLIT_WIDTH = LostTalesUiSheet.SPLIT.getWidth();
    private static final int SPLIT_HEIGHT = LostTalesUiSheet.SPLIT.getHeight();
    private static final LostTalesUiSheet DUPLICATE_GLYPH = LostTalesUiSheet.COPY;
    private static final LostTalesUiSheet DUPLICATE_LIT = LostTalesUiSheet.COPY_HOVER;
    private static final int DUPLICATE_WIDTH = DUPLICATE_GLYPH.getWidth();
    private static final int DUPLICATE_HEIGHT = DUPLICATE_GLYPH.getHeight();
    private static final LostTalesUiSheet OVERFLOW_GLYPH = LostTalesUiSheet.CHEVRON_1;
    private static final LostTalesUiSheet OVERFLOW_LIT = LostTalesUiSheet.CHEVRON_1_HOVER;
    static final int OVERFLOW_WIDTH = OVERFLOW_GLYPH.getWidth();
    private static final int OVERFLOW_HEIGHT = OVERFLOW_GLYPH.getHeight();

    static final class Layout {
        int wellLeft;
        int wellTop;
        int wellRight;
        int wellBottom;
        int textTop;
        int fieldX;
        int fieldWidth;
        int iconSlotLeft;
        int panelX;
        int panelWidth;
        int panelHeight;
        PageOption[] options = new PageOption[0];
        int[] optionX = new int[0];
        int[] dividerX = new int[0];
        int overflowX = -1;
        int settingsX;
        int splitX;
        int duplicateX;
        int viewX;
        int membersX;
        int helpX;
        boolean hasMembers;
        boolean counting;
        boolean walking;
        int countRight;
        int previousX;
        int nextX;
        boolean hasWell;
    }

    static final class State {
        Layout layout;
        final LostTalesUiButtonMotion panelMotion =
                new LostTalesUiButtonMotion(LostTalesUiButtonMotion.Character.LIFT);
        final Map<String, LostTalesUiButtonMotion> optionMotions =
                new HashMap<String, LostTalesUiButtonMotion>();
        final LostTalesUiButtonMotion helpMotion =
                new LostTalesUiButtonMotion(LostTalesUiButtonMotion.Character.LIFT);
        final LostTalesUiButtonMotion settingsMotion =
                new LostTalesUiButtonMotion(LostTalesUiButtonMotion.Character.LIFT);
        final LostTalesUiButtonMotion membersMotion =
                new LostTalesUiButtonMotion(LostTalesUiButtonMotion.Character.LIFT);
        final LostTalesUiButtonMotion splitMotion =
                new LostTalesUiButtonMotion(LostTalesUiButtonMotion.Character.LIFT);
        final LostTalesUiButtonMotion duplicateMotion =
                new LostTalesUiButtonMotion(LostTalesUiButtonMotion.Character.LIFT);
        final LostTalesUiButtonMotion borderlessMotion =
                new LostTalesUiButtonMotion(LostTalesUiButtonMotion.Character.LIFT);
        final LostTalesUiButtonMotion overflowMotion =
                new LostTalesUiButtonMotion(LostTalesUiButtonMotion.Character.LIFT);
        final LostTalesUiButtonMotion iconMotion =
                new LostTalesUiButtonMotion(LostTalesUiButtonMotion.Character.TURN);
        final LostTalesUiButtonMotion previousMotion =
                new LostTalesUiButtonMotion(LostTalesUiButtonMotion.Character.LIFT);
        final LostTalesUiButtonMotion nextMotion =
                new LostTalesUiButtonMotion(LostTalesUiButtonMotion.Character.LIFT);
        final MotionTransition clearing =
                new MotionTransition(MotionIds.WINDOW_SEARCH_CLEAR);
    }

    private GuiTextField field;

    public void bind(GuiTextField made) {
        if (this.field == null && made != null) {
            this.field = made;
            this.field.setMaxStringLength(MAX_QUERY);
            this.field.setEnableBackgroundDrawing(false);
            this.field.setTextColor(LostTalesUiInk.IVORY);
        }
    }

    public boolean isFocused() {
        return WindowSearch.isOpen() && this.field != null && this.field.isFocused();
    }

    boolean fieldFocused() {
        return this.field != null && this.field.isFocused();
    }

    public void focus(boolean on) {
        if (this.field != null) {
            this.field.setFocused(on);
        }
    }

    public String text() {
        return this.field == null ? "" : this.field.getText();
    }

    public void setText(String text) {
        if (this.field != null) {
            this.field.setText(text == null ? "" : text);
            this.field.setCursorPositionEnd();
        }
    }

    public boolean keyTyped(char typedChar, int keyCode) {
        return this.field != null && this.field.textboxKeyTyped(typedChar, keyCode);
    }

    public void prepare(FontRenderer font, WindowFrame frame,
                 TabRow.Row row) {
        if (font == null || frame == null || row == null) {
            return;
        }
        WindowPage front = row.selected;
        if (front == null) {
            frame.toolStrip.layout = null;
            frame.tabBar.setToolStripHole(null);
            return;
        }
        boolean typed = WindowSearch.wordsOf(front).length() > 0;
        Panel panel = front.panel();
        Layout laid = layOut(TabRow.toolStripLeft(row),
                (int)Math.floor(frame.tabBar.toolStripRight(font, row)),
                row.rowBottom,
                panel == null ? 0 : panel.glyph.getWidth(),
                panel == null ? 0 : panel.glyph.getHeight(),
                front.hasMemberList(),
                !typed ? Count.NONE : front.walksSearch() ? Count.WALK
                        : Count.FOUND,
                font.getStringWidth(front.searchCount()));
        layOptions(laid, front.options(), panel == null
                ? TabRow.toolStripLeft(row) : laid.panelX + laid.panelWidth,
                panel != null);
        frame.toolStrip.layout = laid;
        frame.tabBar.setToolStripHole(laid.hasWell
                ? new LostTalesUiHitBox(laid.wellLeft, laid.wellTop,
                        laid.wellRight - laid.wellLeft, WELL_HEIGHT)
                : null);
        if (this.field != null && laid.hasWell
                && WindowSearch.isOpenOn(frame.windowId)) {
            this.field.xPosition = laid.fieldX;
            this.field.yPosition = laid.textTop;
            this.field.width = laid.fieldWidth;
        }
    }

    static Layout layOut(int stripLeft, int stripRight, int stripTop,
                         int panelWidth, int panelHeight, boolean members,
                         Count count, int countWidth) {
        Layout laid = new Layout();
        laid.wellTop = stripTop
                + (WindowPlacement.TOOL_STRIP_HEIGHT - 1 - WELL_HEIGHT) / 2;
        laid.wellBottom = laid.wellTop + WELL_HEIGHT;
        laid.textTop = laid.wellTop + 2;
        laid.panelWidth = panelWidth;
        laid.panelHeight = panelHeight;
        laid.panelX = stripLeft + EDGE_GAP;
        laid.hasMembers = members;
        laid.helpX = stripRight - EDGE_GAP - HELP_WIDTH;
        laid.wellRight = laid.helpX - END_GAP;
        laid.wellLeft = laid.wellRight
                - Math.floorDiv(stripRight - stripLeft, 3);
        int buttons = COG_WIDTH + END_GAP + SPLIT_WIDTH + END_GAP
                + DUPLICATE_WIDTH + END_GAP + VIEW_WIDTH + END_GAP
                + (members ? MEMBERS_WIDTH + END_GAP : 0);
        int floor = panelWidth > 0 ? laid.panelX + panelWidth + EDGE_GAP
                : stripLeft + EDGE_GAP;
        laid.hasWell = laid.wellRight - laid.wellLeft >= MIN_WELL_WIDTH
                && laid.wellLeft - buttons >= floor;
        int buttonsRight = laid.hasWell ? laid.wellLeft - END_GAP
                : laid.helpX - END_GAP;
        laid.membersX = buttonsRight - MEMBERS_WIDTH;
        laid.viewX = (members ? laid.membersX - END_GAP : buttonsRight)
                - VIEW_WIDTH;
        laid.duplicateX = laid.viewX - END_GAP - DUPLICATE_WIDTH;
        laid.splitX = laid.duplicateX - END_GAP - SPLIT_WIDTH;
        laid.settingsX = laid.splitX - END_GAP - COG_WIDTH;
        laid.iconSlotLeft = laid.wellRight - WELL_INSET
                - LostTalesUiSheet.SEARCH.getWidth();
        laid.fieldX = laid.wellLeft + WELL_INSET;
        laid.nextX = laid.iconSlotLeft - GAP
                - LostTalesUiSheet.CHEVRON_1.getWidth();
        laid.previousX = laid.nextX - GAP
                - LostTalesUiSheet.CHEVRON_5.getWidth();
        laid.countRight = (count == Count.WALK ? laid.previousX
                : laid.iconSlotLeft) - GAP;
        int countedFieldRight = laid.countRight - countWidth - GAP;
        laid.counting = count != Count.NONE && laid.hasWell
                && countedFieldRight - LostTalesUiCaret.WIDTH - laid.fieldX
                        >= MIN_WALK_FIELD;
        laid.walking = laid.counting && count == Count.WALK;
        int fieldRight = laid.counting ? countedFieldRight
                : laid.iconSlotLeft - GAP;
        laid.fieldWidth = fieldRight - LostTalesUiCaret.WIDTH - laid.fieldX;
        return laid;
    }

    static void layOptions(Layout laid, List<PageOption> options, int after,
                           boolean leading) {
        int tail = options.isEmpty() ? 0 : DIVIDER_ROOM;
        int lead = leading ? DIVIDER_ROOM : 0;
        int room = laid.settingsX - tail - lead - after
                - (leading ? 0 : EDGE_GAP);
        int shown = fitting(options, room);
        boolean overflow = shown < options.size();
        if (overflow) {
            shown = fitting(options, room - END_GAP - OVERFLOW_WIDTH);
        }
        int width = runWidth(options, shown)
                + (overflow ? (shown > 0 ? END_GAP : 0) + OVERFLOW_WIDTH : 0);
        laid.options = new PageOption[shown];
        laid.optionX = new int[shown];
        List<Integer> dividers = new ArrayList<Integer>();
        int x = laid.settingsX - tail - width;
        if (leading) {
            dividers.add(Integer.valueOf(x - DIVIDER_ROOM + EDGE_GAP));
        }
        for (int index = 0; index < shown; index++) {
            PageOption option = options.get(index);
            if (index > 0) {
                if (sameGroup(options.get(index - 1), option)) {
                    x += END_GAP;
                } else {
                    dividers.add(Integer.valueOf(x + EDGE_GAP));
                    x += DIVIDER_ROOM;
                }
            }
            laid.options[index] = option;
            laid.optionX[index] = x;
            x += option.glyph.width();
        }
        laid.overflowX = -1;
        if (overflow) {
            x += shown > 0 ? END_GAP : 0;
            laid.overflowX = x;
            x += OVERFLOW_WIDTH;
        }
        if (tail > 0) {
            dividers.add(Integer.valueOf(x + EDGE_GAP));
        }
        laid.dividerX = new int[dividers.size()];
        for (int index = 0; index < dividers.size(); index++) {
            laid.dividerX[index] = dividers.get(index).intValue();
        }
    }

    private static int fitting(List<PageOption> options, int room) {
        int shown = 0;
        int width = 0;
        for (PageOption option : options) {
            int step = option.glyph.width() + (shown == 0 ? 0
                    : sameGroup(options.get(shown - 1), option) ? END_GAP
                    : DIVIDER_ROOM);
            if (width + step > room) {
                break;
            }
            width += step;
            shown++;
        }
        return shown;
    }

    private static int runWidth(List<PageOption> options, int shown) {
        int width = 0;
        for (int index = 0; index < shown; index++) {
            width += options.get(index).glyph.width() + (index == 0 ? 0
                    : sameGroup(options.get(index - 1), options.get(index))
                            ? END_GAP : DIVIDER_ROOM);
        }
        return width;
    }

    static List<PageOption> leftOut(WindowPage tab) {
        Window window = WindowLayout.windowOf(tab);
        Layout laid = window == null ? null
                : WindowFrame.of(window).toolStrip.layout;
        List<PageOption> left = new ArrayList<PageOption>();
        if (laid == null || laid.overflowX < 0) {
            return left;
        }
        List<PageOption> all = tab.options();
        for (int index = laid.options.length; index < all.size(); index++) {
            left.add(all.get(index));
        }
        return left;
    }

    private static boolean sameGroup(PageOption one, PageOption other) {
        return one.group().equals(other.group());
    }

    public void draw(FontRenderer font, WindowFrame frame, Window window,
              TabRow.Row row, float alphaScale, Part under,
              PageOption underOption, Out out) {
        State state = frame == null ? null : frame.toolStrip;
        Layout laid = state == null ? null : state.layout;
        WindowPage front = row == null ? null : row.selected;
        if (laid == null || font == null || window == null || front == null) {
            return;
        }
        long now = System.nanoTime();
        int ink = Math.round(255.0F * alphaScale);
        Panel panel = front.panel();
        if (laid.panelWidth > 0 && panel != null) {
            state.panelMotion.advance(now,
                    front.isPanelOut() || under == Part.PANEL,
                    under == Part.PANEL,
                    under == Part.PANEL && Mouse.isButtonDown(0));
            LostTalesUiButton.drawGlyph(panel.glyph, panel.litGlyph,
                    state.panelMotion, laid.panelX,
                    glyphTop(laid, laid.panelHeight), ink);
        }
        drawOptions(state, laid, underOption, out == null ? "" : out.option,
                now, ink);
        if (laid.overflowX >= 0) {
            drawButton(state.overflowMotion, true,
                    out != null && out.overflow, under, Part.OVERFLOW,
                    OVERFLOW_GLYPH, OVERFLOW_LIT, laid.overflowX,
                    glyphTop(laid, OVERFLOW_HEIGHT), now, ink);
        }
        int divider = Math.round(WindowStyle.DIVIDER_ALPHA * ink / 255.0F);
        for (int x : laid.dividerX) {
            WindowStyle.drawDivider(x, glyphTop(laid, DIVIDER_HEIGHT),
                    DIVIDER_HEIGHT, divider);
        }
        drawButton(state.settingsMotion, front.settingsPlace() != null,
                out != null && out.settings, under, Part.SETTINGS,
                LostTalesUiSheet.COG, LostTalesUiSheet.COG_HOVER,
                laid.settingsX, glyphTop(laid, COG_HEIGHT), now, ink);
        drawButton(state.splitMotion, !window.isLocked()
                        && TabMenus.canSplit(front),
                (out != null && out.split) || window.splitOf(front) != null,
                under, Part.SPLIT, LostTalesUiSheet.SPLIT,
                LostTalesUiSheet.SPLIT_LIT, laid.splitX,
                glyphTop(laid, SPLIT_HEIGHT), now, ink);
        drawButton(state.duplicateMotion, front.opensMoreThanOnce(), false,
                under, Part.DUPLICATE, DUPLICATE_GLYPH, DUPLICATE_LIT,
                laid.duplicateX, glyphTop(laid, DUPLICATE_HEIGHT), now, ink);
        drawButton(state.borderlessMotion, true, false, under, Part.BORDERLESS,
                LostTalesUiSheet.FULLSCREEN, LostTalesUiSheet.FULLSCREEN_HOVER,
                laid.viewX, glyphTop(laid, VIEW_HEIGHT), now, ink);
        if (laid.hasMembers) {
            drawButton(state.membersMotion, true,
                    front.isMemberListOut(), under,
                    Part.MEMBERS_TOGGLE, LostTalesUiSheet.MEMBERS,
                    LostTalesUiSheet.MEMBERS_HOVER, laid.membersX,
                    glyphTop(laid, MEMBERS_HEIGHT), now, ink);
        }
        drawButton(state.helpMotion, true, out != null && out.help, under,
                Part.HELP, LostTalesUiSheet.QUESTION,
                LostTalesUiSheet.QUESTION_LIT, laid.helpX,
                glyphTop(laid, HELP_HEIGHT), now, ink);
        if (!laid.hasWell) {
            return;
        }
        boolean searching = WindowSearch.isOpenOn(window.getId());
        Minecraft minecraft = Minecraft.getMinecraft();
        int surfaceAlpha = Math.round(WindowStyle.INSET_ALPHA
                * alphaScale * WindowStyle.opacity(minecraft));
        LostTalesUiInk.fillRect(laid.wellLeft, laid.wellTop,
                laid.wellRight, laid.wellBottom,
                LostTalesUiInk.argb(LostTalesUiTheme.primaryRgb(),
                        surfaceAlpha));
        LostTalesUiInk.beginContent();
        if (front.searchUnavailable().length() > 0) {
            drawGreyed(LostTalesUiSheet.SEARCH, laid.iconSlotLeft,
                    glyphTop(laid, LostTalesUiSheet.SEARCH.getHeight()), ink);
            return;
        }
        String words = WindowSearch.wordsOf(front);
        boolean typed = words.length() > 0;
        if (searching && this.field != null) {
            if (this.field.getText().length() == 0) {
                drawPrompt(font, laid, front, row,
                        this.field.xPosition + LostTalesUiCaret.WIDTH + 1,
                        ink);
            }
            this.field.drawTextBox();
        } else if (typed) {
            LostTalesUiCutName.drawText(font, words, laid.fieldX,
                    laid.textTop, laid.fieldWidth, LostTalesUiInk.IVORY, ink);
        } else {
            drawPrompt(font, laid, front, row, laid.fieldX
                    + LostTalesUiCaret.WIDTH + 1, ink);
        }
        boolean onWell = under == Part.FIELD || under == Part.ICON;
        state.iconMotion.advance(now,
                onWell || (searching && this.field != null
                        && this.field.isFocused()),
                under == Part.ICON,
                under == Part.ICON && Mouse.isButtonDown(0));
        float cleared = state.clearing.advance(now, typed);
        cleared = Math.max(0.0F, Math.min(1.0F, cleared));
        drawIcon(state, laid, LostTalesUiSheet.SEARCH,
                LostTalesUiSheet.SEARCH_HOVER, Math.round(ink * (1.0F - cleared)));
        drawIcon(state, laid, LostTalesUiSheet.CLOSE,
                LostTalesUiSheet.CLOSE_HOVER, Math.round(ink * cleared));
        if (!laid.counting) {
            return;
        }
        String count = front.searchCount();
        LostTalesUiInk.drawText(font, count,
                laid.countRight - font.getStringWidth(count), laid.textTop,
                front.searchFound() <= 0 ? WindowStyle.asideRgb()
                        : LostTalesUiInk.IVORY, ink);
        if (!laid.walking) {
            return;
        }
        state.previousMotion.advance(now, under == Part.PREVIOUS);
        state.nextMotion.advance(now, under == Part.NEXT);
        LostTalesUiButton.drawGlyph(LostTalesUiSheet.CHEVRON_5,
                LostTalesUiSheet.CHEVRON_5_HOVER, state.previousMotion,
                laid.previousX, glyphTop(laid, LostTalesUiSheet.CHEVRON_5
                        .getHeight()), ink);
        LostTalesUiButton.drawGlyph(LostTalesUiSheet.CHEVRON_1,
                LostTalesUiSheet.CHEVRON_1_HOVER, state.nextMotion, laid.nextX,
                glyphTop(laid, LostTalesUiSheet.CHEVRON_1.getHeight()), ink);
    }

    private static void drawPrompt(FontRenderer font, Layout laid,
                                   WindowPage front, TabRow.Row row, int x,
                                   int alpha) {
        String prompt = "§o" + front.searchPrompt();
        int right = laid.iconSlotLeft - GAP;
        int room = right - x;
        if (room <= 0) {
            return;
        }
        int width = font.getStringWidth(prompt);
        float depth = LostTalesUiFading.sideFadeDepth(room);
        LostTalesUiFading.drawFadingText(Minecraft.getMinecraft(),
                font, prompt, x, 0.0F, laid.textTop,
                WindowStyle.asideRgb(), alpha,
                x + row.fractionX, right + row.fractionX, Double.NaN, depth,
                0.0F, LostTalesUiFading.sideFadeStrength(
                        width - room, depth));
    }

    private static void drawIcon(State state, Layout laid,
                                 LostTalesUiSheet resting,
                                 LostTalesUiSheet lit, int alpha) {
        if (alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        LostTalesUiButton.drawGlyph(resting, lit, state.iconMotion,
                laid.iconSlotLeft + Math.floorDiv(
                        LostTalesUiSheet.SEARCH.getWidth() - resting.getWidth(), 2),
                glyphTop(laid, resting.getHeight()), alpha);
    }

    private static void drawButton(LostTalesUiButtonMotion motion,
                                   boolean acts, boolean lit, Part under,
                                   Part part, LostTalesUiSheet glyph,
                                   LostTalesUiSheet litGlyph, int x, int y,
                                   long now, int ink) {
        if (!acts) {
            drawGreyed(glyph, x, y, ink);
            return;
        }
        motion.advance(now, lit || under == part, under == part,
                under == part && Mouse.isButtonDown(0));
        LostTalesUiButton.drawGlyph(glyph, litGlyph, motion, x, y, ink);
    }

    private static void drawOptions(State state, Layout laid,
                                    PageOption under, String optionOut,
                                    long now, int ink) {
        for (int index = 0; index < laid.options.length; index++) {
            PageOption option = laid.options[index];
            OptionGlyph glyph = option.glyph;
            int x = laid.optionX[index];
            int y = glyphTop(laid, glyph.height());
            if (!option.isAvailable()) {
                glyph.draw(x, y, 0.0F,
                        Math.round(ink * WindowStyle.UNAVAILABLE_OPACITY));
                continue;
            }
            LostTalesUiButtonMotion motion = state.optionMotions.get(option.id);
            if (motion == null) {
                motion = new LostTalesUiButtonMotion(
                        LostTalesUiButtonMotion.Character.LIFT);
                state.optionMotions.put(option.id, motion);
            }
            boolean hovered = under != null && under.id.equals(option.id);
            boolean lit = option.on || hovered || option.id.equals(optionOut);
            motion.advance(now, lit, hovered,
                    hovered && Mouse.isButtonDown(0));
            LostTalesUiButton.beginPose(motion, x, y, glyph.width(),
                    glyph.height());
            try {
                glyph.draw(x, y, motion.lit(), ink);
            } finally {
                LostTalesUiButton.endPose();
            }
        }
    }

    public static final class Out {
        final boolean settings;
        final boolean split;
        final boolean help;
        final boolean overflow;
        final String option;

        public Out(boolean settings, boolean split, boolean help,
                   boolean overflow, String option) {
            this.settings = settings;
            this.split = split;
            this.help = help;
            this.overflow = overflow;
            this.option = option == null ? "" : option;
        }
    }

    private static void drawGreyed(LostTalesUiSheet glyph, int x, int y,
                                   int alpha) {
        LostTalesUiSheet.drawPairWithShadow(glyph, glyph, 0.0F, x, y,
                Math.round(alpha * WindowStyle.UNAVAILABLE_OPACITY));
    }

    static String greyedWhy(Part part, Window window) {
        WindowPage front = window == null ? null : window.getActiveTab();
        if (part == null || front == null || heldByPadlock(part, window)) {
            return "";
        }
        switch (part) {
            case SETTINGS:
                return front.settingsPlace() != null ? ""
                        : StatCollector.translateToLocalFormatted(
                                "gui.losttales.window.cog.nothing",
                                front.title());
            case SPLIT:
                return TabMenus.canSplit(front) ? ""
                        : StatCollector.translateToLocalFormatted(
                                "gui.losttales.window.split.nothing",
                                front.title());
            case DUPLICATE:
                return front.opensMoreThanOnce() ? ""
                        : StatCollector.translateToLocalFormatted(
                                "gui.losttales.window.tab.duplicate.once",
                                front.title());
            case FIELD:
            case ICON:
                return front.searchUnavailable();
            default:
                return "";
        }
    }

    static boolean heldByPadlock(Part part, Window window) {
        return part == Part.SPLIT && window != null && window.isLocked();
    }

    private static int glyphTop(Layout laid, int height) {
        return laid.textTop + WindowStyle.centredBoxTop(height);
    }

    public Part partAt(WindowFrame frame, TabRow.Row row,
                double mouseX, double mouseY) {
        Layout laid = frame == null || row == null ? null
                : frame.toolStrip.layout;
        if (laid == null) {
            return null;
        }
        double x = mouseX - row.fractionX;
        double y = mouseY - row.fractionY;
        if (laid.panelWidth > 0 && glyphBox(laid, laid.panelX,
                laid.panelWidth, laid.panelHeight).contains(x, y)) {
            return Part.PANEL;
        }
        if (optionIndexAt(laid, x, y) >= 0) {
            return Part.OPTION;
        }
        if (laid.overflowX >= 0 && glyphBox(laid, laid.overflowX,
                OVERFLOW_WIDTH, OVERFLOW_HEIGHT).contains(x, y)) {
            return Part.OVERFLOW;
        }
        if (glyphBox(laid, laid.settingsX, COG_WIDTH, COG_HEIGHT)
                .contains(x, y)) {
            return Part.SETTINGS;
        }
        if (glyphBox(laid, laid.splitX, SPLIT_WIDTH, SPLIT_HEIGHT)
                .contains(x, y)) {
            return Part.SPLIT;
        }
        if (glyphBox(laid, laid.duplicateX, DUPLICATE_WIDTH, DUPLICATE_HEIGHT)
                .contains(x, y)) {
            return Part.DUPLICATE;
        }
        if (glyphBox(laid, laid.viewX, VIEW_WIDTH, VIEW_HEIGHT).contains(x, y)) {
            return Part.BORDERLESS;
        }
        if (laid.hasMembers && glyphBox(laid, laid.membersX, MEMBERS_WIDTH,
                MEMBERS_HEIGHT).contains(x, y)) {
            return Part.MEMBERS_TOGGLE;
        }
        if (glyphBox(laid, laid.helpX, HELP_WIDTH, HELP_HEIGHT).contains(x, y)) {
            return Part.HELP;
        }
        if (!laid.hasWell) {
            return null;
        }
        if (laid.walking) {
            if (glyphBox(laid, laid.nextX, LostTalesUiSheet.CHEVRON_1.getWidth(),
                    LostTalesUiSheet.CHEVRON_1.getHeight()).contains(x, y)) {
                return Part.NEXT;
            }
            if (glyphBox(laid, laid.previousX,
                    LostTalesUiSheet.CHEVRON_5.getWidth(),
                    LostTalesUiSheet.CHEVRON_5.getHeight()).contains(x, y)) {
                return Part.PREVIOUS;
            }
        }
        if (!LostTalesUiHitBox.contains(x, y, laid.wellLeft, laid.wellTop,
                laid.wellRight - laid.wellLeft, WELL_HEIGHT)) {
            return null;
        }
        return x >= laid.iconSlotLeft - SLACK ? Part.ICON : Part.FIELD;
    }

    public PageOption optionAt(WindowFrame frame, TabRow.Row row,
                               double mouseX, double mouseY) {
        Layout laid = frame == null || row == null ? null
                : frame.toolStrip.layout;
        if (laid == null) {
            return null;
        }
        int index = optionIndexAt(laid, mouseX - row.fractionX,
                mouseY - row.fractionY);
        return index < 0 ? null : laid.options[index];
    }

    private static int optionIndexAt(Layout laid, double x, double y) {
        for (int index = 0; index < laid.options.length; index++) {
            OptionGlyph glyph = laid.options[index].glyph;
            if (glyphBox(laid, laid.optionX[index], glyph.width(),
                    glyph.height()).contains(x, y)) {
                return index;
            }
        }
        return -1;
    }

    private static LostTalesUiHitBox glyphBox(Layout laid, int x, int width,
                                              int height) {
        return new LostTalesUiHitBox(x, glyphTop(laid, height), width, height)
                .grown(SLACK);
    }

    public void clickField(TabRow.Row row, double mouseX, double mouseY) {
        if (this.field != null && row != null) {
            this.field.mouseClicked((int) Math.floor(mouseX - row.fractionX),
                    (int) Math.floor(mouseY - row.fractionY), 0);
        }
    }

    public static String tipFor(Part part, Window window) {
        if (part == null) {
            return "";
        }
        WindowPage front = window == null ? null : window.getActiveTab();
        if (front == null) {
            return "";
        }
        if (greyedWhy(part, window).length() > 0
                || heldByPadlock(part, window)) {
            return "";
        }
        switch (part) {
            case PANEL: {
                Panel panel = front.panel();
                return panel == null ? ""
                        : StatCollector.translateToLocal(
                                front.isPanelOut()
                                        ? panel.hideKey : panel.showKey);
            }
            case OPTION:
                return "";
            case OVERFLOW:
                return StatCollector.translateToLocal(
                        "gui.losttales.window.option.more");
            case SETTINGS:
                return StatCollector.translateToLocal(
                        front.settingsPlace().titleKey);
            case SPLIT:
                return StatCollector.translateToLocal(
                        "gui.losttales.window.split.title");
            case DUPLICATE:
                return StatCollector.translateToLocal(
                        "gui.losttales.window.tab.duplicate");
            case HELP:
                return StatCollector.translateToLocal(
                        "gui.losttales.window.help");
            case MEMBERS_TOGGLE:
                return StatCollector.translateToLocal(
                        front.isMemberListOut()
                                ? "gui.losttales.window.members.hide"
                                : "gui.losttales.window.members.show");
            case BORDERLESS:
                return StatCollector.translateToLocal(
                        "gui.losttales.window.borderless.enter");
            case ICON:
                return WindowSearch.wordsIn(window.getId()).length() > 0
                        ? StatCollector.translateToLocal(
                                "gui.losttales.window.search.close")
                        : "";
            case PREVIOUS:
                return StatCollector.translateToLocal(
                        "gui.losttales.window.search.previous");
            case NEXT:
                return StatCollector.translateToLocal(
                        "gui.losttales.window.search.next");
            default:
                return "";
        }
    }
}
