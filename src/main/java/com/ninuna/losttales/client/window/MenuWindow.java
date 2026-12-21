package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.input.LostTalesInputBinding;
import com.ninuna.losttales.client.input.LostTalesInputIconRenderer;
import com.ninuna.losttales.client.input.LostTalesKeyPress;
import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesDisplayPixels;
import com.ninuna.losttales.gui.style.LostTalesUiButton;
import com.ninuna.losttales.gui.style.LostTalesUiButtonMotion;
import com.ninuna.losttales.gui.style.LostTalesUiCaret;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiFading;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.util.StatCollector;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

public final class MenuWindow extends SubWindowContent {
    public static final int ROW_HEIGHT = 11;
    public static final int PADDING_X = WindowStyle.EDGE_GAP;
    public static final int PADDING_Y = 3;
    private static final int MIN_WIDTH = 56;
    public static final int MAX_VISIBLE_ROWS = 12;
    static final int SEPARATOR_HEIGHT = WindowLists.SEPARATOR_HEIGHT;
    private static final int NOTE_WIDTH = 220;
    public static final int NOTE_LINE = 10;
    public static final int NOTE_PADDING = 2;
    public static final int MAX_FILTER_LENGTH = 48;
    private static final int KEY_GAP = 2;
    private static final int[] NO_KEYS = new int[0];
    private static final Object[] NO_PARTS = new Object[0];
    public static final int VALUE_GAP = 8;
    private static final int SWATCH_WIDTH = 1;
    private static final int SWATCH_GAP = 4;
    private static final int CHIP_WIDTH = 7;
    public static final String PART_LESS = "less";
    public static final String PART_VALUE = "value";
    public static final String PART_MORE = "more";
    public static final int STEPPER_CELL = 9;
    private static final LostTalesUiSheet LESS = LostTalesUiSheet.TOGGLE_5;
    private static final LostTalesUiSheet LESS_LIT = LostTalesUiSheet.TOGGLE_5_HOVER;
    private static final LostTalesUiSheet MORE = LostTalesUiSheet.TOGGLE_1;
    private static final LostTalesUiSheet MORE_LIT = LostTalesUiSheet.TOGGLE_1_HOVER;
    private static final String[] NO_WORDS = new String[0];
    private static final String OPEN_SIGN = "- ";

    public interface Picture {
        void draw(Minecraft minecraft, float iconX, float labelTop,
                  int alpha);
    }

    public interface FieldFilter {
        boolean accepts(String text);
    }

    public interface Label {
        int width(FontRenderer font, String text);

        void draw(Minecraft minecraft, FontRenderer font, String text,
                  String style, int x, int y, int rgb, int alpha);
    }

    public interface Owner {
        void take(MenuWindow menu, Entry entry, String part, boolean back);

        void keyTyped(MenuWindow menu, LostTalesKeyPress press);
    }

    public static final class Entry {
        public final String id;
        public final String label;
        public final boolean header;
        boolean foldable;
        boolean folded;
        int depth;
        public final boolean passive;
        public final boolean dim;
        public final int color;
        boolean chip;
        public final WindowPage icon;
        Picture picture;
        LostTalesUiSheet sprite;
        LostTalesUiSheet litSprite;
        boolean chosen;
        Label labelStyle;
        public int labelColor = -1;
        public String unavailable = "";
        boolean held;
        public String value = "";
        int valueChip = -1;
        Picture valuePicture;
        int valuePictureWidth;
        public Object[] keys = NO_PARTS;
        public boolean group;
        public boolean separator;
        public boolean note;
        boolean stepper;
        boolean canLess;
        boolean canMore;
        String stepperTip = "";
        String[] stepperWidest = NO_WORDS;
        String tip = "";
        int valueColor = -1;

        public Entry(String id, String label) {
            this(id, label, false, false, false, -1, null);
        }

        public Entry withValue(String value) {
            this.value = value == null ? "" : value;
            return this;
        }

        public Entry withValueChip(int rgb) {
            this.valueChip = rgb;
            return this;
        }

        public Entry withValuePicture(Picture picture, int width) {
            this.valuePicture = picture;
            this.valuePictureWidth = picture == null ? 0 : Math.max(0, width);
            return this;
        }

        public Entry withKeys(Object... keys) {
            this.keys = keys == null ? NO_PARTS : keys;
            return this;
        }

        public Entry unavailable(String reason) {
            this.unavailable = reason == null ? "" : reason;
            return this;
        }

        public Entry held() {
            this.held = true;
            return this;
        }

        public Entry withStepper(boolean less, boolean more, String tip,
                                 String... widest) {
            this.stepper = true;
            this.canLess = less;
            this.canMore = more;
            this.stepperTip = tip == null ? "" : tip;
            this.stepperWidest = widest == null ? NO_WORDS : widest;
            return this;
        }

        public Entry withTip(String words) {
            this.tip = words == null ? "" : words;
            return this;
        }

        public Entry withValueColor(int rgb) {
            this.valueColor = rgb;
            return this;
        }

        public Entry withLabelColor(int color) {
            this.labelColor = color;
            return this;
        }

        public Entry asChip() {
            this.chip = true;
            return this;
        }

        public Entry withLabel(Label style) {
            this.labelStyle = style;
            return this;
        }

        public Entry(String id, String label, boolean dim, int color,
                     WindowPage icon) {
            this(id, label, false, false, dim, color, icon);
        }

        private Entry(String id, String label, boolean header,
                      boolean passive, boolean dim, int color, WindowPage icon) {
            this.id = id;
            this.label = label == null ? "" : label;
            this.header = header;
            this.passive = passive;
            this.dim = dim;
            this.color = color;
            this.icon = icon;
        }

        public static Entry header(String label) {
            return new Entry("", label, true, false, false, -1, null);
        }

        public static Entry fold(String id, String label, boolean folded,
                                 int depth) {
            Entry entry = new Entry(id, label, true, false, false, -1, null);
            entry.foldable = true;
            entry.folded = folded;
            entry.depth = Math.max(0, depth);
            return entry;
        }

        public static Entry passive(String label) {
            return new Entry("", label, false, true, false, -1, null);
        }

        public static Entry separator() {
            Entry entry = new Entry("", "", false, true, false, -1, null);
            entry.separator = true;
            return entry;
        }

