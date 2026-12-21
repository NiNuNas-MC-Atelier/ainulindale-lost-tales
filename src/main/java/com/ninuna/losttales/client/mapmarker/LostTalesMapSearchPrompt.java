package com.ninuna.losttales.client.mapmarker;

import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.client.window.TabIcons;
import com.ninuna.losttales.client.window.WheelStep;
import com.ninuna.losttales.client.window.WindowFields;
import com.ninuna.losttales.client.window.WindowLists;
import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.style.LostTalesUiCaret;
import com.ninuna.losttales.gui.style.LostTalesUiClip;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.StatCollector;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

// Undiscovered places aren't listed. Flying the camera to them would give away what discovery
// hides.
@SideOnly(Side.CLIENT)
final class LostTalesMapSearchPrompt {
    private static final int MAX_WIDTH = 240;
    private static final int SCREEN_MARGIN = 12;
    private static final int FRAME = WindowStyle.POPUP_FRAME;
    private static final int PADDING_X = MenuWindow.PADDING_X;
    private static final int PADDING_Y = MenuWindow.PADDING_Y;
    private static final int VISIBLE_ROWS = 10;
    private static final int MAX_RESULTS = 200;
    private static final int MAX_QUERY_LENGTH = 48;
    private static final double SCROLL_SNAP_PIXELS = 0.1D;

    private final GuiTextField queryField;
    private final List<Entry> entries;
    private List<Entry> results;
    private String lastQuery = "";
    private int chosenRow;
    private boolean revealChosen;
    private double scrollPixels;
    private double renderedScrollPixels;
    private long scrollNanos;
    private Entry picked;

    private LostTalesMapSearchPrompt(List<Entry> entries) {
        this.queryField = WindowFields.make(LostTalesUiCaret.HEIGHT,
                MAX_QUERY_LENGTH, false);
        this.queryField.setFocused(true);
        this.entries = entries;
        this.results = entries;
    }

    static LostTalesMapSearchPrompt open(List<Entry> places) {
        return new LostTalesMapSearchPrompt(places);
    }

    static List<Entry> places(List<LostTalesMapMarkerData> markers,
                              List<LostTalesMapCustomWaypoint> waypoints,
                              boolean hiddenShown) {
        ArrayList<Entry> entries = new ArrayList<Entry>();
        if (waypoints != null) {
            for (LostTalesMapCustomWaypoint waypoint : waypoints) {
                if (waypoint != null && waypoint.isListed(hiddenShown)) {
                    entries.add(Entry.waypoint(waypoint.marker(),
                            waypoint.getName(),
                            StatCollector.translateToLocalFormatted(
                                    waypoint.kindKey(), waypoint.getName())));
                }
            }
        }
        if (markers != null) {
            for (LostTalesMapMarkerData marker : markers) {
                if (marker == null
                        || LostTalesLotrWaypointText.isUndiscovered(marker)
                        || !LostTalesClientMapMarkerVisibility
                                .isMapVisible(marker)) {
                    continue;
                }
                String name = marker.getName() == null
                        ? "" : marker.getName().trim();
                if (name.length() > 0) {
                    entries.add(new Entry(marker, name));
                }
            }
        }
        Collections.sort(entries, new Comparator<Entry>() {
            @Override
            public int compare(Entry left, Entry right) {
                int byName = left.name.compareToIgnoreCase(right.name);
                return byName != 0 ? byName
                        : left.marker.getId().compareTo(
                                right.marker.getId());
            }
        });
        return entries;
    }

    static List<Entry> filter(List<Entry> entries, String query) {
        String needle = query == null ? "" : query.trim().toLowerCase();
        if (needle.length() == 0) {
            return entries;
        }
        ArrayList<Entry> starts = new ArrayList<Entry>();
        ArrayList<Entry> contains = new ArrayList<Entry>();
        for (Entry entry : entries) {
            if (entry.startsWith(needle)) {
                starts.add(entry);
            } else if (entry.contains(needle)) {
                contains.add(entry);
            }
            if (starts.size() + contains.size() >= MAX_RESULTS) {
                break;
            }
        }
        starts.addAll(contains);
        return starts;
    }

    LostTalesMapMarkerData takeChosenMarker() {
        Entry entry = this.picked;
        this.picked = null;
        return entry == null ? null : entry.marker;
    }

    void updateCursor() {
        this.queryField.updateCursorCounter();
    }

