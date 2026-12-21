package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.client.window.PointerRegions;
import com.ninuna.losttales.client.window.PointerTip;
import com.ninuna.losttales.client.window.SubWindow;
import com.ninuna.losttales.client.window.SubWindowContent;
import com.ninuna.losttales.client.window.TabIcons;
import com.ninuna.losttales.client.window.WheelStep;
import com.ninuna.losttales.client.window.WindowHover;
import com.ninuna.losttales.client.window.WindowLists;
import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.style.LostTalesUiCaret;
import com.ninuna.losttales.gui.style.LostTalesUiButton;
import com.ninuna.losttales.gui.style.LostTalesUiButtonMotion;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiTheme;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.client.motion.MotionIds;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.StatCollector;

abstract class ChatPickerPanel extends SubWindowContent {
    private final LostTalesUiButtonMotion buttonMotion =
            new LostTalesUiButtonMotion(
                    LostTalesUiButtonMotion.Character.LIFT);
    static final int BUTTON_SIZE = 12;
    private static final int SQUARE_INSET = (BUTTON_SIZE - TabIcons.SIZE) / 2;
    static final int BUTTON_MARGIN = WindowStyle.BUTTON_GAP - 2 * SQUARE_INSET;
    private static final int EDGE_MARGIN = WindowStyle.EDGE_GAP - SQUARE_INSET;
    static final int SEND_ROOM = 2 * EDGE_MARGIN + WindowStyle.DIVIDER_WIDTH;
    static final int BUTTON_ANCHOR_OFFSET = 14;
    private static final int PADDING_X = MenuWindow.PADDING_X;
    private static final int PADDING_Y = MenuWindow.PADDING_Y;
    private static final int SEARCH_LINE = 9;
    private static final int SEARCH_ICON_RUN =
            LostTalesUiSheet.SEARCH.getWidth() + TabIcons.GAP;
    static final int ICON_LEFT = PADDING_X;
    static final int LABEL_LEFT = PADDING_X + TabIcons.SLOT + TabIcons.GAP;
    static final int PANEL_BOTTOM_MARGIN = BUTTON_ANCHOR_OFFSET + 3;
    private static int searchHeight() {
        return MenuWindow.rowHeight() + 1;
    }

    private static int labelHeight() {
        return MenuWindow.rowHeight();
    }

    private static int frameHeight() {
        return PADDING_Y + searchHeight() + PADDING_Y;
    }
    private static final Set<String> COLLAPSED = new HashSet<String>();

    private static final double SCROLL_SNAP_PIXELS = 0.5D;

    private boolean shown;
    private ChatInputField searchField;
    private int buttonIndex;
    private Entry hoveredEntry;
    private int drawnCell;
    private int scroll;
    private double renderedScroll;
    private long scrollNanos;

    void setButtonIndex(int buttonIndex) {
        this.buttonIndex = Math.max(0, buttonIndex);
    }

    boolean isOpen() {
        return this.shown;
    }

    @Override
    public void opened() {
        this.shown = true;
    }

    @Override
    public void closed() {
        this.shown = false;
        this.scroll = 0;
        this.renderedScroll = 0.0D;
        if (this.searchField != null) {
            this.searchField.setText("");
        }
        releaseKeys();
    }

    @Override
    public boolean holdsKeys() {
        return this.shown && this.searchField != null
                && this.searchField.isFocused();
    }

    @Override
    public boolean needsInputBar() {
        return true;
    }

    @Override
    public boolean keyTyped(char typedChar, int keyCode) {
        if (!holdsKeys()) {
            return false;
        }
        this.searchField.textboxKeyTyped(typedChar, keyCode);
        return true;
    }

    Entry firstFound() {
        if (!this.shown || searchQuery().length() == 0) {
            return null;
        }
        for (Section section : buildSections(searchQuery())) {
            if (!section.entries.isEmpty()) {
                return section.entries.get(0);
            }
        }
        return null;
    }

    @Override
    public void releaseKeys() {
        if (this.searchField != null) {
            this.searchField.setFocused(false);
        }
    }

    @Override
    public void scrollBy(int lines) {
        this.scroll = Math.max(0,
                this.scroll + WheelStep.pixels(lines, MenuWindow.rowHeight()));
    }