        public static Entry note(String text) {
            Entry entry = new Entry("", text, false, true, false, -1, null);
            entry.note = true;
            return entry;
        }

        public static Entry group(String label, WindowPage icon, int rgb) {
            Entry entry = new Entry("", label, false, true, false, -1, icon);
            entry.group = true;
            entry.labelColor = rgb;
            return entry;
        }

        public Entry chosen(boolean on) {
            this.chosen = on;
            return this;
        }

        public Entry withPicture(Picture drawn) {
            this.picture = drawn;
            return this;
        }

        public Entry withSprite(LostTalesUiSheet sprite,
                                LostTalesUiSheet litSprite, boolean chosen) {
            this.sprite = sprite;
            this.litSprite = litSprite;
            this.chosen = chosen;
            return this;
        }

        Entry renamed(String newId) {
            Entry copy = new Entry(newId, this.label, this.header,
                    this.passive, this.dim, this.color, this.icon);
            copy.chip = this.chip;
            copy.picture = this.picture;
            copy.sprite = this.sprite;
            copy.litSprite = this.litSprite;
            copy.chosen = this.chosen;
            copy.labelStyle = this.labelStyle;
            copy.labelColor = this.labelColor;
            copy.unavailable = this.unavailable;
            copy.held = this.held;
            copy.value = this.value;
            copy.valueChip = this.valueChip;
            copy.valuePicture = this.valuePicture;
            copy.valuePictureWidth = this.valuePictureWidth;
            copy.keys = this.keys;
            copy.group = this.group;
            copy.separator = this.separator;
            copy.note = this.note;
            copy.stepper = this.stepper;
            copy.canLess = this.canLess;
            copy.canMore = this.canMore;
            copy.stepperTip = this.stepperTip;
            copy.stepperWidest = this.stepperWidest;
            copy.tip = this.tip;
            copy.valueColor = this.valueColor;
            copy.foldable = this.foldable;
            copy.folded = this.folded;
            copy.depth = this.depth;
            return copy;
        }

        public boolean isTakeable() {
            return (!this.header || this.foldable) && !this.passive
                    && !this.held && this.unavailable.length() == 0;
        }

        String headerPrefix() {
            return !this.foldable ? "" : this.folded ? "+ " : OPEN_SIGN;
        }

        int headerIndent(FontRenderer font) {
            return this.depth * font.getStringWidth(OPEN_SIGN);
        }
    }


    private static final class Layout {
        final int left;
        final int top;
        final int width;
        final int height;
        final int rowsTop;
        final int rowsBottom;

        Layout(LostTalesUiHitBox box, int fieldHeight) {
            this.left = (int)Math.floor(box.left);
            this.top = (int)Math.floor(box.top);
            this.width = (int)Math.floor(box.width);
            this.height = (int)Math.floor(box.height);
            this.rowsTop = this.top + PADDING_Y + fieldHeight;
            this.rowsBottom = Math.max(this.rowsTop,
                    this.top + this.height - PADDING_Y);
        }

        int band() {
            return this.rowsBottom - this.rowsTop;
        }
    }

    public final SubWindowKind kind;
    private Owner owner;
    private Object about;
    private String title = "";
    private LostTalesUiSheet icon;
    private List<Entry> entries = Collections.emptyList();
    private int visibleRows = MAX_VISIBLE_ROWS;
    private int noteWidth = NOTE_WIDTH - PADDING_X * 2;
    private final Map<String, List<String>> noteLines =
            new HashMap<String, List<String>>();
    private int noteLinesWidth = -1;
    private int swatchWidth = SWATCH_WIDTH;
    private int labelX = PADDING_X;
    private double scrollPixels;
    private double renderedScrollPixels;
    private long scrollNanos;
    private boolean revealChosen;
    private GuiTextField field;
    private String filterPrompt = "";
    private LostTalesUiSheet fieldIcon = LostTalesUiSheet.SEARCH;
    private int[] filterHint = NO_KEYS;
    private WindowFields.FieldList fieldList;
    private FieldFilter fieldFilter;
    private int fieldRowLeft;
    private int fieldRowTop;
    private final Map<String, Float> spriteFades = new HashMap<String, Float>();
    private final Map<String, Float> labelFades = new HashMap<String, Float>();
    private long spriteNanos;
    private final Map<String, LostTalesUiButtonMotion> chevrons =
            new HashMap<String, LostTalesUiButtonMotion>();

    MenuWindow(SubWindowKind kind, Owner owner) {
        this.kind = kind;
        this.owner = owner;
    }

    MenuWindow(Owner owner) {
        this(null, owner);
    }

    public Object about() {
        return this.about;
    }

    void setAbout(Object subject) {
        this.about = subject;
    }

    void setOwner(Owner menus) {
        this.owner = menus;
    }

    public void setTitle(String title, LostTalesUiSheet icon) {
        this.title = title == null ? "" : title;
        this.icon = icon;
    }

    public static int rowHeight() {
        return Math.max(ROW_HEIGHT, (int)Math.ceil(
                LostTalesInputIconRenderer.windowHeight()));
    }

    public void setVisibleRows(int rows) {
        this.visibleRows = Math.max(1, rows);
    }

    public void setRows(List<Entry> rows) {
        this.entries = rows == null ? Collections.<Entry>emptyList()
                : new ArrayList<Entry>(rows);
        boolean swatches = false;
        boolean chips = false;
        boolean icons = false;
        for (Entry entry : this.entries) {
            if (entry.group || entry.separator) {
                continue;
            }
            swatches |= entry.color >= 0;
            chips |= entry.color >= 0 && entry.chip;
            icons |= entry.icon != null || entry.picture != null
                    || entry.sprite != null;
        }
        this.swatchWidth = chips ? CHIP_WIDTH : SWATCH_WIDTH;
        this.labelX = PADDING_X + (swatches ? this.swatchWidth + SWATCH_GAP : 0)
                + (icons ? TabIcons.SLOT + TabIcons.GAP : 0);
    }

    public List<Entry> entries() {
        return Collections.unmodifiableList(this.entries);
    }

    void restart() {
        this.scrollPixels = 0.0D;
        this.renderedScrollPixels = 0.0D;
        this.spriteFades.clear();
        this.labelFades.clear();
        this.chevrons.clear();
        this.spriteNanos = 0L;
    }