    void render(int screenWidth, int screenHeight,
                int mouseX, int mouseY) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.fontRenderer == null) {
            return;
        }
        FontRenderer font = minecraft.fontRenderer;
        LostTalesMapPopupAnimation.begin(this);
        Layout layout = calculateLayout(screenWidth, screenHeight);
        refreshResults();
        if (this.revealChosen) {
            this.revealChosen = false;
            revealChosenRow(layout);
        }
        clampScroll(layout);
        advanceScroll();
        int pivotX = layout.x + layout.width / 2;
        int pivotY = layout.y + layout.height / 2;
        int localMouseX = LostTalesMapPopupAnimation.inverseMouseX(
                this, mouseX, pivotX);
        int localMouseY = LostTalesMapPopupAnimation.inverseMouseY(
                this, mouseY, pivotY);
        int hovered = rowAt(layout, localMouseX, localMouseY);
        int lit = hovered >= 0 ? hovered
                : this.results.isEmpty() ? -1 : this.chosenRow;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT);
        LostTalesMapPopupAnimation.push(this, pivotX, pivotY);
        try {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            int litTop = layout.rowsTop;
            int litBottom = layout.rowsTop;
            if (lit >= 0) {
                int rowY = listTop(layout) + lit * layout.rowHeight;
                litTop = Math.max(layout.rowsTop, rowY);
                litBottom = Math.min(layout.rowsBottom,
                        rowY + layout.rowHeight);
            }
            WindowStyle.drawPopup(layout.x, layout.y,
                    layout.x + layout.width, layout.y + layout.height, 1.0F,
                    layout.boxLeft, litTop, layout.boxRight,
                    Math.max(litTop, litBottom));
            int left = layout.boxLeft + PADDING_X;
            int right = layout.boxRight - PADDING_X;
            WindowLists.drawHeading(font,
                    I18n.format("gui.losttales.map.search.title"), left,
                    left, right, layout.titleTop, layout.rowHeight, false,
                    255);
            WindowLists.drawField(font, this.queryField,
                    LostTalesUiSheet.SEARCH,
                    I18n.format("gui.losttales.map.search.hint"), left,
                    layout.fieldTop, right, right, 255);
            if (this.results.isEmpty()) {
                LostTalesUiCutName.drawText(font,
                        I18n.format("gui.losttales.map.search.empty"), left,
                        labelTop(layout.rowsTop, layout.rowHeight),
                        right - left, WindowStyle.asideRgb(), 255);
                return;
            }
            drawRows(minecraft, font, layout, hovered);
            WindowLists.drawScroll(layout.boxLeft, layout.rowsTop,
                    layout.boxRight, layout.boxBottom, layout.rowsTop,
                    layout.rowsBottom, this.renderedScrollPixels,
                    maxScroll(layout), 255);
        } finally {
            LostTalesMapPopupAnimation.pop();
            GL11.glPopAttrib();
        }
    }

    private void drawRows(Minecraft minecraft, FontRenderer font,
                          Layout layout, int hovered) {
        boolean clipped = LostTalesUiClip.beginLocal(minecraft,
                layout.boxLeft, layout.rowsTop, layout.boxRight,
                layout.rowsBottom);
        try {
            int listTop = listTop(layout);
            int iconX = layout.boxLeft + PADDING_X;
            int labelLeft = iconX + TabIcons.SLOT + TabIcons.GAP;
            int labelRight = layout.boxRight - PADDING_X;
            int icon = LostTalesLotrMapMarkerIconOverlay.EDITOR_ICON_SIZE;
            float half = icon / 2.0F;
            int first = Math.max(0, (layout.rowsTop - listTop)
                    / layout.rowHeight);
            for (int index = first; index < this.results.size(); index++) {
                int rowY = listTop + index * layout.rowHeight;
                if (rowY >= layout.rowsBottom) {
                    break;
                }
                Entry entry = this.results.get(index);
                int labelTop = labelTop(rowY, layout.rowHeight);
                LostTalesLotrMapMarkerIconOverlay.renderEditorIconPreview(
                        minecraft, entry.marker.getIconName(),
                        entry.marker.getColorName(),
                        iconX + LostTalesUiInk.centredStart(TabIcons.SIZE,
                                icon) + half,
                        labelTop + LostTalesUiInk.centredStart(
                                LostTalesUiInk.CAP_HEIGHT, icon) + half,
                        1.0F);
                LostTalesUiCutName.drawText(font, entry.label, labelLeft,
                        labelTop, labelRight - labelLeft, LostTalesUiInk.IVORY,
                        255, this, Integer.valueOf(index), index == hovered);
            }
        } finally {
            LostTalesUiClip.end(clipped);
        }
    }

    boolean mouseClicked(int screenWidth, int screenHeight,
                         int mouseX, int mouseY, int button) {
        if (button != 0) {
            return true;
        }
        Layout layout = calculateLayout(screenWidth, screenHeight);
        int pivotX = layout.x + layout.width / 2;
        int pivotY = layout.y + layout.height / 2;
        mouseX = LostTalesMapPopupAnimation.inverseMouseX(
                this, mouseX, pivotX);
        mouseY = LostTalesMapPopupAnimation.inverseMouseY(
                this, mouseY, pivotY);
        if (layout.onField(mouseX, mouseY)) {
            GuiTextField field = this.queryField;
            field.mouseClicked(Math.max(field.xPosition, Math.min(
                            field.xPosition + field.width - 1, mouseX)),
                    field.yPosition, button);
            return true;
        }
        refreshResults();
        int row = rowAt(layout, mouseX, mouseY);
        if (row >= 0) {
            this.picked = this.results.get(row);
        }
        return true;
    }

    boolean isPointerOverAction(int screenWidth, int screenHeight,
                                int mouseX, int mouseY) {
        Layout layout = calculateLayout(screenWidth, screenHeight);
        int pivotX = layout.x + layout.width / 2;
        int pivotY = layout.y + layout.height / 2;
        mouseX = LostTalesMapPopupAnimation.inverseMouseX(
                this, mouseX, pivotX);
        mouseY = LostTalesMapPopupAnimation.inverseMouseY(
                this, mouseY, pivotY);
        return layout.onField(mouseX, mouseY)
                || rowAt(layout, mouseX, mouseY) >= 0;
    }

    void mouseWheel(int wheel) {
        if (wheel == 0) {
            return;
        }
        this.scrollPixels -= WheelStep.pixels(WheelStep.menuRows(
                WheelStep.lines(wheel, GuiScreen.isShiftKeyDown())),
                MenuWindow.rowHeight());
    }

    boolean keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            return false;
        }
        if (keyCode == Keyboard.KEY_UP || keyCode == Keyboard.KEY_DOWN) {
            refreshResults();
            if (!this.results.isEmpty()) {
                this.chosenRow = Math.max(0, Math.min(
                        this.results.size() - 1, this.chosenRow
                                + (keyCode == Keyboard.KEY_UP ? -1 : 1)));
                this.revealChosen = true;
            }
            return true;
        }
        if (keyCode == Keyboard.KEY_RETURN
                || keyCode == Keyboard.KEY_NUMPADENTER) {
            refreshResults();
            if (!this.results.isEmpty()) {
                this.picked = this.results.get(this.chosenRow);
            }
            return true;
        }
        this.queryField.textboxKeyTyped(typedChar, keyCode);
        refreshResults();
        return true;
    }

    private void refreshResults() {
        String query = this.queryField.getText();
        if (!query.equals(this.lastQuery)) {
            this.lastQuery = query;
            this.results = filter(this.entries, query);
            this.chosenRow = 0;
            this.scrollPixels = 0.0D;
            this.renderedScrollPixels = 0.0D;
        }
        this.chosenRow = Math.max(0, Math.min(
                this.results.size() - 1, this.chosenRow));
    }

    private void revealChosenRow(Layout layout) {
        double top = this.chosenRow * (double)layout.rowHeight;
        double band = layout.rowsBottom - layout.rowsTop;
        if (top < this.scrollPixels) {
            this.scrollPixels = top;
        } else if (top + layout.rowHeight > this.scrollPixels + band) {
            this.scrollPixels = top + layout.rowHeight - band;
        }
    }

    private double maxScroll(Layout layout) {
        return Math.max(0.0D, this.results.size() * (double)layout.rowHeight
                - (layout.rowsBottom - layout.rowsTop));
    }

    private void clampScroll(Layout layout) {
        double max = maxScroll(layout);
        this.scrollPixels = Math.max(0.0D, Math.min(max, this.scrollPixels));
        this.renderedScrollPixels = Math.max(0.0D,
                Math.min(max, this.renderedScrollPixels));
    }

    private void advanceScroll() {
        long now = System.nanoTime();
        double elapsed = (now - this.scrollNanos) / 1.0E9D;
        this.scrollNanos = now;
        if (Math.abs(this.scrollPixels - this.renderedScrollPixels)
                <= SCROLL_SNAP_PIXELS) {
            this.renderedScrollPixels = this.scrollPixels;
            return;
        }
        this.renderedScrollPixels = Motions.followTravel(
                MotionIds.WINDOW_SCROLL, this.renderedScrollPixels,
                this.scrollPixels, elapsed);
    }

    private int listTop(Layout layout) {
        return layout.rowsTop - (int)Math.round(this.renderedScrollPixels);
    }

    private int rowAt(Layout layout, int pointX, int pointY) {
        if (this.results.isEmpty() || !LostTalesUiHitBox.contains(pointX,
                pointY, layout.boxLeft, layout.rowsTop,
                layout.boxRight - layout.boxLeft,
                layout.rowsBottom - layout.rowsTop)) {
            return -1;
        }
        int row = Math.floorDiv(pointY - listTop(layout), layout.rowHeight);
        return row >= 0 && row < this.results.size() ? row : -1;
    }

    private static int labelTop(int rowY, int rowHeight) {
        return rowY + LostTalesUiInk.centredStart(rowHeight,
                LostTalesUiInk.CAP_HEIGHT);
    }

    static Layout calculateLayout(int screenWidth, int screenHeight) {
        int rowHeight = MenuWindow.rowHeight();
        int fieldHeight = WindowLists.fieldHeight();
        int width = Math.min(MAX_WIDTH,
                Math.max(0, screenWidth - SCREEN_MARGIN * 2));
        int fixed = FRAME * 2 + PADDING_Y * 2 + rowHeight + fieldHeight;
        int room = Math.max(0, screenHeight - SCREEN_MARGIN * 2) - fixed;
        int rows = Math.max(1, Math.min(VISIBLE_ROWS, room / rowHeight));
        int height = fixed + rows * rowHeight;
        int x = Math.max(0, LostTalesUiInk.centredStart(screenWidth, width));
        int y = Math.max(0, LostTalesUiInk.centredStart(screenHeight,
                height));
        return new Layout(x, y, width, height, rowHeight, fieldHeight);
    }

    static final class Entry {
        private final LostTalesMapMarkerData marker;
        private final String name;
        private final String label;
        private final String[] searched;
        private final int names;

        Entry(LostTalesMapMarkerData marker, String name) {
            this(marker, name, name, marker == null
                    ? new String[] {lower(name)}
                    : new String[] {lower(name),
                            lower(marker.getGivenName()), lower(marker.getId())},
                    2);
        }

        private Entry(LostTalesMapMarkerData marker, String name,
                      String label, String[] searched, int names) {
            this.marker = marker;
            this.name = name == null ? "" : name;
            this.label = label == null ? this.name : label;
            this.searched = searched;
            this.names = names;
        }

        static Entry waypoint(LostTalesMapMarkerData marker, String name,
                              String label) {
            return new Entry(marker, name, label,
                    new String[] {lower(name), lower(label)}, 1);
        }

        private static String lower(String value) {
            return value == null ? "" : value.trim().toLowerCase();
        }

        boolean startsWith(String needle) {
            for (int index = 0; index < Math.min(this.names, this.searched.length); index++) {
                if (this.searched[index].startsWith(needle)) {
                    return true;
                }
            }
            return false;
        }

        boolean contains(String needle) {
            for (String text : this.searched) {
                if (text.contains(needle)) {
                    return true;
                }
            }
            return false;
        }

        LostTalesMapMarkerData getMarker() {
            return this.marker;
        }

        String getLabel() {
            return this.label;
        }
    }

    static final class Layout {
        final int x;
        final int y;
        final int width;
        final int height;
        final int rowHeight;
        final int boxLeft;
        final int boxTop;
        final int boxRight;
        final int boxBottom;
        final int titleTop;
        final int fieldTop;
        final int fieldHeight;
        final int rowsTop;
        final int rowsBottom;

        private Layout(int x, int y, int width, int height, int rowHeight,
                       int fieldHeight) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.rowHeight = rowHeight;
            this.boxLeft = x + FRAME;
            this.boxTop = y + FRAME;
            this.boxRight = x + width - FRAME;
            this.boxBottom = y + height - FRAME;
            this.titleTop = this.boxTop + PADDING_Y;
            this.fieldTop = this.titleTop + rowHeight;
            this.fieldHeight = fieldHeight;
            this.rowsTop = this.fieldTop + fieldHeight;
            this.rowsBottom = Math.max(this.rowsTop,
                    this.boxBottom - PADDING_Y);
        }

        boolean onField(int pointX, int pointY) {
            return LostTalesUiHitBox.contains(pointX, pointY,
                    this.boxLeft + PADDING_X, this.fieldTop,
                    this.boxRight - this.boxLeft - PADDING_X * 2,
                    this.fieldHeight);
        }
    }
}