    private void advanceScrollEasing() {
        long now = System.nanoTime();
        double elapsed = (now - this.scrollNanos) / 1.0E9D;
        this.scrollNanos = now;
        if (Math.abs(this.scroll - this.renderedScroll)
                <= SCROLL_SNAP_PIXELS) {
            this.renderedScroll = this.scroll;
            return;
        }
        this.renderedScroll = Motions.followTravel(MotionIds.WINDOW_SCROLL,
                this.renderedScroll, this.scroll, elapsed);
    }

    int buttonLeft(int anchorRight) {
        return slotLeft(anchorRight, this.buttonIndex);
    }

    static int slotLeft(int barRight, int index) {
        int left = barRight - EDGE_MARGIN - BUTTON_SIZE;
        if (index > 0) {
            left -= SEND_ROOM + BUTTON_SIZE
                    + (index - 1) * (BUTTON_SIZE + BUTTON_MARGIN);
        }
        return left;
    }

    static int buttonTop(int anchorY) {
        return anchorY - BUTTON_ANCHOR_OFFSET;
    }

    boolean isInsideButton(double mouseX, double mouseY,
                           int anchorRight, int anchorY) {
        int left = buttonLeft(anchorRight);
        int top = buttonTop(anchorY);
        return LostTalesUiHitBox.contains(mouseX, mouseY, left, top, BUTTON_SIZE,
                BUTTON_SIZE);
    }

    void drawRestingButton(int anchorRight, int anchorY) {
        int left = buttonLeft(anchorRight);
        int top = buttonTop(anchorY);
        LostTalesUiSheet glyph = buttonGlyph();
        LostTalesUiSheet.drawPairWithShadow(glyph, buttonGlyphLit(), 0.0F,
                left + (BUTTON_SIZE - glyph.getWidth()) / 2,
                top + (BUTTON_SIZE - glyph.getHeight()) / 2,
                ChatInputBar.faded(255));
    }

    void drawButton(PointerRegions regions, int anchorRight,
                    int anchorY, double pointerX, double pointerY) {
        int left = buttonLeft(anchorRight);
        int top = buttonTop(anchorY);
        boolean inside = isInsideButton(pointerX, pointerY, anchorRight,
                anchorY);
        boolean lifted = this.shown || inside;
        this.buttonMotion.advance(System.nanoTime(), lifted, lifted,
                inside && org.lwjgl.input.Mouse.isButtonDown(0));
        LostTalesUiSheet glyph = buttonGlyph();
        LostTalesUiButton.drawGlyph(glyph, buttonGlyphLit(),
                this.buttonMotion, left + (BUTTON_SIZE - glyph.getWidth()) / 2,
                top + (BUTTON_SIZE - glyph.getHeight()) / 2,
                ChatInputBar.faded(255));
        regions.add(left, top, left + BUTTON_SIZE, top + BUTTON_SIZE);
    }

    LostTalesUiHitBox firstContentBox(int anchorRight, int anchorY) {
        int width = naturalWidth();
        int height = Math.min(naturalHeight(width),
                Math.max(minHeight(), anchorY - PANEL_BOTTOM_MARGIN
                        - SubWindow.STRIP_HEIGHT - 2));
        return new LostTalesUiHitBox(anchorRight - width - EDGE_MARGIN,
                anchorY - PANEL_BOTTOM_MARGIN - height, width, height);
    }

    @Override
    public LostTalesUiSheet stripIcon() {
        return buttonGlyph();
    }

    @Override
    public int naturalWidth() {
        return naturalColumns() * cellWidth() + PADDING_X * 2;
    }

    @Override
    public int naturalHeight(int width) {
        int columns = columnsFor(width);
        int body = 0;
        for (Section section : buildSections(searchQuery())) {
            if (section.label != null) {
                body += labelHeight();
                if (section.collapsible
                        && isCollapsed(collapseKey(section.label))) {
                    continue;
                }
            }
            body += rowsOf(section, columns) * cellHeight();
        }
        return Math.max(minHeight(), Math.min(frameHeight() + body,
                screenCapHeight()));
    }

    @Override
    public int minWidth() {
        return stretchesCells() ? MIN_LIST_WIDTH
                : MIN_GRID_COLUMNS * cellWidth() + PADDING_X * 2;
    }

    @Override
    public int minHeight() {
        return frameHeight() + labelHeight() + cellHeight();
    }

