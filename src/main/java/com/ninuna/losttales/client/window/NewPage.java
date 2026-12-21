package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiTheme;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import org.lwjgl.input.Keyboard;

public final class NewPage extends PageContent {
    public static final String PAGE_ID = "new_page";
    public static final ItemStack ICON = new ItemStack(Items.book);

    private static final PageCategory[][] POINTS = {
            {PageCategory.PROFILE, PageCategory.SKILLS},
            {PageCategory.SETTINGS}, {PageCategory.CHANNELS},
            {PageCategory.WHISPERS}, {PageCategory.MAP},
            {PageCategory.CONSOLES}, {PageCategory.QUEST_JOURNAL},
            {PageCategory.FELLOWSHIPS}};
    private static final int[][] CELLS = {
            {1, 0}, {2, 0}, {2, 1}, {2, 2}, {1, 2}, {0, 2}, {0, 1}, {0, 0}};
    private static final int MIN_CELL_WIDTH = 72;
    private static final int MIN_CELL_ROWS = 3;
    private static final int CELL_GAP = 4;
    private static final int MAX_SECTION_ROWS = 64;
    private static final int SPOKE_FROM = 6;
    private static final int SPOKE_SHORT = 3;
    private static final int SPOKE_ALPHA = 0x55;
    private static final int NAME_GAP = 2;
    private static final int DIAMOND_WIDTH = LostTalesUiInk.DIAMOND_WIDTH;

    private final PageRows[] sections = new PageRows[POINTS.length];
    private final PageRows list;
    private final List<MenuWindow.Entry> listRows = new ArrayList<MenuWindow.Entry>();
    private final Map<MenuWindow.Entry, PageCategory> headings =
            new IdentityHashMap<MenuWindow.Entry, PageCategory>();
    private String query = "";
    private String keyPage;
    private boolean revealKey;
    private double pointerX = Double.NaN;
    private double pointerY = Double.NaN;
    private double keyPointerX = Double.NaN;
    private double keyPointerY = Double.NaN;
    private String centreName = "";
    private double centreStrength;
    private long centreNanos;

    public NewPage() {
        for (int index = 0; index < POINTS.length; index++) {
            this.sections[index] = new PageRows(taker());
            this.sections[index].setVisibleRows(MAX_SECTION_ROWS);
        }
        this.list = new PageRows(taker());
    }

    private PageRows.Taker taker() {
        return new PageRows.Taker() {
            @Override
            public void take(MenuWindow.Entry entry, String part, boolean back,
                             LostTalesUiHitBox row) {
                WindowScreen screen = WindowScreen.current();
                if (!back && entry.icon != null && screen != null) {
                    screen.openFromNewPage(tab(), entry.icon);
                }
            }
        };
    }

    private static List<MenuWindow.Entry> pages(String filter) {
        return TabMenus.everyPage(WindowScreen.current(), filter);
    }

    private List<MenuWindow.Entry> sectionRows(PageCategory[] point,
                                               List<MenuWindow.Entry> pages) {
        List<MenuWindow.Entry> rows = new ArrayList<MenuWindow.Entry>();
        for (int index = 0; index < point.length; index++) {
            List<MenuWindow.Entry> own = TabMenus.rowsOf(pages, point[index]);
            if (index > 0 && own.isEmpty()) {
                continue;
            }
            rows.add(heading(point[index]));
            if (own.isEmpty()) {
                rows.add(MenuWindow.Entry.passive(StatCollector.translateToLocal(
                        "gui.losttales.new_page.none")));
            } else {
                rows.addAll(chooseKeyPage(own));
            }
        }
        return rows;
    }

    private MenuWindow.Entry heading(PageCategory category) {
        MenuWindow.Entry heading = MenuWindow.Entry.header(category.title());
        this.headings.put(heading, category);
        return heading;
    }

    private List<MenuWindow.Entry> chooseKeyPage(List<MenuWindow.Entry> rows) {
        for (MenuWindow.Entry row : rows) {
            row.chosen(row.icon != null && row.id.equals(this.keyPage));
        }
        return rows;
    }

    private void layList(String filter) {
        List<MenuWindow.Entry> pages = pages(filter);
        this.listRows.clear();
        this.headings.clear();
        for (PageCategory[] point : POINTS) {
            for (PageCategory category : point) {
                List<MenuWindow.Entry> own = TabMenus.rowsOf(pages, category);
                if (own.isEmpty()) {
                    continue;
                }
                this.listRows.add(heading(category));
                this.listRows.addAll(chooseKeyPage(own));
            }
        }
        if (this.listRows.isEmpty()) {
            this.listRows.add(MenuWindow.Entry.passive(
                    StatCollector.translateToLocal("gui.losttales.new_page.nothing_found")));
        }
        this.list.setRows(this.listRows);
    }