    public void openField(String prompt, int[] hint, LostTalesUiSheet icon,
                          int limit, boolean showsEmoji) {
        this.field = WindowFields.make(LostTalesUiCaret.HEIGHT,
                Math.max(1, limit), showsEmoji);
        this.field.setFocused(false);
        this.fieldList = WindowFields.listFor(this.field, showsEmoji);
        this.fieldFilter = null;
        this.filterPrompt = prompt == null ? "" : prompt;
        this.filterHint = hint == null ? NO_KEYS : hint;
        this.fieldIcon = icon == null ? LostTalesUiSheet.SEARCH : icon;
    }

    public void closeField() {
        this.field = null;
        this.fieldList = null;
        this.fieldFilter = null;
        this.filterPrompt = "";
        this.filterHint = NO_KEYS;
    }

    public boolean hasField() {
        return this.field != null;
    }

    public String filter() {
        return this.field == null ? "" : this.field.getText();
    }

    public void setFilter(String text) {
        if (this.field == null) {
            return;
        }
        this.field.setText(text == null ? "" : text);
        this.field.setCursorPositionEnd();
    }

    public void setFieldFilter(FieldFilter filter) {
        this.fieldFilter = filter;
    }

    public void selectField() {
        if (this.field != null) {
            this.field.setCursorPositionEnd();
            this.field.setSelectionPos(0);
        }
    }

    boolean edit(LostTalesKeyPress press) {
        if (this.field == null) {
            return false;
        }
        String before = this.field.getText();
        int caret = this.field.getCursorPosition();
        int selection = this.field.getSelectionEnd();
        this.field.textboxKeyTyped(press.character, press.key);
        if (this.fieldFilter != null
                && !this.fieldFilter.accepts(this.field.getText())) {
            this.field.setText(before);
            this.field.setCursorPosition(caret);
            this.field.setSelectionPos(selection);
        }
        refreshList();
        return !before.equals(this.field.getText());
    }

    private void refreshList() {
        if (this.fieldList != null && this.field != null) {
            this.fieldList.update(this.field);
        }
    }

    boolean serveList(LostTalesKeyPress press) {
        refreshList();
        return this.fieldList != null && this.fieldList.isActive()
                && this.fieldList.serve(this.field, press);
    }

    @Override
    public boolean dismissPopup() {
        refreshList();
        if (this.fieldList == null || !this.fieldList.isActive()) {
            return false;
        }
        this.fieldList.dismiss();
        return true;
    }

    @Override
    public void drawPopups(Minecraft minecraft, PointerRegions regions,
                    double pointerX, double pointerY) {
        refreshList();
        if (this.fieldList != null && this.fieldList.isActive()) {
            this.fieldList.draw(minecraft, regions, this.fieldRowLeft,
                    this.fieldRowTop, pointerX, pointerY);
        }
    }

    @Override
    public WindowHover popupHoverAt(double x, double y) {
        if (this.fieldList == null || !this.fieldList.isActive()) {
            return null;
        }
        int row = this.fieldList.rowAt(x, y, this.fieldRowLeft,
                this.fieldRowTop);
        if (row < -1) {
            return null;
        }
        WindowHover hover = new WindowHover(WindowHover.Kind.SUB_WINDOW);
        hover.listRow = row;
        hover.acts = row >= 0;
        return hover;
    }

    private boolean pressField(double x, double y) {
        if (this.field == null || !this.field.isFocused()
                || !LostTalesUiHitBox.contains(x, y, this.field.xPosition,
                        this.field.yPosition - 2, this.field.width,
                        WindowStyle.LINE_HEIGHT)) {
            return false;
        }
        this.field.mouseClicked((int)Math.floor(x), this.field.yPosition, 0);
        return true;
    }

    @Override
    public boolean pressed(WindowHover hover, double x, double y,
                           int button) {
        if (hover.listRow >= 0) {
            if (button == 0 && this.fieldList != null) {
                this.fieldList.take(this.field, hover.listRow);
                refreshList();
            }
            return true;
        }
        if (hover.menuEntry != null) {
            if (button == 0 || button == 1) {
                this.owner.take(this, hover.menuEntry, hover.part,
                        button == 1);
            }
            return true;
        }
        if (button == 0) {
            pressField(x, y);
        }
        return true;
    }

    @Override
    public boolean keyTyped(char typedChar, int keyCode) {
        this.owner.keyTyped(this, LostTalesKeyPress.read(typedChar, keyCode));
        return true;
    }

    @Override
    public String stripTitle() {
        return this.title.length() == 0 ? null : this.title;
    }

    @Override
    public LostTalesUiSheet stripIcon() {
        return this.icon;
    }

    @Override
    public int naturalWidth() {
        Minecraft minecraft = Minecraft.getMinecraft();
        FontRenderer font = minecraft.fontRenderer;
        int widest = MIN_WIDTH;
        for (Entry entry : this.entries) {
            widest = Math.max(widest, rowWidth(minecraft, font, entry));
        }
        if (this.field != null) {
            widest = Math.max(widest, PADDING_X + fieldIconRun()
                    + LostTalesUiCaret.WIDTH + 1
                    + font.getStringWidth(this.filterPrompt)
                    + SWATCH_GAP + (int)Math.ceil(hintWidth(minecraft))
                    + PADDING_X);
        }
        String name = stripTitle();
        if (name == null && this.kind != null) {
            name = this.kind.title();
        }
        return Math.max(widest, SubWindowStrip.widthFor(font,
                name != null ? name : "", this.icon != null));
    }

    private int rowWidth(Minecraft minecraft, FontRenderer font, Entry entry) {
        if (entry.separator) {
            return 0;
        }
        if (entry.note) {
            return PADDING_X + Math.min(font.getStringWidth(entry.label),
                    NOTE_WIDTH - PADDING_X * 2) + PADDING_X;
        }
        int label = entry.labelStyle != null
                ? entry.labelStyle.width(font, entry.label)
                : font.getStringWidth(entry.label);
        if (entry.header) {
            return PADDING_X + entry.headerIndent(font)
                    + font.getStringWidth(entry.headerPrefix())
                    + label + PADDING_X;
        }
        if (entry.group) {
            return PADDING_X + (entry.icon != null
                    ? TabIcons.SLOT + TabIcons.GAP : 0)
                    + label + PADDING_X;
        }
        int value = (int)Math.ceil(valueWidth(minecraft, font, entry));
        return this.labelX + label + (value > 0 ? VALUE_GAP + value : 0)
                + PADDING_X;
    }