    private static final int MIN_LIST_WIDTH = 80;
    private static final int MIN_GRID_COLUMNS = 3;

    private int columnsFor(int width) {
        return stretchesCells() ? 1
                : Math.max(1, (width - PADDING_X * 2) / cellWidth());
    }

    private int cellWidthFor(int width) {
        return stretchesCells() ? Math.max(1, width) : cellWidth();
    }

    @Override
    public ChatHover hoverAt(LostTalesUiHitBox box, double x, double y) {
        Layout layout = buildLayout(box);
        Cell cell = cellAt(layout, x, y);
        ChatHover hover = new ChatHover(cell != null
                ? ChatHover.Kind.PICKER_CELL
                : labelAt(layout, x, y) != null ? ChatHover.Kind.PICKER_LABEL
                        : ChatHover.Kind.PICKER);
        hover.picker = this;
        hover.pickerEntry = cell == null ? null : cell.entry;
        return hover;
    }

    boolean mouseClicked(LostTalesUiHitBox box, int mouseX, int mouseY,
                         double pointerX, double pointerY, int button) {
        Layout layout = buildLayout(box);
        if (this.searchField != null) {
            positionSearchField(layout);
            this.searchField.mouseClicked(mouseX, mouseY, button);
        }
        if (button != 0) {
            return false;
        }
        String key = labelAt(layout, pointerX, pointerY);
        if (key == null) {
            return false;
        }
        toggleCollapsed(key);
        return true;
    }

    private String labelAt(Layout layout, double x, double y) {
        for (Label label : layout.labels) {
            if (label.collapsible && x >= layout.left
                    && x < layout.left + layout.width
                    && y >= label.y && y < label.y + labelHeight()
                    && layout.showsRow(label.y, labelHeight())) {
                return label.key;
            }
        }
        return null;
    }

    Entry entryAt(LostTalesUiHitBox box, double x, double y) {
        Cell cell = cellAt(buildLayout(box), x, y);
        return cell == null ? null : cell.entry;
    }

    private Cell cellAt(Layout layout, double x, double y) {
        for (Cell cell : layout.cells) {
            if (cellContains(layout, cell, x, y)) {
                return cell;
            }
        }
        return null;
    }

    private boolean cellContains(Layout layout, Cell cell, double x,
                                 double y) {
        return x >= cell.x && x < cell.x + layout.cellWidth
                && y >= cell.y && y < cell.y + cellHeight()
                && y >= layout.bodyTop && y < layout.bodyBottom
                && layout.showsRow(cell.y, cellHeight());
    }

    @Override
    public void draw(Minecraft minecraft, LostTalesUiHitBox box, double clipX,
              double clipY, double pointerX, double pointerY, int alpha,
              int surfaceAlpha) {
        this.hoveredEntry = null;
        FontRenderer font = minecraft.fontRenderer;
        ensureSearchField(font);
        advanceScrollEasing();
        Layout layout = buildLayout(box);
        positionSearchField(layout);
        Cell lit = cellAt(layout, pointerX, pointerY);
        this.hoveredEntry = lit == null ? null : lit.entry;
        if (lit != null) {
            WindowLists.drawLitRow(layout.left, layout.left + layout.width,
                    lit.x, Math.max(layout.bodyTop, lit.y),
                    lit.x + layout.cellWidth,
                    Math.min(layout.bodyBottom, lit.y + cellHeight()),
                    surfaceAlpha);
        }
        String litLabel = labelAt(layout, pointerX, pointerY);
        drawSearchRow(font, layout, alpha);
        boolean clipped = beginClip(minecraft,
                layout.left + clipX - box.left,
                layout.bodyTop + clipY - box.top, layout.width,
                Math.max(0, layout.bodyBottom - layout.bodyTop));
        try {
            LostTalesUiInk.beginContent();
            for (Label label : layout.labels) {
                if (!layout.showsRow(label.y, labelHeight())) {
                    continue;
                }
                String glyph = label.collapsible
                        ? (isCollapsed(label.key) ? "+ " : "- ") : "";
                boolean litHeading = label.collapsible
                        && label.key.equals(litLabel);
                int right = layout.left + layout.width - PADDING_X;
                WindowLists.drawHeading(font, glyph + label.text, label.x,
                        label.x, right, right, label.y, labelHeight(),
                        litHeading, alpha, this, label.key, litHeading);
            }
            for (int index = 0; index < layout.cells.size(); index++) {
                Cell cell = layout.cells.get(index);
                if (!layout.showsRow(cell.y, cellHeight())) {
                    continue;
                }
                this.drawnCell = index;
                drawEntry(minecraft, cell.entry, cell.x, cell.y,
                        layout.cellWidth, alpha, cell == lit);
            }
        } finally {
            endClip(clipped);
        }
        WindowLists.drawScroll(layout.left, layout.bodyTop,
                layout.left + layout.width, layout.top + layout.height,
                layout.bodyTop, layout.bodyBottom, this.renderedScroll,
                layout.maxScroll, alpha);
    }