    private LostTalesUiHitBox[] wheel(LostTalesUiHitBox box) {
        if (this.query.length() > 0) {
            return null;
        }
        int cellWidth = (int)Math.floor(box.width / 3.0D);
        int cellHeight = (int)Math.floor(box.height / 3.0D);
        if (cellWidth < MIN_CELL_WIDTH || cellHeight - 2 * CELL_GAP
                < MIN_CELL_ROWS * MenuWindow.rowHeight()) {
            return null;
        }
        List<MenuWindow.Entry> pages = pages("");
        this.headings.clear();
        LostTalesUiHitBox[] boxes = new LostTalesUiHitBox[POINTS.length];
        int left = (int)Math.floor(box.left);
        int top = (int)Math.floor(box.top);
        for (int index = 0; index < POINTS.length; index++) {
            PageRows section = this.sections[index];
            section.setRows(sectionRows(POINTS[index], pages));
            int width = Math.min(section.naturalWidth(), cellWidth - 2 * CELL_GAP);
            int height = Math.min(section.naturalHeight(width),
                    cellHeight - 2 * CELL_GAP);
            int column = CELLS[index][0];
            int row = CELLS[index][1];
            int cellLeft = left + column * cellWidth;
            int cellTop = top + row * cellHeight;
            int x = column == 0 ? cellLeft + CELL_GAP
                    : column == 2 ? cellLeft + cellWidth - CELL_GAP - width
                    : cellLeft + LostTalesUiInk.centredStart(cellWidth, width);
            int y = row == 0 ? cellTop + CELL_GAP
                    : row == 2 ? cellTop + cellHeight - CELL_GAP - height
                    : cellTop + LostTalesUiInk.centredStart(cellHeight, height);
            boxes[index] = new LostTalesUiHitBox(x, y, width, height);
        }
        return boxes;
    }

    private static int pointAt(LostTalesUiHitBox[] wheel, double x, double y) {
        if (wheel == null) {
            return -1;
        }
        for (int index = 0; index < wheel.length; index++) {
            if (wheel[index].contains(x, y)) {
                return index;
            }
        }
        return -1;
    }

    @Override
    public void draw(Minecraft minecraft, LostTalesUiHitBox box, double clipX,
                     double clipY, double pointerX, double pointerY,
                     float partialTicks, int alpha) {
        this.pointerX = pointerX;
        this.pointerY = pointerY;
        if (this.keyPage != null && pointerMoved()) {
            this.keyPage = null;
        }
        LostTalesUiHitBox[] wheel = wheel(box);
        if (wheel == null) {
            layList(this.query);
            if (this.revealKey) {
                this.list.revealChosen();
            }
            this.revealKey = false;
            LostTalesUiHitBox column = PageRows.column(box);
            this.list.draw(minecraft, column, clipX + (column.left - box.left),
                    clipY + (column.top - box.top), pointerX, pointerY, alpha);
            return;
        }
        if (this.revealKey) {
            for (PageRows section : this.sections) {
                section.revealChosen();
            }
        }
        this.revealKey = false;
        int centreX = (int)Math.floor(box.left + box.width / 2.0D);
        int centreY = (int)Math.floor(box.top + box.height / 2.0D);
        int pointed = pointAt(wheel, pointerX, pointerY);
        List<List<MenuWindow.Entry>> columns = this.keyPage == null ? null
                : walkable();
        int[] walkedAt = columns == null ? null : placeOf(columns, this.keyPage);
        MenuWindow.Entry walked = walkedAt == null ? null
                : columns.get(walkedAt[0]).get(walkedAt[1]);
        int keyPoint = walkedAt == null ? -1 : walkedAt[0];
        drawSpokes(wheel, centreX, centreY, pointed >= 0 ? pointed : keyPoint,
                alpha);
        drawCentre(centreX, centreY, pointed >= 0 || keyPoint >= 0, alpha);
        drawCentreName(minecraft.fontRenderer, walked != null ? walked.label
                        : pointedPage(wheel, pointed),
                centreX, centreY, (int)Math.floor(box.width / 3.0D)
                        - 2 * CELL_GAP, alpha);
        for (int index = 0; index < wheel.length; index++) {
            LostTalesUiHitBox at = wheel[index];
            this.sections[index].draw(minecraft, at,
                    clipX + (at.left - box.left), clipY + (at.top - box.top),
                    index == pointed ? pointerX : Double.NaN,
                    index == pointed ? pointerY : Double.NaN, alpha);
        }
    }