    @Override
    public int naturalHeight(int width) {
        wrapNotesTo(width);
        return PADDING_Y * 2 + fieldHeight() + heightOfRows(Math.max(1,
                Math.min(rowCount(), this.visibleRows)));
    }

    private int rowCount() {
        int rows = 0;
        for (Entry entry : this.entries) {
            rows += rowsOf(entry);
        }
        return rows;
    }

    private int rowsOf(Entry entry) {
        if (entry.separator) {
            return 0;
        }
        return entry.note ? Math.max(1, (heightOf(entry) + rowHeight() - 1)
                / rowHeight()) : 1;
    }

    private int heightOf(Entry entry) {
        if (entry.separator) {
            return SEPARATOR_HEIGHT;
        }
        return entry.note ? NOTE_PADDING * 2
                + linesOf(entry).size() * NOTE_LINE : rowHeight();
    }

    private int heightOfRows(int rows) {
        int height = 0;
        int counted = 0;
        for (Entry entry : this.entries) {
            if (counted >= rows) {
                break;
            }
            int of = rowsOf(entry);
            height += counted + of <= rows ? heightOf(entry)
                    : (rows - counted) * rowHeight();
            counted += of;
        }
        return Math.max(rowHeight(), height);
    }

    private void wrapNotesTo(int width) {
        this.noteWidth = Math.max(1, width - PADDING_X * 2);
    }

    private List<String> linesOf(Entry entry) {
        if (this.noteLinesWidth != this.noteWidth) {
            this.noteLines.clear();
            this.noteLinesWidth = this.noteWidth;
        }
        List<String> lines = this.noteLines.get(entry.label);
        if (lines == null) {
            lines = new ArrayList<String>();
            for (Object line : Minecraft.getMinecraft().fontRenderer
                    .listFormattedStringToWidth(entry.label, this.noteWidth)) {
                lines.add(String.valueOf(line));
            }
            this.noteLines.put(entry.label, lines);
        }
        return lines;
    }

    private int[] rowTops() {
        int[] tops = new int[this.entries.size() + 1];
        for (int index = 0; index < this.entries.size(); index++) {
            tops[index + 1] = tops[index] + heightOf(this.entries.get(index));
        }
        return tops;
    }

    @Override
    public int minWidth() {
        return MIN_WIDTH;
    }

    @Override
    public int minHeight() {
        return PADDING_Y * 2 + fieldHeight() + rowHeight();
    }

    public LostTalesUiHitBox firstContentBox(SubWindowAnchor anchor,
                                             LostTalesUiHitBox room) {
        return firstContentBox(anchor, naturalWidth(), room);
    }

    public LostTalesUiHitBox firstContentBox(SubWindowAnchor anchor, int width,
                                             LostTalesUiHitBox room) {
        wrapNotesTo(width);
        int roomLeft = (int)Math.ceil(room.left);
        int roomTop = (int)Math.ceil(room.top);
        int roomRight = (int)Math.floor(room.left + room.width);
        int roomBottom = (int)Math.floor(room.top + room.height);
        int frame = SubWindow.STRIP_HEIGHT + PADDING_Y * 2
                + fieldHeight();
        int wanted = Math.max(1, Math.min(rowCount(), this.visibleRows));
        int roomBelow = rowsIn(roomBottom - anchor.bottom - SubWindowAnchor.REACH
                - frame);
        int roomAbove = rowsIn(anchor.top - SubWindowAnchor.REACH - roomTop - frame);
        boolean below = anchor.below
                ? roomBelow >= wanted || roomBelow >= roomAbove
                : !(roomAbove >= wanted || roomAbove >= roomBelow);
        int rows = Math.max(1, Math.min(wanted,
                below ? roomBelow : roomAbove));
        int height = frame + heightOfRows(rows);
        int left = Math.max(roomLeft, Math.min(roomRight - width,
                anchor.fromRight ? anchor.right - width : anchor.left));
        int top = Math.max(roomTop, Math.min(roomBottom - height,
                below ? anchor.bottom + SubWindowAnchor.REACH
                        : anchor.top - SubWindowAnchor.REACH - height));
        return new LostTalesUiHitBox(left,
                top + SubWindow.STRIP_HEIGHT, width,
                height - SubWindow.STRIP_HEIGHT);
    }

    public LostTalesUiHitBox firstContentBoxBeside(LostTalesUiHitBox sibling,
                                            LostTalesUiHitBox room) {
        int width = naturalWidth();
        wrapNotesTo(width);
        double roomRight = room.left + room.width;
        double roomBottom = room.top + room.height;
        int gap = WindowPlacement.WINDOW_GAP;
        int frame = SubWindow.STRIP_HEIGHT + PADDING_Y * 2
                + fieldHeight();
        double right = sibling.left + sibling.width + gap;
        double left = right + width <= roomRight ? right
                : sibling.left - gap - width;
        left = Math.max(room.left, Math.min(roomRight - width, left));
        double top = Math.max(room.top, sibling.top);
        int wanted = Math.max(1, Math.min(rowCount(), this.visibleRows));
        int rows = Math.max(1, Math.min(wanted,
                rowsIn((int)Math.floor(roomBottom - top) - frame)));
        int height = frame + heightOfRows(rows);
        top = Math.max(room.top, Math.min(roomBottom - height, top));
        return new LostTalesUiHitBox(left,
                top + SubWindow.STRIP_HEIGHT, width,
                height - SubWindow.STRIP_HEIGHT);
    }

    public LostTalesUiHitBox firstContentBoxCentred(LostTalesUiHitBox room) {
        int width = naturalWidth();
        wrapNotesTo(width);
        int frame = SubWindow.STRIP_HEIGHT + PADDING_Y * 2
                + fieldHeight();
        int wanted = Math.max(1, Math.min(rowCount(), this.visibleRows));
        int rows = Math.max(1, Math.min(wanted,
                rowsIn((int)Math.floor(room.height) - frame)));
        int height = frame + heightOfRows(rows);
        double left = room.left + Math.max(0, LostTalesUiInk.centredStart(
                (int)Math.floor(room.width), width));
        double top = room.top + Math.max(0, LostTalesUiInk.centredStart(
                (int)Math.floor(room.height), height));
        return new LostTalesUiHitBox(left,
                top + SubWindow.STRIP_HEIGHT, width,
                height - SubWindow.STRIP_HEIGHT);
    }