    private void drawSearchRow(FontRenderer font, Layout layout, int alpha) {
        Gui.drawRect(layout.left + PADDING_X, layout.bodyTop - 1,
                layout.left + layout.width - PADDING_X, layout.bodyTop,
                LostTalesUiInk.argb(
                        LostTalesUiTheme.secondaryRgb(),
                        Math.min(alpha, 0xA0)));
        LostTalesUiInk.beginContent();
        LostTalesUiSheet.SEARCH.drawWithShadow(layout.left + PADDING_X,
                layout.searchY + WindowStyle.centredBoxTop(
                        LostTalesUiSheet.SEARCH.getHeight()), alpha);
        if (this.searchField == null) {
            return;
        }
        if (this.searchField.getText().length() == 0) {
            int x = this.searchField.xPosition + LostTalesUiCaret.WIDTH
                    + 1;
            LostTalesUiCutName.drawText(font, "§o" + StatCollector
                            .translateToLocal("gui.losttales.chat.share.search"),
                    x, layout.searchY, this.searchField.xPosition
                            + this.searchField.getWidth() - x,
                    LostTalesChatVisualStyle.asideRgb(), alpha);
        }
        this.searchField.drawTextBox();
    }

    @Override
    public PointerTip tip(FontRenderer font) {
        Entry entry = this.hoveredEntry;
        return entry == null ? null : PointerTip.of(font, tooltip(entry));
    }

    private void ensureSearchField(FontRenderer font) {
        if (this.searchField == null && font != null) {
            this.searchField = new ChatInputField(font, 0, 0, 10,
                    SEARCH_LINE).plainText();
            this.searchField.setMaxStringLength(32);
            this.searchField.setEnableBackgroundDrawing(false);
            this.searchField.setTextColor(LostTalesUiInk.IVORY);
        }
    }

    private void positionSearchField(Layout layout) {
        if (this.searchField != null) {
            this.searchField.xPosition = layout.left + PADDING_X
                    + SEARCH_ICON_RUN;
            this.searchField.yPosition = layout.searchY;
            this.searchField.width = Math.max(1, layout.width - PADDING_X * 2
                    - LostTalesUiCaret.WIDTH - SEARCH_ICON_RUN);
            this.searchField.height = SEARCH_LINE;
        }
    }

    String searchQuery() {
        return this.searchField == null ? ""
                : this.searchField.getText().trim()
                        .toLowerCase(Locale.ROOT);
    }

    private String collapseKey(String label) {
        return getClass().getSimpleName() + ':' + label;
    }

    private boolean isCollapsed(String key) {
        return COLLAPSED.contains(key);
    }

    private void toggleCollapsed(String key) {
        if (!COLLAPSED.remove(key)) {
            COLLAPSED.add(key);
        }
    }