    private static void drawSpokes(LostTalesUiHitBox[] wheel, int centreX,
                                   int centreY, int pointed, int alpha) {
        for (int index = 0; index < wheel.length; index++) {
            LostTalesUiHitBox at = wheel[index];
            int endX = (int)Math.max(at.left, Math.min(at.right() - 1, centreX));
            int endY = (int)Math.max(at.top, Math.min(at.bottom() - 1, centreY));
            int argb = index == pointed
                    ? LostTalesUiInk.argb(LostTalesUiTheme.accentRgb(), alpha)
                    : LostTalesUiInk.argb(LostTalesColors.rgb(LostTalesColors.ROSE_GRAY),
                            alpha * SPOKE_ALPHA / 0xFF);
            drawSpoke(centreX, centreY, endX, endY, argb);
        }
    }

    private static void drawSpoke(int fromX, int fromY, int toX, int toY,
                                  int argb) {
        if ((argb >>> 24) < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        int dx = Math.abs(toX - fromX);
        int dy = -Math.abs(toY - fromY);
        int stepX = fromX < toX ? 1 : -1;
        int stepY = fromY < toY ? 1 : -1;
        int error = dx + dy;
        int x = fromX;
        int y = fromY;
        Tessellator tessellator = LostTalesUiInk.beginQuads(false);
        tessellator.setColorRGBA_I(argb & 0xFFFFFF, argb >>> 24);
        while (true) {
            if (distance(x, y, fromX, fromY) > SPOKE_FROM
                    && distance(x, y, toX, toY) > SPOKE_SHORT) {
                tessellator.addVertex(x, y + 1, 0.0D);
                tessellator.addVertex(x + 1, y + 1, 0.0D);
                tessellator.addVertex(x + 1, y, 0.0D);
                tessellator.addVertex(x, y, 0.0D);
            }
            if (x == toX && y == toY) {
                break;
            }
            int twice = 2 * error;
            if (twice >= dy) {
                error += dy;
                x += stepX;
            }
            if (twice <= dx) {
                error += dx;
                y += stepY;
            }
        }
        LostTalesUiInk.endQuads(tessellator, false);
    }

    private static int distance(int x, int y, int otherX, int otherY) {
        return Math.max(Math.abs(x - otherX), Math.abs(y - otherY));
    }

    private String pointedPage(LostTalesUiHitBox[] wheel, int pointed) {
        if (pointed < 0) {
            return "";
        }
        MenuWindow.Entry under = this.sections[pointed].rowAt(wheel[pointed],
                this.pointerX, this.pointerY);
        return under == null || under.icon == null ? "" : under.label;
    }

    private void drawCentreName(FontRenderer font, String named, int centreX,
                                int centreY, int room, int alpha) {
        long now = System.nanoTime();
        double elapsed = this.centreNanos == 0L ? 0.0D
                : (now - this.centreNanos) / 1.0E9D;
        this.centreNanos = now;
        if (named.length() > 0) {
            this.centreName = named;
        }
        this.centreStrength = Motions.follow(MotionIds.WINDOW_HOVER_FADE,
                this.centreStrength, named.length() > 0 ? 1.0D : 0.0D,
                elapsed);
        int shown = (int)Math.round(alpha * this.centreStrength);
        if (this.centreName.length() == 0
                || shown < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            return;
        }
        int shownWidth = (int)LostTalesUiCutName.shownWidth(
                font.getStringWidth(this.centreName), room);
        int ink = shownWidth - 1;
        int left = centreX - DIAMOND_WIDTH / 2;
        LostTalesUiCutName.drawText(font, this.centreName,
                left + LostTalesUiInk.centredStart(DIAMOND_WIDTH, ink),
                centreY + 3 + LostTalesUiInk.SHADOW_OFFSET + 1 + NAME_GAP,
                room, LostTalesUiInk.IVORY, shown, this, this.centreName,
                named.length() > 0);
    }

    private static void drawCentre(int centreX, int centreY, boolean lit,
                                   int alpha) {
        LostTalesUiInk.beginContent();
        LostTalesUiInk.fillDiamond(centreX + LostTalesUiInk.SHADOW_OFFSET,
                centreY + LostTalesUiInk.SHADOW_OFFSET,
                LostTalesUiInk.argb(LostTalesUiInk.SHADOW,
                        LostTalesUiInk.shadowAlpha(alpha)));
        LostTalesUiInk.fillDiamond(centreX, centreY,
                LostTalesUiInk.argb(lit ? LostTalesUiTheme.accentRgb()
                        : LostTalesColors.rgb(LostTalesColors.ROSE_GRAY), alpha));
        LostTalesUiInk.beginContent();
    }

    @Override
    public boolean acts(LostTalesUiHitBox box, double x, double y) {
        LostTalesUiHitBox[] wheel = wheel(box);
        if (wheel == null) {
            return this.list.acts(PageRows.column(box), x, y);
        }
        int point = pointAt(wheel, x, y);
        return point >= 0 && this.sections[point].acts(wheel[point], x, y);
    }

    @Override
    public String tipAt(LostTalesUiHitBox box, double x, double y) {
        LostTalesUiHitBox[] wheel = wheel(box);
        if (wheel == null) {
            return this.list.tipAt(PageRows.column(box), x, y);
        }
        int point = pointAt(wheel, x, y);
        return point < 0 ? "" : this.sections[point].tipAt(wheel[point], x, y);
    }

    @Override
    public boolean mousePressed(Minecraft minecraft, LostTalesUiHitBox box,
                                double x, double y, int button) {
        LostTalesUiHitBox[] wheel = wheel(box);
        PageRows rows;
        LostTalesUiHitBox at;
        PageCategory heading = null;
        if (wheel == null) {
            rows = this.list;
            at = PageRows.column(box);
            MenuWindow.Entry under = rows.rowAt(at, x, y);
            heading = under == null ? null : this.headings.get(under);
        } else {
            int point = pointAt(wheel, x, y);
            if (point < 0) {
                return false;
            }
            rows = this.sections[point];
            at = wheel[point];
            MenuWindow.Entry under = rows.rowAt(at, x, y);
            heading = under == null ? null : this.headings.get(under);
        }
        if (heading != null) {
            return button == 1 && openCategoryMenu(heading, at, y);
        }
        return rows.press(at, x, y, button);
    }

    private boolean openCategoryMenu(PageCategory category,
                                     LostTalesUiHitBox rows, double y) {
        WindowScreen screen = WindowScreen.current();
        Window window = WindowLayout.windowOf(tab());
        if (screen == null || window == null) {
            return false;
        }
        int rowTop = (int)Math.floor(y);
        SubWindowAnchor anchor = SubWindowAnchor.inward(
                (int)Math.floor(rows.left), rowTop,
                (int)Math.ceil(rows.right()), rowTop + MenuWindow.rowHeight(),
                WindowFrame.find(window.getId()), screen.width, screen.height);
        screen.menus().show(SubWindowKind.CATEGORY, category,
                WindowMenus.hangingFrom(anchor), true);
        return true;
    }

    @Override
    public boolean scroll(LostTalesUiHitBox box, double x, double y,
                          int lines) {
        if (lines == 0) {
            return false;
        }
        LostTalesUiHitBox[] wheel = wheel(box);
        if (wheel == null) {
            if (!PageRows.column(box).contains(x, y)) {
                return false;
            }
            this.list.scroll(lines);
            return true;
        }
        int point = pointAt(wheel, x, y);
        if (point < 0) {
            return false;
        }
        this.sections[point].scroll(lines);
        return true;
    }

    @Override
    public boolean keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
            return openKeyPage();
        }
        boolean vertical = keyCode == Keyboard.KEY_UP
                || keyCode == Keyboard.KEY_DOWN;
        boolean across = keyCode == Keyboard.KEY_LEFT
                || keyCode == Keyboard.KEY_RIGHT;
        if (!vertical && !across) {
            return false;
        }
        int step = keyCode == Keyboard.KEY_UP || keyCode == Keyboard.KEY_LEFT
                ? -1 : 1;
        List<List<MenuWindow.Entry>> columns = walkable();
        int[] at = placeOf(columns, this.keyPage);
        MenuWindow.Entry next = at == null ? firstOf(columns)
                : across ? across(columns, at, step)
                : along(columns, at, step);
        if (next != null) {
            this.keyPage = next.id;
            this.keyPointerX = this.pointerX;
            this.keyPointerY = this.pointerY;
            this.revealKey = true;
        }
        return true;
    }

    private boolean openKeyPage() {
        MenuWindow.Entry walked = rowOf(walkable(), this.keyPage);
        WindowScreen screen = WindowScreen.current();
        if (walked == null || screen == null) {
            return false;
        }
        screen.openFromNewPage(tab(), walked.icon);
        return true;
    }

    private boolean pointerMoved() {
        if (Double.isNaN(this.keyPointerX)) {
            return !Double.isNaN(this.pointerX);
        }
        return !(Math.abs(this.pointerX - this.keyPointerX) < 1.0D
                && Math.abs(this.pointerY - this.keyPointerY) < 1.0D);
    }

    private List<List<MenuWindow.Entry>> walkable() {
        List<MenuWindow.Entry> pages = pages(this.query);
        List<List<MenuWindow.Entry>> columns =
                new ArrayList<List<MenuWindow.Entry>>();
        for (PageCategory[] point : POINTS) {
            List<MenuWindow.Entry> own = new ArrayList<MenuWindow.Entry>();
            for (PageCategory category : point) {
                for (MenuWindow.Entry row : TabMenus.rowsOf(pages, category)) {
                    if (row.icon != null && row.isTakeable()) {
                        own.add(row);
                    }
                }
            }
            columns.add(own);
        }
        return columns;
    }


    private static int[] placeOf(List<List<MenuWindow.Entry>> columns,
                                 String id) {
        if (id == null) {
            return null;
        }
        for (int point = 0; point < columns.size(); point++) {
            List<MenuWindow.Entry> rows = columns.get(point);
            for (int place = 0; place < rows.size(); place++) {
                if (rows.get(place).id.equals(id)) {
                    return new int[] {point, place};
                }
            }
        }
        return null;
    }

    private static MenuWindow.Entry rowOf(List<List<MenuWindow.Entry>> columns,
                                          String id) {
        int[] at = placeOf(columns, id);
        return at == null ? null : columns.get(at[0]).get(at[1]);
    }

    private static MenuWindow.Entry firstOf(List<List<MenuWindow.Entry>> columns) {
        for (List<MenuWindow.Entry> rows : columns) {
            if (!rows.isEmpty()) {
                return rows.get(0);
            }
        }
        return null;
    }

    private static MenuWindow.Entry along(List<List<MenuWindow.Entry>> columns,
                                          int[] at, int step) {
        List<MenuWindow.Entry> all = new ArrayList<MenuWindow.Entry>();
        int index = 0;
        for (int point = 0; point < columns.size(); point++) {
            if (point < at[0]) {
                index += columns.get(point).size();
            }
            all.addAll(columns.get(point));
        }
        index += at[1];
        return all.get(Math.max(0, Math.min(all.size() - 1, index + step)));
    }

    private static MenuWindow.Entry across(List<List<MenuWindow.Entry>> columns,
                                           int[] at, int step) {
        int count = columns.size();
        for (int turn = 1; turn < count; turn++) {
            List<MenuWindow.Entry> rows = columns.get(
                    ((at[0] + step * turn) % count + count) % count);
            if (!rows.isEmpty()) {
                return rows.get(Math.min(at[1], rows.size() - 1));
            }
        }
        return columns.get(at[0]).get(at[1]);
    }

    @Override
    public int tone() {
        return LostTalesColors.rgb(LostTalesColors.PARCHMENT);
    }

    @Override
    public List<PageKeys.Area> keyAreas() {
        return PageKeys.pageArea("gui.losttales.page.new_page",
                PageKeys.pageKey(PAGE_ID, "open", PageKeys.CLICK),
                PageKeys.pageKey(PAGE_ID, "category", PageKeys.RIGHT_CLICK),
                PageKeys.pageKey(PAGE_ID, "wheel", PageKeys.WHEEL),
                PageKeys.pageKey(PAGE_ID, "walk", Keyboard.KEY_UP,
                        PageKeys.OR, Keyboard.KEY_DOWN),
                PageKeys.pageKey(PAGE_ID, "round", Keyboard.KEY_LEFT,
                        PageKeys.OR, Keyboard.KEY_RIGHT),
                PageKeys.pageKey(PAGE_ID, "take", Keyboard.KEY_RETURN));
    }

    @Override
    public String searchPrompt() {
        return StatCollector.translateToLocal("gui.losttales.new_page.search");
    }

    @Override
    public void search(String words) {
        String next = words == null ? "" : words.trim();
        if (!next.equals(this.query)) {
            this.query = next;
            this.list.toTop();
        }
    }

    @Override
    public int found() {
        if (this.query.length() == 0) {
            return -1;
        }
        int found = 0;
        for (MenuWindow.Entry row : pages(this.query)) {
            if (row.icon != null) {
                found++;
            }
        }
        return found;
    }
}