    private int rowsIn(int pixels) {
        return Math.max(0, pixels / rowHeight());
    }

    private int fieldHeight() {
        return this.field == null ? 0 : WindowLists.fieldHeight();
    }

    private int fieldIconRun() {
        return this.fieldIcon.getWidth() + TabIcons.GAP;
    }

    public Entry rowAt(LostTalesUiHitBox box, double x, double y) {
        Layout at = layOut(box);
        clampScroll(at);
        int index = rowIndexAt(at, x, y);
        return index < 0 ? null : this.entries.get(index);
    }

    @Override
    public WindowHover hoverAt(LostTalesUiHitBox box, double x, double y) {
        Layout at = layOut(box);
        clampScroll(at);
        int index = rowIndexAt(at, x, y);
        Entry row = index < 0 ? null : this.entries.get(index);
        boolean takes = row != null && row.isTakeable();
        WindowHover hover = new WindowHover(WindowHover.Kind.SUB_WINDOW);
        hover.menuEntry = takes ? row : null;
        hover.acts = takes;
        hover.tip = takes ? row.tip : "";
        hover.greyedWhy = row == null || takes ? "" : row.unavailable;
        if (takes && row.stepper) {
            hover.part = stepperPartAt(x, y, at.left + at.width - PADDING_X,
                    listTop(at) + rowTops()[index],
                    rowHeight(), stepperTextWidth(
                            Minecraft.getMinecraft().fontRenderer, row));
            if (PART_VALUE.equals(hover.part)) {
                hover.tip = row.stepperTip;
            }
        }
        return hover;
    }

    void revealChosen() {
        this.revealChosen = true;
    }

    private void reveal(Layout at) {
        int[] tops = rowTops();
        for (int index = 0; index < this.entries.size(); index++) {
            if (!this.entries.get(index).chosen) {
                continue;
            }
            if (tops[index] < this.scrollPixels) {
                this.scrollPixels = tops[index];
            } else if (tops[index + 1] > this.scrollPixels + at.band()) {
                this.scrollPixels = tops[index + 1] - at.band();
            }
            this.scrollPixels = Math.max(0.0D,
                    Math.min(maxScroll(at), this.scrollPixels));
            return;
        }
    }

    @Override
    public void scrollBy(int lines) {
        this.scrollPixels += WheelStep.pixels(WheelStep.menuRows(lines),
                rowHeight());
    }

    @Override
    public boolean holdsKeys() {
        return this.field != null && this.field.isFocused();
    }

    @Override
    public void takeKeys() {
        if (this.field != null) {
            this.field.setFocused(true);
        }
    }

    @Override
    public void releaseKeys() {
        if (this.field != null) {
            this.field.setFocused(false);
        }
    }

    @Override
    public void closed() {
        releaseKeys();
    }

    @Override
    public Object sessionState() {
        return this;
    }

    @Override
    public void draw(Minecraft minecraft, LostTalesUiHitBox box, double clipX,
              double clipY, double pointerX, double pointerY, int alpha,
              int surfaceAlpha) {
        FontRenderer font = minecraft.fontRenderer;
        Layout at = layOut(box);
        clampScroll(at);
        if (this.revealChosen) {
            this.revealChosen = false;
            reveal(at);
        }
        advanceScrollEasing();
        long now = System.nanoTime();
        double elapsed = this.spriteNanos == 0L ? 0.0D
                : (now - this.spriteNanos) / 1.0E9D;
        this.spriteNanos = now;
        int hoveredIndex = rowIndexAt(at, pointerX, pointerY);
        if (hoveredIndex >= 0
                && !this.entries.get(hoveredIndex).isTakeable()) {
            hoveredIndex = -1;
        }
        int[] tops = rowTops();
        int listTop = listTop(at);
        for (int index = 0; index < this.entries.size(); index++) {
            if (index != hoveredIndex && !this.entries.get(index).chosen) {
                continue;
            }
            int litTop = Math.max(at.rowsTop, listTop + tops[index]);
            int litBottom = Math.min(at.rowsBottom, listTop + tops[index + 1]);
            if (litBottom > litTop) {
                WindowLists.drawLitRow(at.left, at.left + at.width, at.left,
                        litTop, at.left + at.width, litBottom, surfaceAlpha);
            }
        }
        drawField(minecraft, font, at, alpha);
        boolean clipped = beginClip(minecraft, clipX + (at.left - box.left),
                clipY + (at.rowsTop - box.top), at.width,
                at.rowsBottom - at.rowsTop);
        try {
            for (int index = 0; index < this.entries.size(); index++) {
                int rowY = listTop + tops[index];
                if (rowY >= at.rowsBottom) {
                    break;
                }
                if (listTop + tops[index + 1] > at.rowsTop) {
                    drawRow(minecraft, font, at, this.entries.get(index),
                            index, rowY, index == hoveredIndex, pointerX,
                            pointerY, elapsed, alpha);
                }
            }
        } finally {
            endClip(clipped);
        }
        WindowLists.drawScroll(at.left, this.field == null ? at.top
                        : at.rowsTop, at.left + at.width, at.top + at.height,
                at.rowsTop, at.rowsBottom, this.renderedScrollPixels,
                maxScroll(at), alpha);
    }