    private Layout buildLayout(LostTalesUiHitBox box) {
        Layout layout = new Layout();
        layout.left = (int)Math.floor(box.left);
        layout.top = (int)Math.floor(box.top);
        layout.width = (int)Math.floor(box.width);
        layout.height = (int)Math.floor(box.height);
        int columns = columnsFor(layout.width);
        layout.cellWidth = cellWidthFor(layout.width);
        List<Section> sections = buildSections(searchQuery());
        int bodyHeight = 0;
        for (Section section : sections) {
            if (section.label != null) {
                bodyHeight += labelHeight();
                if (section.collapsible
                        && isCollapsed(collapseKey(section.label))) {
                    continue;
                }
            }
            bodyHeight += rowsOf(section, columns) * cellHeight();
        }
        layout.searchY = layout.top + PADDING_Y + LostTalesUiInk.centredStart(
                searchHeight() - 1, LostTalesUiInk.CAP_HEIGHT);
        layout.bodyTop = layout.top + PADDING_Y + searchHeight();
        layout.bodyBottom = layout.top + layout.height - PADDING_Y;
        layout.maxScroll = Math.max(0,
                bodyHeight - (layout.bodyBottom - layout.bodyTop));
        this.scroll = Math.max(0, Math.min(layout.maxScroll, this.scroll));
        this.renderedScroll = Math.max(0.0D,
                Math.min(layout.maxScroll, this.renderedScroll));

        int cursorY = layout.bodyTop - (int)Math.round(this.renderedScroll);
        for (Section section : sections) {
            if (section.label != null) {
                layout.labels.add(new Label(section.label,
                        collapseKey(section.label), section.collapsible,
                        layout.left + PADDING_X, cursorY));
                cursorY += labelHeight();
                if (section.collapsible
                        && isCollapsed(collapseKey(section.label))) {
                    continue;
                }
            }
            for (int index = 0; index < section.entries.size(); index++) {
                layout.cells.add(new Cell(section.entries.get(index),
                        layout.left + (stretchesCells() ? 0 : PADDING_X)
                                + (index % columns) * layout.cellWidth,
                        cursorY + (index / columns) * cellHeight()));
            }
            cursorY += rowsOf(section, columns) * cellHeight();
        }
        return layout;
    }

    private static int rowsOf(Section section, int columns) {
        if (section.entries.isEmpty()) {
            return section.label == null ? 1 : 0;
        }
        return (section.entries.size() + columns - 1) / columns;
    }

    private static int screenCapHeight() {
        try {
            Minecraft minecraft = Minecraft.getMinecraft();
            ScaledResolution resolution = new ScaledResolution(minecraft,
                    minecraft.displayWidth, minecraft.displayHeight);
            return resolution.getScaledHeight() / 2;
        } catch (RuntimeException unavailable) {
            return 120;
        }
    }

    abstract int naturalColumns();

    boolean stretchesCells() {
        return false;
    }

    abstract int cellWidth();

    abstract int cellHeight();

    abstract List<Section> buildSections(String query);

    abstract void drawEntry(Minecraft minecraft, Entry entry, int x, int y,
                            int width, int alpha, boolean hovered);

    void drawName(FontRenderer font, String name, int x, int y, int room,
                  int alpha, boolean hovered) {
        LostTalesUiCutName.drawText(font, name, x, y, room,
                LostTalesUiInk.IVORY, alpha, this,
                Integer.valueOf(this.drawnCell), hovered);
    }

    abstract String tooltip(Entry entry);

    abstract String insertionText(Entry entry);

    abstract LostTalesUiSheet buttonGlyph();

    abstract LostTalesUiSheet buttonGlyphLit();

    static final class Section {
        final String label;
        final boolean collapsible;
        final List<Entry> entries;

        Section(String label, boolean collapsible, List<Entry> entries) {
            this.label = label;
            this.collapsible = collapsible;
            this.entries = entries == null
                    ? Collections.<Entry>emptyList() : entries;
        }
    }

    static final class Entry {
        final Object value;

        Entry(Object value) {
            this.value = value;
        }
    }

    private static final class Cell {
        final Entry entry;
        final int x;
        final int y;

        Cell(Entry entry, int x, int y) {
            this.entry = entry;
            this.x = x;
            this.y = y;
        }
    }

    private static final class Label {
        final String text;
        final String key;
        final boolean collapsible;
        final int x;
        final int y;

        Label(String text, String key, boolean collapsible, int x, int y) {
            this.text = text;
            this.key = key;
            this.collapsible = collapsible;
            this.x = x;
            this.y = y;
        }
    }

    private static final class Layout {
        final List<Cell> cells = new ArrayList<Cell>();
        final List<Label> labels = new ArrayList<Label>();
        int left;
        int top;
        int width;
        int height;
        int cellWidth;
        int searchY;
        int bodyTop;
        int bodyBottom;
        int maxScroll;

        boolean showsRow(int y, int rowHeight) {
            return y + rowHeight > this.bodyTop && y < this.bodyBottom;
        }
    }
}