    private void drawRow(Minecraft minecraft, FontRenderer font, Layout at,
                         Entry entry, int index, int rowY, boolean hovered,
                         double pointerX, double pointerY, double elapsed,
                         int alpha) {
        Integer key = Integer.valueOf(index);
        if (entry.separator) {
            WindowLists.drawSeparator(at.left + PADDING_X,
                    at.left + at.width - PADDING_X, rowY, alpha);
            return;
        }
        if (entry.note) {
            int y = rowY + NOTE_PADDING;
            int rgb = entry.labelColor >= 0 ? entry.labelColor
                    : LostTalesUiInk.IVORY;
            for (String line : linesOf(entry)) {
                LostTalesUiInk.drawText(font, line, at.left + PADDING_X,
                        y + LostTalesUiInk.centredStart(NOTE_LINE,
                                LostTalesUiInk.CAP_HEIGHT), rgb, alpha);
                y += NOTE_LINE;
            }
            return;
        }
        int labelTop = rowY + LostTalesUiInk.centredStart(rowHeight(),
                LostTalesUiInk.CAP_HEIGHT);
        if (entry.header) {
            int right = at.left + at.width - PADDING_X;
            WindowLists.drawHeading(font, entry.headerPrefix() + entry.label,
                    at.left + PADDING_X,
                    at.left + PADDING_X + entry.headerIndent(font), right,
                    right, rowY, rowHeight(), hovered, alpha, this, key,
                    hovered);
            return;
        }
        if (entry.group) {
            drawGroup(minecraft, font, at, entry, labelTop, alpha);
            return;
        }
        boolean greyed = entry.unavailable.length() > 0 || entry.held;
        int markAlpha = greyed
                ? Math.round(alpha * WindowStyle.UNAVAILABLE_OPACITY) : alpha;
        if (entry.color >= 0) {
            Gui.drawRect(at.left + PADDING_X, rowY + 1,
                    at.left + PADDING_X
                            + (entry.chip ? this.swatchWidth : SWATCH_WIDTH),
                    rowY + rowHeight() - 1,
                    LostTalesUiInk.argb(entry.color, markAlpha));
        }
        drawRowIcon(minecraft, at, entry, labelTop, hovered && !greyed,
                elapsed, markAlpha);
        int labelRgb = entry.labelColor >= 0 ? entry.labelColor
                : LostTalesUiInk.IVORY;
        if (entry.icon != null) {
            labelRgb = LostTalesUiInk.blend(labelRgb,
                    entry.icon.tone(),
                    labelFade(entry, hovered && !greyed, elapsed));
        }
        int labelLeft = at.left + this.labelX;
        int right = at.left + at.width - PADDING_X;
        float value = valueWidth(minecraft, font, entry);
        if (entry.stepper) {
            drawStepper(font, entry, right, labelTop, hovered
                    ? stepperPartAt(pointerX, pointerY, right, rowY,
                            rowHeight(), stepperTextWidth(font, entry))
                    : null, markAlpha);
            right = (int)Math.floor(right - value) - VALUE_GAP;
        } else if (value > 0.0F) {
            drawValue(minecraft, font, entry, right - value, rowY, labelTop,
                    markAlpha);
            right = (int)Math.floor(right - value) - VALUE_GAP;
        }
        if (entry.labelStyle != null) {
            final Minecraft drawing = minecraft;
            final FontRenderer letters = font;
            final Entry styled = entry;
            final int x = labelLeft;
            final int y = labelTop;
            final int rgb = labelRgb;
            final int strength = markAlpha;
            int width = entry.labelStyle.width(font, entry.label);
            float room = right - labelLeft;
            LostTalesUiCutName.draw(labelLeft, width, room,
                    LostTalesUiCutName.slideOf(this, key, hovered,
                            LostTalesUiCutName.overflow(width, room)),
                    new LostTalesUiFading.FadingPainter() {
                        @Override
                        public void paint(float share) {
                            styled.labelStyle.draw(drawing, letters,
                                    styled.label, styled.dim ? "§o" : "", x,
                                    y, rgb, Math.round(strength * share));
                        }
                    });
        } else {
            LostTalesUiCutName.drawText(font,
                    entry.dim ? "§o" + entry.label : entry.label, labelLeft,
                    labelTop, right - labelLeft, labelRgb, markAlpha, this,
                    key, hovered);
        }
    }

    private void drawGroup(Minecraft minecraft, FontRenderer font, Layout at,
                           Entry entry, int labelTop, int alpha) {
        int x = at.left + PADDING_X;
        if (entry.icon != null) {
            entry.icon.drawIcon(minecraft, x,
                    labelTop + TabIcons.CONTENT_TOP_OFFSET, alpha,
                    TabMark.of(entry.icon));
            x += TabIcons.SLOT + TabIcons.GAP;
        }
        LostTalesUiCutName.drawText(font, entry.label, x, labelTop,
                at.left + at.width - PADDING_X - x,
                entry.labelColor >= 0 ? entry.labelColor
                        : LostTalesColors.rgb(LostTalesColors.SAND), alpha);
    }

    private static float valueWidth(Minecraft minecraft, FontRenderer font,
                                    Entry entry) {
        if (entry.stepper) {
            return STEPPER_CELL * 2 + stepperTextWidth(font, entry);
        }
        float width = 0.0F;
        if (entry.valuePicture != null) {
            width += entry.valuePictureWidth
                    + (entry.value.length() > 0 ? SWATCH_GAP : 0);
        }
        if (entry.valueChip >= 0) {
            width += CHIP_WIDTH + (entry.value.length() > 0 ? SWATCH_GAP : 0);
        }
        width += font.getStringWidth(entry.value);
        for (Object part : entry.keys) {
            width += part instanceof Integer
                    ? LostTalesInputIconRenderer.windowWidth(minecraft,
                            ((Integer)part).intValue())
                    : KEY_GAP + font.getStringWidth(String.valueOf(part))
                            + KEY_GAP;
        }
        return width;
    }

    private void drawValue(Minecraft minecraft, FontRenderer font,
                           Entry entry, float start, int rowY, int labelTop,
                           int alpha) {
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(start, 0.0F, 0.0F);
            drawValueRun(minecraft, font, entry, rowY, labelTop, alpha);
        } finally {
            GL11.glPopMatrix();
        }
    }

    private void drawValueRun(Minecraft minecraft, FontRenderer font,
                              Entry entry, int rowY, int labelTop,
                              int alpha) {
        int x = 0;
        int aside = WindowStyle.asideRgb();
        int valueRgb = entry.valueColor >= 0 ? entry.valueColor : aside;
        if (entry.valuePicture != null) {
            entry.valuePicture.draw(minecraft, x, labelTop, alpha);
            x += entry.valuePictureWidth
                    + (entry.value.length() > 0 ? SWATCH_GAP : 0);
        }
        if (entry.valueChip >= 0) {
            Gui.drawRect(x, labelTop, x + CHIP_WIDTH,
                    labelTop + LostTalesUiInk.CAP_HEIGHT,
                    LostTalesUiInk.argb(entry.valueChip, alpha));
            x += CHIP_WIDTH + (entry.value.length() > 0 ? SWATCH_GAP : 0);
        }
        if (entry.value.length() > 0) {
            LostTalesUiInk.drawText(font, entry.value, x,
                    labelTop, valueRgb, alpha);
            x += font.getStringWidth(entry.value);
        }
        float keyX = x;
        float keyY = LostTalesInputIconRenderer.windowTop(rowY,
                rowHeight());
        for (Object part : entry.keys) {
            if (part instanceof Integer) {
                int keyCode = ((Integer)part).intValue();
                LostTalesUiInk.beginContent();
                LostTalesInputIconRenderer.drawInput(minecraft,
                        LostTalesInputBinding.Type.KEYBOARD, keyCode, keyX,
                        keyY, LostTalesInputIconRenderer.windowScale(),
                        alpha / 255.0F);
                keyX += LostTalesInputIconRenderer.windowWidth(minecraft,
                        keyCode);
            } else {
                String word = String.valueOf(part);
                keyX += KEY_GAP;
                drawTextAt(font, word, keyX, labelTop, aside, alpha);
                keyX += font.getStringWidth(word) + KEY_GAP;
            }
        }
    }

    private static void drawTextAt(FontRenderer font, String text, float x,
                                   float y, int rgb, int alpha) {
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(x, y, 0.0F);
            LostTalesUiInk.drawText(font, text, 0, 0, rgb, alpha);
        } finally {
            GL11.glPopMatrix();
        }
    }

    private static int stepperTextWidth(FontRenderer font, Entry entry) {
        int width = font.getStringWidth(entry.value);
        for (String widest : entry.stepperWidest) {
            width = Math.max(width, font.getStringWidth(widest));
        }
        return width;
    }

    public static String stepperPartAt(double x, double y, int right,
                                       int rowTop, int rowHeight,
                                       int textWidth) {
        int moreLeft = right - STEPPER_CELL;
        int textLeft = moreLeft - textWidth;
        int lessLeft = textLeft - STEPPER_CELL;
        if (LostTalesUiHitBox.contains(x, y, moreLeft, rowTop, STEPPER_CELL,
                rowHeight)) {
            return PART_MORE;
        }
        if (LostTalesUiHitBox.contains(x, y, textLeft, rowTop, textWidth,
                rowHeight)) {
            return PART_VALUE;
        }
        if (LostTalesUiHitBox.contains(x, y, lessLeft, rowTop, STEPPER_CELL,
                rowHeight)) {
            return PART_LESS;
        }
        return null;
    }

    private void drawStepper(FontRenderer font, Entry entry, int right,
                             int labelTop, String pointed, int alpha) {
        drawStepper(font, entry.value, stepperTextWidth(font, entry), right,
                labelTop, pointed, chevronMotion(entry, LESS, entry.canLess),
                chevronMotion(entry, MORE, entry.canMore),
                entry.valueColor >= 0 ? entry.valueColor
                        : WindowStyle.asideRgb(), alpha);
    }

    public static void drawStepper(FontRenderer font, String value,
                                   int textWidth, int right, int labelTop,
                                   String pointed,
                                   LostTalesUiButtonMotion less,
                                   LostTalesUiButtonMotion more,
                                   int valueRgb, int alpha) {
        int moreLeft = right - STEPPER_CELL;
        int textLeft = moreLeft - textWidth;
        int lessLeft = textLeft - STEPPER_CELL;
        int chevronY = labelTop + Math.floorDiv(
                LostTalesUiInk.CAP_HEIGHT - LESS.getHeight(), 2);
        drawChevron(LESS, LESS_LIT, less, PART_LESS.equals(pointed),
                lessLeft, chevronY, alpha);
        drawChevron(MORE, MORE_LIT, more, PART_MORE.equals(pointed),
                moreLeft, chevronY, alpha);
        LostTalesUiCutName.drawText(font, value,
                textLeft + LostTalesUiInk.centredStart(textWidth,
                        (int)LostTalesUiCutName.shownWidth(
                                font.getStringWidth(value), textWidth)),
                labelTop, textWidth, PART_VALUE.equals(pointed)
                        ? LostTalesUiInk.IVORY : valueRgb, alpha);
    }

    private LostTalesUiButtonMotion chevronMotion(Entry entry,
                                                  LostTalesUiSheet sprite,
                                                  boolean moves) {
        if (!moves) {
            return null;
        }
        String key = entry.id + ":" + sprite.name();
        LostTalesUiButtonMotion motion = this.chevrons.get(key);
        if (motion == null) {
            motion = new LostTalesUiButtonMotion(
                    LostTalesUiButtonMotion.Character.LIFT);
            this.chevrons.put(key, motion);
        }
        return motion;
    }

    private static void drawChevron(final LostTalesUiSheet sprite,
                                    LostTalesUiSheet lit,
                                    LostTalesUiButtonMotion motion,
                                    boolean pointed, int cellLeft,
                                    final int top, final int alpha) {
        final int x = cellLeft + LostTalesUiInk.centredStart(STEPPER_CELL,
                sprite.getWidth());
        LostTalesUiInk.beginContent();
        if (motion != null) {
            motion.advance(System.nanoTime(), pointed, pointed, pointed
                    && (Mouse.isButtonDown(0) || Mouse.isButtonDown(1)));
            LostTalesUiButton.drawGlyph(sprite, lit, motion, x, top, alpha);
            return;
        }
        LostTalesUiSheet.drawPairWithShadow(sprite, sprite, 0.0F, x, top,
                Math.round(alpha * WindowStyle.UNAVAILABLE_OPACITY));
    }

    private void drawRowIcon(Minecraft minecraft, Layout at, Entry entry,
                             int labelTop, boolean hovered, double elapsed,
                             int alpha) {
        int iconX = at.left + this.labelX - TabIcons.SLOT
                - TabIcons.GAP;
        if (entry.icon != null) {
            entry.icon.drawIcon(minecraft, iconX,
                    labelTop + TabIcons.CONTENT_TOP_OFFSET, alpha,
                    TabMark.of(entry.icon));
        } else if (entry.picture != null) {
            entry.picture.draw(minecraft, iconX, labelTop, alpha);
        } else if (entry.sprite != null) {
            int spriteX = iconX + LostTalesUiInk.centredStart(
                    TabIcons.SIZE, entry.sprite.getWidth());
            int spriteY = labelTop + Math.floorDiv(
                    LostTalesUiInk.CAP_HEIGHT
                            - entry.sprite.getHeight(), 2);
            LostTalesUiInk.beginContent();
            if (entry.litSprite == null) {
                entry.sprite.drawWithShadow(spriteX, spriteY, alpha);
            } else {
                LostTalesUiSheet.drawPairWithShadow(entry.sprite,
                        entry.litSprite, spriteFade(entry, hovered, elapsed),
                        spriteX, spriteY, alpha);
            }
        }
    }

    private void drawField(Minecraft minecraft, FontRenderer font, Layout at,
                           int alpha) {
        if (this.field == null) {
            return;
        }
        int top = at.top + PADDING_Y;
        int right = at.left + at.width - PADDING_X;
        this.fieldRowLeft = at.left + PADDING_X;
        this.fieldRowTop = top;
        int promptX = at.left + PADDING_X + fieldIconRun()
                + LostTalesUiCaret.WIDTH + 1;
        float hintWidth = this.field.getText().length() == 0
                ? hintWidth(minecraft) : 0.0F;
        boolean hinted = hintWidth > 0.0F
                && right - hintWidth - SWATCH_GAP > promptX;
        WindowLists.drawField(font, this.field, this.fieldIcon,
                this.filterPrompt, at.left + PADDING_X, top, right,
                hinted ? right - (int)Math.ceil(hintWidth) - SWATCH_GAP
                        : right, alpha);
        if (hinted) {
            drawHint(minecraft, font, right - hintWidth, top, fieldHeight(),
                    alpha);
        }
    }

    private void drawHint(Minecraft minecraft, FontRenderer font, float keyX,
                          int top, int height, int alpha) {
        float keyY = LostTalesInputIconRenderer.windowTop(top, height - 1);
        String joiner = keyJoiner();
        int factor = LostTalesDisplayPixels.scaleFactor();
        float joinerY = keyY + LostTalesUiInk.centredStart(
                Math.round(LostTalesInputIconRenderer.windowHeight() * factor),
                LostTalesUiInk.CAP_HEIGHT * factor) / (float)factor;
        int quiet = LostTalesColors.rgb(LostTalesColors.SAND);
        LostTalesUiInk.beginContent();
        for (int index = 0; index < this.filterHint.length; index++) {
            if (index > 0) {
                keyX += KEY_GAP;
                drawTextAt(font, joiner, keyX, joinerY, quiet, alpha);
                keyX += font.getStringWidth(joiner) + KEY_GAP;
                LostTalesUiInk.beginContent();
            }
            LostTalesInputIconRenderer.drawInput(minecraft,
                    LostTalesInputBinding.Type.KEYBOARD,
                    this.filterHint[index], keyX, keyY,
                    LostTalesInputIconRenderer.windowScale(), alpha / 255.0F);
            keyX += LostTalesInputIconRenderer.windowWidth(minecraft,
                    this.filterHint[index]);
        }
    }

    private float hintWidth(Minecraft minecraft) {
        float width = 0.0F;
        for (int index = 0; index < this.filterHint.length; index++) {
            if (index > 0) {
                width += KEY_GAP + minecraft.fontRenderer.getStringWidth(
                        keyJoiner()) + KEY_GAP;
            }
            width += LostTalesInputIconRenderer.windowWidth(minecraft,
                    this.filterHint[index]);
        }
        return width;
    }

    private static String keyJoiner() {
        return StatCollector.translateToLocal("quickLootHud.losttales.plus");
    }

    private double maxScroll(Layout at) {
        return Math.max(0.0D, rowTops()[this.entries.size()] - at.band());
    }

    private void clampScroll(Layout at) {
        double max = maxScroll(at);
        this.scrollPixels = Math.max(0.0D, Math.min(max, this.scrollPixels));
        this.renderedScrollPixels = Math.max(0.0D,
                Math.min(max, this.renderedScrollPixels));
    }

    private void advanceScrollEasing() {
        long now = System.nanoTime();
        double elapsed = (now - this.scrollNanos) / 1.0E9D;
        this.scrollNanos = now;
        if (Math.abs(this.scrollPixels - this.renderedScrollPixels) <= 0.1D) {
            this.renderedScrollPixels = this.scrollPixels;
            return;
        }
        this.renderedScrollPixels = Motions.followTravel(
                MotionIds.WINDOW_SCROLL, this.renderedScrollPixels,
                this.scrollPixels, elapsed);
    }

    private Layout layOut(LostTalesUiHitBox box) {
        Layout at = new Layout(box, fieldHeight());
        wrapNotesTo(at.width);
        return at;
    }

    private int listTop(Layout at) {
        return at.rowsTop - (int)Math.round(this.renderedScrollPixels);
    }

    LostTalesUiHitBox rowBoxAt(LostTalesUiHitBox box, double x, double y) {
        Layout at = layOut(box);
        clampScroll(at);
        int index = rowIndexAt(at, x, y);
        if (index < 0) {
            return null;
        }
        int[] tops = rowTops();
        return new LostTalesUiHitBox(at.left, listTop(at) + tops[index],
                at.width, tops[index + 1] - tops[index]);
    }

    private int rowIndexAt(Layout at, double x, double y) {
        if (!LostTalesUiHitBox.contains(x, y, at.left, at.rowsTop, at.width,
                at.rowsBottom - at.rowsTop)) {
            return -1;
        }
        double offset = y - listTop(at);
        int[] tops = rowTops();
        for (int index = 0; index < this.entries.size(); index++) {
            if (offset >= tops[index] && offset < tops[index + 1]) {
                return index;
            }
        }
        return -1;
    }

    private float spriteFade(Entry entry, boolean hovered, double elapsed) {
        return stepFade(this.spriteFades, entry, hovered || entry.chosen,
                elapsed);
    }

    private float labelFade(Entry entry, boolean hovered, double elapsed) {
        return stepFade(this.labelFades, entry, hovered, elapsed);
    }

    private static float stepFade(Map<String, Float> fades, Entry entry,
                                  boolean lit, double elapsed) {
        return stepFade(fades, entry.id, lit, elapsed);
    }

    private static float stepFade(Map<String, Float> fades, String id,
                                  boolean lit, double elapsed) {
        Float kept = fades.get(id);
        float fade = kept == null ? (lit ? 1.0F : 0.0F)
                : WindowStyle.hoverFade(kept.floatValue(), lit,
                        elapsed);
        fades.put(id, Float.valueOf(fade));
        return fade;
    }
}
