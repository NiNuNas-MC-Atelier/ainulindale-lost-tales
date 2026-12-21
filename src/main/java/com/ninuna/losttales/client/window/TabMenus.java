package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.StatCollector;
import org.lwjgl.input.Keyboard;

final class TabMenus {
    private static final String ENTRY_PIN_HUD = "window:pin_hud";
    private static final String ENTRY_PIN_GUI = "window:pin_gui";
    private static final String ENTRY_OPEN_PREFIX = "open:";
    private static final String ENTRY_FIND_PREFIX = "find:";
    private static final String ENTRY_WINDOW_RESET = "window_reset";
    private static final String ENTRY_SNAP_LAYOUTS = "window:snap_layouts";
    private static final String SPLIT_VIEW = "split_view";
    private static final String SPLIT_WITH_PREFIX = "split_with:";
    private static final String SPLIT_OPEN_PREFIX = "split_open:";
    private static final String SPLIT_SWAP = "split:swap";
    private static final String SPLIT_TURN = "split:turn";
    private static final String SPLIT_CLOSE_FIRST = "split:close_first";
    private static final String SPLIT_CLOSE_SECOND = "split:close_second";
    private static final String SPLIT_SEPARATE = "split:separate";
    private static final String SETTINGS_PREFIX = "settings:";
    private static final String SETTINGS_NONE = "settings";
    private static final String STRIP_PANEL = "strip:panel";
    private static final String STRIP_BORDERLESS = "strip:borderless";
    private static final String STRIP_MEMBERS = "strip:members";
    private static final String STRIP_SEARCH = "strip:search";
    private static final String STRIP_HELP = "strip:help";
    private static final String TAB_DUPLICATE = "tab:duplicate";

    private final WindowScreen screen;
    private final WindowMenus menus;

    TabMenus(WindowScreen screen, WindowMenus menus) {
        this.screen = screen;
        this.menus = menus;
        menus.register(SubWindowKind.TAB, new TabSource());
        menus.register(SubWindowKind.OVERFLOW, new OverflowSource());
        menus.register(SubWindowKind.PICK, new PickSource());
        menus.register(SubWindowKind.SPLIT, new SplitSource());
        menus.register(SubWindowKind.WINDOW, new WindowSource());
        menus.register(SubWindowKind.CATEGORY, new CategorySource());
        menus.register(SubWindowKind.CATEGORY_PICK, new CategoryPickSource());
        menus.register(SubWindowKind.TAB_SEARCH, new SearchSource(
                SubWindowKind.TAB_SEARCH));
        menus.register(SubWindowKind.SWITCHER, new SearchSource(
                SubWindowKind.SWITCHER));
        menus.register(SubWindowKind.HELP, new HelpSource());
    }

    void showTabMenu(WindowPage tab, SubWindowAnchor anchor, boolean toggle) {
        if (tab != null) {
            this.menus.show(SubWindowKind.TAB, tab,
                    WindowMenus.hangingFrom(anchor), toggle);
        }
    }

    static List<MenuWindow.Entry> stripRows(WindowPage tab) {
        List<MenuWindow.Entry> rows = new ArrayList<MenuWindow.Entry>();
        ToolStrip.Panel panel = tab.panel();
        if (panel != null) {
            rows.add(new MenuWindow.Entry(STRIP_PANEL,
                    StatCollector.translateToLocal(tab.isPanelOut()
                            ? panel.hideKey : panel.showKey))
                    .withSprite(panel.glyph, panel.litGlyph, tab.isPanelOut()));
        }
        List<MenuWindow.Entry> options = optionRows(tab.options());
        if (!options.isEmpty()) {
            if (!rows.isEmpty()) {
                rows.add(MenuWindow.Entry.separator());
            }
            rows.addAll(options);
        }
        if (!rows.isEmpty()) {
            rows.add(MenuWindow.Entry.separator());
        }
        rows.add(settingsRow(tab));
        rows.add(splitViewRow(tab));
        rows.add(duplicateRow(tab));
        rows.add(new MenuWindow.Entry(STRIP_BORDERLESS,
                StatCollector.translateToLocal("gui.losttales.window.option.borderless"))
                .withSprite(LostTalesUiSheet.FULLSCREEN,
                        LostTalesUiSheet.FULLSCREEN_HOVER, false)
                .withKeys(PageKeys.keysOf(Keyboard.KEY_LMENU, PageKeys.PLUS,
                        Keyboard.KEY_RETURN)));
        if (tab.hasMemberList()) {
            rows.add(new MenuWindow.Entry(STRIP_MEMBERS,
                    StatCollector.translateToLocal(tab.isMemberListOut()
                            ? "gui.losttales.window.members.hide"
                            : "gui.losttales.window.members.show"))
                    .withSprite(LostTalesUiSheet.MEMBERS,
                            LostTalesUiSheet.MEMBERS_HOVER, tab.isMemberListOut()));
        }
        String prompt = tab.searchPrompt();
        rows.add(new MenuWindow.Entry(STRIP_SEARCH, prompt.length() > 0 ? prompt
                : StatCollector.translateToLocal("gui.losttales.window.option.search"))
                .withSprite(LostTalesUiSheet.SEARCH,
                        LostTalesUiSheet.SEARCH_HOVER, false)
                .withKeys(PageKeys.keysOf(PageKeys.COMMAND, PageKeys.PLUS,
                        Keyboard.KEY_F))
                .unavailable(tab.searchUnavailable()));
        rows.add(new MenuWindow.Entry(STRIP_HELP,
                StatCollector.translateToLocal(
                        "gui.losttales.window.option.help"))
                .withSprite(LostTalesUiSheet.QUESTION,
                        LostTalesUiSheet.QUESTION_LIT, false)
                .withKeys(PageKeys.keysOf(Keyboard.KEY_F1)));
        return rows;
    }

    static boolean canSplit(WindowPage tab) {
        Window window = WindowLayout.windowOf(tab);
        if (window == null) {
            return false;
        }
        if (window.splitOf(tab) != null) {
            return true;
        }
        for (Window from : WindowLayout.windows()) {
            for (WindowPage other : from.getTabs()) {
                if (canSplitWith(window, tab, from, other)) {
                    return true;
                }
            }
        }
        return offersAnyPage(WindowScreen.current());
    }

    private static boolean canSplitWith(Window window, WindowPage tab,
                                        Window from, WindowPage other) {
        return !other.equals(tab) && from.splitOf(other) == null
                && (from == window || !from.isLocked())
                && WindowView.isShown(other);
    }

    static List<MenuWindow.Entry> splitRows(WindowPage tab) {
        List<MenuWindow.Entry> rows = new ArrayList<MenuWindow.Entry>();
        Window window = WindowLayout.windowOf(tab);
        if (window == null) {
            return rows;
        }
        WindowSplit split = window.splitOf(tab);
        if (split != null) {
            boolean stacked = split.isStacked();
            rows.add(splitRow(SPLIT_SWAP, "gui.losttales.window.split.swap", window));
            rows.add(splitRow(SPLIT_TURN, stacked
                    ? "gui.losttales.window.split.side_by_side"
                    : "gui.losttales.window.split.one_over_other", window));
            rows.add(splitRow(SPLIT_CLOSE_FIRST, stacked ? "gui.losttales.window.split.close_top"
                    : "gui.losttales.window.split.close_left", window));
            rows.add(splitRow(SPLIT_CLOSE_SECOND, stacked ? "gui.losttales.window.split.close_bottom"
                    : "gui.losttales.window.split.close_right", window));
            rows.add(splitRow(SPLIT_SEPARATE, "gui.losttales.window.split.separate", window));
            return rows;
        }
        List<MenuWindow.Entry> here = new ArrayList<MenuWindow.Entry>();
        List<MenuWindow.Entry> elsewhere = new ArrayList<MenuWindow.Entry>();
        for (Window from : WindowLayout.windows()) {
            for (WindowPage other : from.getTabs()) {
                if (canSplitWith(window, tab, from, other)) {
                    (from == window ? here : elsewhere).add(heldWhileLocked(
                            new MenuWindow.Entry(SPLIT_WITH_PREFIX + other.id(),
                                    other.title(), false, other.tone(), other),
                            window));
                }
            }
        }
        WindowMenus.addSection(rows, StatCollector.translateToLocal(
                "gui.losttales.window.split.here"), here);
        WindowMenus.addSection(rows, StatCollector.translateToLocal(
                "gui.losttales.window.split.elsewhere"), elsewhere);
        if (rows.isEmpty()) {
            rows.add(MenuWindow.Entry.passive(StatCollector.translateToLocalFormatted(
                    "gui.losttales.window.split.nothing", tab.title())));
        }
        return rows;
    }

    private static MenuWindow.Entry splitViewRow(WindowPage tab) {
        Window window = WindowLayout.windowOf(tab);
        MenuWindow.Entry row = new MenuWindow.Entry(SPLIT_VIEW,
                StatCollector.translateToLocal("gui.losttales.window.split.title"))
                .withSprite(LostTalesUiSheet.SPLIT, LostTalesUiSheet.SPLIT_LIT,
                        window != null && window.splitOf(tab) != null);
        if (!canSplit(tab)) {
            return row.unavailable(StatCollector.translateToLocalFormatted(
                    "gui.losttales.window.split.nothing", tab.title()));
        }
        return heldWhileLocked(row, window);
    }

    private static MenuWindow.Entry duplicateRow(WindowPage tab) {
        MenuWindow.Entry row = new MenuWindow.Entry(TAB_DUPLICATE,
                StatCollector.translateToLocal("gui.losttales.window.tab.duplicate"))
                .withSprite(LostTalesUiSheet.COPY, LostTalesUiSheet.COPY_HOVER,
                        false);
        return tab.opensMoreThanOnce() ? row
                : row.unavailable(StatCollector.translateToLocalFormatted(
                        "gui.losttales.window.tab.duplicate.once", tab.title()));
    }

    void toggleSplit(WindowPage tab, WindowMenus.FirstPlace place) {
        if (tab != null && canSplit(tab)) {
            this.menus.show(SubWindowKind.SPLIT, tab, place, true);
        }
    }

    boolean splitOut(WindowPage tab) {
        return tab != null && this.menus.isOpenFor(SubWindowKind.SPLIT, tab);
    }

    private static MenuWindow.Entry splitRow(String id, String labelKey, Window window) {
        return heldWhileLocked(new MenuWindow.Entry(id,
                StatCollector.translateToLocal(labelKey)), window);
    }

    private static void actOnSplit(WindowPage tab, String id) {
        Window window = WindowLayout.windowOf(tab);
        WindowSplit split = window == null ? null : window.splitOf(tab);
        if (id.startsWith(SPLIT_WITH_PREFIX)) {
            WindowPage other = openTab(id.substring(SPLIT_WITH_PREFIX.length()));
            if (other != null) {
                WindowLayout.split(tab, other);
            }
        } else if (split == null) {
            return;
        } else if (SPLIT_SWAP.equals(id)) {
            WindowLayout.swapSides(tab);
        } else if (SPLIT_TURN.equals(id)) {
            WindowLayout.turnSplit(tab, !split.isStacked());
        } else if (SPLIT_CLOSE_FIRST.equals(id)) {
            WindowLayout.close(split.first());
        } else if (SPLIT_CLOSE_SECOND.equals(id)) {
            WindowLayout.close(split.second());
        } else if (SPLIT_SEPARATE.equals(id)) {
            WindowLayout.separate(tab);
        }
    }

    private void openBeside(WindowPage tab, WindowPage page) {
        Window window = WindowLayout.windowOf(tab);
        if (page == null || window == null || window.isLocked()) {
            return;
        }
        WindowPage opened = WindowLayout.openCopy(page, window.getId());
        if (opened != null && WindowLayout.split(tab, opened)) {
            this.screen.jumpToTab(opened);
        }
    }

    private static WindowPage openTab(String id) {
        for (Window window : WindowLayout.windows()) {
            for (WindowPage each : window.getTabs()) {
                if (each.id().equals(id)) {
                    return each;
                }
            }
        }
        return null;
    }

    void toggleSettings(WindowPage tab, SubWindowAnchor anchor) {
        Settings.Place place = tab == null ? null : tab.settingsPlace();
        if (place != null) {
            this.screen.settings().toggle(place,
                    WindowMenus.hangingFrom(anchor));
        }
    }

    void toggleHelp(WindowPage tab, SubWindowAnchor anchor) {
        if (tab == null) {
            return;
        }
        Window window = WindowLayout.windowOf(tab);
        this.menus.show(SubWindowKind.HELP, tab, anchor != null
                        ? WindowMenus.hangingFrom(anchor)
                        : WindowMenus.centredIn(window == null ? null
                                : window.getId()), true);
    }

    boolean helpOut(WindowPage tab) {
        return tab != null && this.menus.isOpenFor(SubWindowKind.HELP, tab);
    }

    void toggleOverflow(WindowPage tab, SubWindowAnchor anchor) {
        if (tab != null && !ToolStrip.leftOut(tab).isEmpty()) {
            this.menus.show(SubWindowKind.OVERFLOW, tab,
                    WindowMenus.hangingFrom(anchor), true);
        }
    }

    boolean overflowOut(WindowPage tab) {
        return tab != null && this.menus.isOpenFor(SubWindowKind.OVERFLOW, tab);
    }

    boolean optionsOut(WindowPage tab) {
        return tab != null && this.menus.isOpenFor(SubWindowKind.TAB, tab);
    }

    void toggleOption(WindowPage tab, PageOption option,
                      WindowMenus.FirstPlace place) {
        if (tab == null || option == null) {
            return;
        }
        if (option.kind == PageOption.Kind.PICK) {
            this.menus.show(SubWindowKind.PICK, new Picking(tab, option.id),
                    place, true);
        } else if (option.kind == PageOption.Kind.OPENS) {
            this.menus.show(option.opens(), tab, place, true);
        }
    }

    static boolean opensSomething(PageOption option) {
        return option != null && (option.kind == PageOption.Kind.PICK
                || option.kind == PageOption.Kind.OPENS);
    }

    String optionOut(WindowPage tab) {
        if (tab == null) {
            return "";
        }
        for (PageOption option : tab.options()) {
            if (option.kind == PageOption.Kind.OPENS
                    && this.menus.isOpenFor(option.opens(), tab)) {
                return option.id;
            }
        }
        if (!this.menus.isOpen(SubWindowKind.PICK)) {
            return "";
        }
        Object about = this.menus.menu(SubWindowKind.PICK).about();
        return about instanceof Picking && ((Picking)about).tab.equals(tab)
                ? ((Picking)about).optionId : "";
    }

    private static PageOption optionOf(WindowPage tab, String id) {
        for (PageOption option : tab.options()) {
            if (option.id.equals(id)) {
                return option;
            }
        }
        return null;
    }

    boolean settingsOut(WindowPage tab) {
        Settings.Place place = tab == null ? null : tab.settingsPlace();
        return place != null
                && this.menus.isOpenFor(SubWindowKind.SETTINGS, place);
    }

    private static MenuWindow.Entry settingsRow(Settings.Place place) {
        return new MenuWindow.Entry(SETTINGS_PREFIX + place.name(),
                StatCollector.translateToLocal(place.titleKey)).withSprite(
                LostTalesUiSheet.COG, LostTalesUiSheet.COG_HOVER, false);
    }

    private static MenuWindow.Entry settingsRow(WindowPage tab) {
        if (tab.settingsPlace() != null) {
            return settingsRow(tab.settingsPlace());
        }
        return new MenuWindow.Entry(SETTINGS_NONE,
                StatCollector.translateToLocal("gui.losttales.window.option.settings"))
                .withSprite(LostTalesUiSheet.COG, LostTalesUiSheet.COG_HOVER, false)
                .unavailable(StatCollector.translateToLocalFormatted(
                        "gui.losttales.window.cog.nothing", tab.title()));
    }

    static List<MenuWindow.Entry> optionRows(List<PageOption> options) {
        List<MenuWindow.Entry> rows = new ArrayList<MenuWindow.Entry>();
        String group = null;
        for (PageOption option : options) {
            if (!option.group().equals(group)) {
                if (group != null) {
                    rows.add(MenuWindow.Entry.separator());
                }
                group = option.group();
                if (option.headingKey().length() > 0) {
                    rows.add(MenuWindow.Entry.header(
                            StatCollector.translateToLocal(option.headingKey())));
                }
            }
            rows.add(option.row());
        }
        return rows;
    }

    private void toggleSettingsBeside(MenuWindow.Entry entry,
                                      SubWindow menuWindow) {
        this.screen.settings().toggle(Settings.Place.valueOf(
                entry.id.substring(SETTINGS_PREFIX.length())),
                WindowMenus.besideWindow(menuWindow));
    }

    private static MenuWindow.Entry pinRow(String id, String labelKey,
                                           boolean on) {
        return new MenuWindow.Entry(id,
                StatCollector.translateToLocal(labelKey)).withValue(
                StatCollector.translateToLocal(on
                        ? "gui.losttales.window.settings.on"
                        : "gui.losttales.window.settings.off"))
                .withSprite(LostTalesUiSheet.PIN, LostTalesUiSheet.PIN_LIT, on);
    }

    private static MenuWindow.Entry heldWhileLocked(MenuWindow.Entry row,
                                                    Window window) {
        return window != null && window.isLocked() ? row.held() : row;
    }

    void showWindowMenu(Window window, SubWindowAnchor anchor,
                        boolean toggle) {
        if (window != null) {
            this.menus.show(SubWindowKind.WINDOW, window.getId(),
                    WindowMenus.hangingFrom(anchor), toggle);
        }
    }

    void toggleSearch(Window window, SubWindowAnchor anchor) {
        String windowId = window == null ? null : window.getId();
        this.menus.show(SubWindowKind.TAB_SEARCH, windowId,
                placeFor(windowId, anchor), true);
    }

    private WindowMenus.FirstPlace placeFor(String windowId,
                                            SubWindowAnchor anchor) {
        if (anchor != null) {
            return WindowMenus.hangingFrom(anchor);
        }
        return windowId == null ? WindowMenus.centredIn(null)
                : WindowMenus.hangingFrom(keyboardAnchor(windowId));
    }

    void toggleSwitcher(Window window) {
        String windowId = window == null ? null : window.getId();
        this.menus.show(SubWindowKind.SWITCHER, windowId,
                WindowMenus.centredIn(windowId), true);
    }

    private SubWindowAnchor keyboardAnchor(String windowId) {
        WindowFrame frame = WindowFrame.find(windowId);
        if (frame == null || !frame.drawn) {
            return null;
        }
        int left = (int)Math.floor(frame.drawnLeft()) + 2;
        int rowBottom = (int)Math.floor(frame.tabRowBottom());
        return SubWindowAnchor.inward(left, TabRow.rowTop(rowBottom),
                left + 8, rowBottom, frame, this.screen.width,
                this.screen.height);
    }

    List<MenuWindow.Entry> pageRows(String filter) {
        return byCategory(everyPage(this.screen, filter));
    }

    static List<MenuWindow.Entry> everyPage(WindowScreen screen, String filter) {
        List<MenuWindow.Entry> rows = new ArrayList<MenuWindow.Entry>();
        if (screen != null) {
            for (ScreenPart part : screen.parts()) {
                part.addEveryPage(rows, filter);
            }
        }
        for (WindowPages.Page page : WindowPages.all()) {
            if (offers(page, filter)) {
                OtherPage tab = page.tab();
                rows.add(new MenuWindow.Entry(tab.id(), page.title(), false,
                        -1, tab));
            }
        }
        return rows;
    }

    private static boolean offers(WindowPages.Page page, String filter) {
        return WindowPages.isOffered(page)
                && page.category() != PageCategory.NEW_PAGE
                && WindowMenus.matchesFilter(page.title(), filter);
    }

    static boolean offersAnyPage(WindowScreen screen) {
        for (WindowPages.Page page : WindowPages.all()) {
            if (offers(page, "")) {
                return true;
            }
        }
        return !everyPage(screen, "").isEmpty();
    }

    static List<MenuWindow.Entry> byCategory(List<MenuWindow.Entry> rows) {
        List<MenuWindow.Entry> entries = new ArrayList<MenuWindow.Entry>();
        for (PageCategory category : PageCategory.values()) {
            if (category.parent() != null) {
                continue;
            }
            List<MenuWindow.Entry> own = rowsOf(rows, category);
            List<PageCategory> subs = new ArrayList<PageCategory>();
            for (PageCategory sub : PageCategory.values()) {
                if (sub.parent() == category && !rowsOf(rows, sub).isEmpty()) {
                    subs.add(sub);
                }
            }
            if (own.isEmpty() && subs.isEmpty()) {
                continue;
            }
            entries.add(MenuWindow.Entry.header(category.title()));
            entries.addAll(own);
            for (PageCategory sub : subs) {
                entries.add(MenuWindow.Entry.header(sub.title()));
                entries.addAll(rowsOf(rows, sub));
            }
        }
        return entries;
    }

    static List<MenuWindow.Entry> rowsOf(List<MenuWindow.Entry> rows,
                                         PageCategory category) {
        List<MenuWindow.Entry> of = new ArrayList<MenuWindow.Entry>();
        for (MenuWindow.Entry row : rows) {
            if (row.icon != null && row.icon.category() == category) {
                of.add(row);
            }
        }
        return of;
    }

    private List<MenuWindow.Entry> searchRows(String filter,
                                              boolean findInPages) {
        List<MenuWindow.Entry> entries = new ArrayList<MenuWindow.Entry>();
        List<MenuWindow.Entry> open = new ArrayList<MenuWindow.Entry>();
        for (Window window : WindowLayout.windows()) {
            for (WindowPage tab : window.getTabs()) {
                String name = tab.title();
                if (tab.isAvailable() && tab.answers(filter)) {
                    open.add(new MenuWindow.Entry(ENTRY_OPEN_PREFIX + tab.id(),
                            name, tab.isMuted(), tab.tone(), tab));
                }
            }
        }
        WindowMenus.addSection(entries, StatCollector.translateToLocal(
                "gui.losttales.window.search.open"), open);
        entries.addAll(pageRows(filter));
        if (findInPages && filter.trim().length() > 0) {
            for (WindowPages.Page page : WindowPages.all()) {
                addFound(entries, page, filter.trim());
            }
        }
        if (entries.isEmpty()) {
            entries.add(MenuWindow.Entry.passive(StatCollector.translateToLocal(
                    findInPages ? "gui.losttales.window.switcher.none"
                            : "gui.losttales.window.search.none")));
        }
        return entries;
    }

    private static void addFound(List<MenuWindow.Entry> entries,
                                 WindowPages.Page page, String words) {
        PageContent content = page.content();
        if (!page.tab().isAvailable() || content.findHeading().length() == 0) {
            return;
        }
        List<MenuWindow.Entry> found = new ArrayList<MenuWindow.Entry>();
        for (MenuWindow.Entry row : content.find(words)) {
            found.add(row.renamed(ENTRY_FIND_PREFIX + page.id + ":" + row.id));
        }
        WindowMenus.addSection(entries, StatCollector.translateToLocal(
                content.findHeading()), found);
    }

    private void openFromNewPage(String windowId, MenuWindow.Entry entry) {
        WindowPage opened = WindowLayout.openCopy(
                WindowPage.fromId(entry.id), windowId);
        if (opened != null) {
            this.screen.jumpToTab(opened);
        }
    }

    private final class TabSource extends WindowMenus.Source {
        @Override
        public boolean stillStands(MenuWindow menu) {
            return menu.about() instanceof WindowPage
                    && WindowLayout.isOpen((WindowPage)menu.about());
        }

        @Override
        public void rebuild(MenuWindow menu) {
            WindowPage tab = (WindowPage)menu.about();
            menu.setTitle(tab.optionsTitle(), LostTalesUiSheet.MORE);
            menu.setRows(stripRows(tab));
        }

        @Override
        public boolean act(MenuWindow menu, MenuWindow.Entry entry,
                           SubWindow window, boolean back) {
            if (entry.id.startsWith(SETTINGS_PREFIX)) {
                toggleSettingsBeside(entry, window);
                return true;
            }
            WindowPage tab = (WindowPage)menu.about();
            if (SPLIT_VIEW.equals(entry.id)) {
                toggleSplit(tab, WindowMenus.besideWindow(window));
                return true;
            }
            if (STRIP_PANEL.equals(entry.id)) {
                tab.togglePanel();
                return true;
            }
            if (STRIP_MEMBERS.equals(entry.id)) {
                tab.toggleMemberList();
                return true;
            }
            if (STRIP_HELP.equals(entry.id)) {
                TabMenus.this.menus.show(SubWindowKind.HELP, tab,
                        WindowMenus.besideWindow(window), true);
                return true;
            }
            if (TAB_DUPLICATE.equals(entry.id)) {
                TabMenus.this.screen.duplicate(tab);
                return false;
            }
            Window held = WindowLayout.windowOf(tab);
            if (STRIP_BORDERLESS.equals(entry.id)) {
                TabMenus.this.screen.toggleBorderless(held);
                return false;
            }
            if (STRIP_SEARCH.equals(entry.id)) {
                if (held != null) {
                    TabMenus.this.screen.searchIn(held);
                }
                return false;
            }
            PageOption option = optionOf(tab, entry.id);
            if (opensSomething(option)) {
                toggleOption(tab, option, WindowMenus.besideWindow(window));
                return true;
            }
            return tab.takeOption(entry.id);
        }
    }

    private final class OverflowSource extends WindowMenus.Source {
        @Override
        public boolean stillStands(MenuWindow menu) {
            return menu.about() instanceof WindowPage
                    && WindowLayout.isOpen((WindowPage)menu.about());
        }

        @Override
        public void rebuild(MenuWindow menu) {
            WindowPage tab = (WindowPage)menu.about();
            menu.setTitle(StatCollector.translateToLocal(
                    "gui.losttales.window.option.more"),
                    LostTalesUiSheet.CHEVRON_1);
            menu.setRows(optionRows(ToolStrip.leftOut(tab)));
        }

        @Override
        public boolean act(MenuWindow menu, MenuWindow.Entry entry,
                           SubWindow window, boolean back) {
            WindowPage tab = (WindowPage)menu.about();
            PageOption option = optionOf(tab, entry.id);
            if (opensSomething(option)) {
                toggleOption(tab, option, WindowMenus.besideWindow(window));
                return true;
            }
            return tab.takeOption(entry.id);
        }
    }

    private static final class Picking {
        final WindowPage tab;
        final String optionId;

        Picking(WindowPage tab, String optionId) {
            this.tab = tab;
            this.optionId = optionId;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Picking)) {
                return false;
            }
            Picking picking = (Picking)other;
            return this.tab.equals(picking.tab)
                    && this.optionId.equals(picking.optionId);
        }

        @Override
        public int hashCode() {
            return this.tab.hashCode() * 31 + this.optionId.hashCode();
        }
    }

    private final class PickSource extends WindowMenus.Source {
        @Override
        public boolean stillStands(MenuWindow menu) {
            if (!(menu.about() instanceof Picking)) {
                return false;
            }
            Picking picking = (Picking)menu.about();
            return WindowLayout.isOpen(picking.tab)
                    && optionOf(picking.tab, picking.optionId) != null;
        }

        @Override
        public void rebuild(MenuWindow menu) {
            Picking picking = (Picking)menu.about();
            PageOption option = optionOf(picking.tab, picking.optionId);
            List<MenuWindow.Entry> rows = new ArrayList<MenuWindow.Entry>();
            if (option != null) {
                menu.setTitle(option.label, option.glyph.sprite());
                for (PageOption word : option.choices()) {
                    rows.add(word.row());
                }
                if (option.settings() != null) {
                    rows.add(MenuWindow.Entry.separator());
                    rows.addAll(TabMenus.this.screen.settings()
                            .placeRows(option.settings()));
                }
            }
            menu.setRows(rows);
        }

        @Override
        public boolean takesBack() {
            return true;
        }

        @Override
        public boolean act(MenuWindow menu, MenuWindow.Entry entry,
                           SubWindow window, boolean back) {
            return act(menu, entry, null, window, back);
        }

        @Override
        public boolean act(MenuWindow menu, MenuWindow.Entry entry,
                           String part, SubWindow window, boolean back) {
            Picking picking = (Picking)menu.about();
            PageOption option = optionOf(picking.tab, picking.optionId);
            if (option != null && option.settings() != null
                    && Settings.isPlaceRow(entry)) {
                TabMenus.this.screen.settings().takeInPlace(option.settings(),
                        entry, part, window, back);
                return true;
            }
            if (back) {
                return true;
            }
            boolean stays = picking.tab.takeOption(entry.id);
            TabMenus.this.menus.rebuildIfOpen(SubWindowKind.TAB);
            return stays;
        }
    }

    private final class SplitSource extends WindowMenus.Source {
        @Override
        public boolean stillStands(MenuWindow menu) {
            return menu.about() instanceof WindowPage
                    && WindowLayout.isOpen((WindowPage)menu.about());
        }

        @Override
        public void rebuild(MenuWindow menu) {
            WindowPage tab = (WindowPage)menu.about();
            menu.setTitle(StatCollector.translateToLocal(
                    "gui.losttales.window.split.title"), LostTalesUiSheet.SPLIT);
            List<MenuWindow.Entry> rows = splitRows(tab);
            Window window = WindowLayout.windowOf(tab);
            if (window != null && window.splitOf(tab) == null) {
                addOpenBeside(rows, window);
            }
            menu.setRows(rows);
        }

        private void addOpenBeside(List<MenuWindow.Entry> rows, Window window) {
            List<MenuWindow.Entry> closed = new ArrayList<MenuWindow.Entry>();
            for (MenuWindow.Entry row : pageRows("")) {
                if (!row.header && !row.separator && !row.passive) {
                    closed.add(heldWhileLocked(
                            row.renamed(SPLIT_OPEN_PREFIX + row.id), window));
                }
            }
            if (closed.isEmpty()) {
                return;
            }
            if (rows.size() == 1 && rows.get(0).passive) {
                rows.clear();
            }
            WindowMenus.addSection(rows, StatCollector.translateToLocal(
                    "gui.losttales.window.split.open_beside"), closed);
        }

        @Override
        public boolean act(MenuWindow menu, MenuWindow.Entry entry,
                           SubWindow window, boolean back) {
            WindowPage tab = (WindowPage)menu.about();
            if (entry.id.startsWith(SPLIT_OPEN_PREFIX)) {
                openBeside(tab, WindowPage.fromId(
                        entry.id.substring(SPLIT_OPEN_PREFIX.length())));
                return false;
            }
            actOnSplit(tab, entry.id);
            TabMenus.this.menus.rebuildIfOpen(SubWindowKind.TAB);
            return SPLIT_SWAP.equals(entry.id) || SPLIT_TURN.equals(entry.id);
        }
    }

    private final class HelpSource extends WindowMenus.Source {
        private static final int VISIBLE_ROWS = 20;

        @Override
        public boolean stillStands(MenuWindow menu) {
            return menu.about() instanceof WindowPage
                    && WindowLayout.isOpen((WindowPage)menu.about());
        }

        @Override
        public void prepare(MenuWindow menu) {
            menu.openField(StatCollector.translateToLocal(
                            "gui.losttales.window.help.search"),
                    new int[] {Keyboard.KEY_F1}, LostTalesUiSheet.SEARCH,
                    MenuWindow.MAX_FILTER_LENGTH, false);
            menu.setVisibleRows(VISIBLE_ROWS);
        }

        @Override
        public void rebuild(MenuWindow menu) {
            WindowPage tab = (WindowPage)menu.about();
            menu.setTitle(StatCollector.translateToLocal(
                    "gui.losttales.window.help.title"),
                    LostTalesUiSheet.QUESTION);
            PageHelp help = tab.help();
            List<PageKeys.Area> areas =
                    new ArrayList<PageKeys.Area>(help.areas);
            areas.addAll(PageKeys.windowAreas());
            String filter = menu.filter().trim();
            List<MenuWindow.Entry> rows = new ArrayList<MenuWindow.Entry>();
            if (filter.length() == 0) {
                for (String paragraph : help.guide) {
                    rows.add(MenuWindow.Entry.note(paragraph));
                }
                if (!rows.isEmpty()) {
                    rows.add(MenuWindow.Entry.separator());
                }
            }
            List<MenuWindow.Entry> keys = PageKeys.rows(areas, filter);
            if (keys.isEmpty()) {
                rows.add(MenuWindow.Entry.passive(StatCollector.translateToLocal(
                        "gui.losttales.window.help.none")));
            }
            rows.addAll(keys);
            menu.setRows(rows);
        }

        @Override
        public boolean readsAsTyped() {
            return true;
        }

        @Override
        public boolean act(MenuWindow menu, MenuWindow.Entry entry,
                           SubWindow window, boolean back) {
            return true;
        }
    }

    private final class WindowSource extends WindowMenus.Source {
        @Override
        public boolean stillStands(MenuWindow menu) {
            Window window = menu.about() instanceof String
                    ? WindowLayout.window((String)menu.about()) : null;
            return window != null;
        }

        @Override
        public void rebuild(MenuWindow menu) {
            Window window = WindowLayout.window((String)menu.about());
            menu.setTitle(StatCollector.translateToLocal(
                    "gui.losttales.window.menu"), LostTalesUiSheet.MORE);
            List<MenuWindow.Entry> entries = new ArrayList<MenuWindow.Entry>(6);
            if (window != null) {
                entries.add(pinRow(ENTRY_PIN_HUD,
                        "gui.losttales.window.menu.pin_hud",
                        window.isPinnedToHud()));
                entries.add(pinRow(ENTRY_PIN_GUI,
                        "gui.losttales.window.menu.pin_gui",
                        window.isPinnedToGui()));
                entries.add(MenuWindow.Entry.separator());
                entries.add(heldWhileLocked(new MenuWindow.Entry(
                        ENTRY_SNAP_LAYOUTS, StatCollector.translateToLocal(
                                "gui.losttales.window.menu.snap_layouts"))
                        .withSprite(LostTalesUiSheet.FULLSCREEN,
                                LostTalesUiSheet.FULLSCREEN_HOVER, false),
                        window));
                entries.add(heldWhileLocked(new MenuWindow.Entry(
                        ENTRY_WINDOW_RESET, StatCollector.translateToLocal(
                                "gui.losttales.window.menu.reset"))
                        .withSprite(LostTalesUiSheet.RESET,
                                LostTalesUiSheet.RESET_DISCARD, false),
                        window));
                entries.add(MenuWindow.Entry.separator());
                entries.add(settingsRow(Settings.Place.WINDOWS));
            }
            menu.setRows(entries);
        }

        @Override
        public boolean act(MenuWindow menu, MenuWindow.Entry entry,
                           SubWindow menuWindow, boolean back) {
            if (entry.id.startsWith(SETTINGS_PREFIX)) {
                if (!back) {
                    toggleSettingsBeside(entry, menuWindow);
                }
                return true;
            }
            Window window = WindowLayout.window((String)menu.about());
            if (window == null) {
                return false;
            }
            if (ENTRY_PIN_HUD.equals(entry.id)) {
                WindowLayout.setPinnedToHud(window.getId(),
                        !window.isPinnedToHud());
                return true;
            }
            if (ENTRY_PIN_GUI.equals(entry.id)) {
                WindowLayout.setPinnedToGui(window.getId(),
                        !window.isPinnedToGui());
                return true;
            }
            if (ENTRY_SNAP_LAYOUTS.equals(entry.id)) {
                if (!back) {
                    TabMenus.this.screen.toggleSnapLayouts(window, menuWindow);
                }
                return true;
            }
            if (ENTRY_WINDOW_RESET.equals(entry.id)
                    && WindowLayout.resetWindow(window.getId())) {
                Borderless.leave(window);
                for (WindowPage tab : window.getTabs()) {
                    tab.resetPanels();
                }
            }
            return false;
        }
    }

    private static final String CATEGORY_OPEN_ALL = "category:open_all";
    private static final String CATEGORY_CLOSE_ALL = "category:close_all";

    private List<WindowPage> pagesOf(PageCategory category) {
        List<WindowPage> pages = new ArrayList<WindowPage>(openPagesOf(category));
        if (category != PageCategory.WHISPERS) {
            pages.addAll(closedPagesOf(category));
        }
        return pages;
    }

    private static List<WindowPage> openPagesOf(PageCategory category) {
        List<WindowPage> pages = new ArrayList<WindowPage>();
        for (Window window : WindowLayout.windows()) {
            for (WindowPage tab : window.getTabs()) {
                if (tab.category() == category && tab.isAvailable()) {
                    pages.add(tab);
                }
            }
        }
        return pages;
    }

    private List<WindowPage> closedPagesOf(PageCategory category) {
        List<WindowPage> pages = new ArrayList<WindowPage>();
        for (MenuWindow.Entry row : everyPage(this.screen, "")) {
            if (row.icon != null && row.icon.category() == category
                    && !WindowLayout.isOpen(row.icon)) {
                pages.add(row.icon);
            }
        }
        return pages;
    }

    static List<PageOption> everyPageOptions(List<WindowPage> pages) {
        List<PageOption> options = new ArrayList<PageOption>();
        List<String> ids = new ArrayList<String>();
        for (WindowPage page : pages) {
            for (PageOption option : page.options()) {
                if (option.forEveryPage() && !ids.contains(option.id)) {
                    ids.add(option.id);
                    options.add(option);
                }
            }
        }
        return options;
    }

    private final class CategorySource extends WindowMenus.Source {
        @Override
        public void rebuild(MenuWindow menu) {
            PageCategory category = (PageCategory)menu.about();
            menu.setTitle(category.title(), LostTalesUiSheet.MORE);
            List<MenuWindow.Entry> rows = new ArrayList<MenuWindow.Entry>();
            String name = category.title();
            MenuWindow.Entry openAll = new MenuWindow.Entry(CATEGORY_OPEN_ALL,
                    StatCollector.translateToLocal("gui.losttales.window.category.open_all"));
            if (category == PageCategory.WHISPERS) {
                openAll.unavailable(StatCollector.translateToLocal(
                        "gui.losttales.window.category.whispers_one_by_one"));
            } else if (closedPagesOf(category).isEmpty()) {
                openAll.unavailable(StatCollector.translateToLocalFormatted(
                        "gui.losttales.window.category.all_open", name));
            }
            rows.add(openAll);
            MenuWindow.Entry closeAll = new MenuWindow.Entry(CATEGORY_CLOSE_ALL,
                    StatCollector.translateToLocal("gui.losttales.window.category.close_all"));
            if (closablePagesOf(category).isEmpty()) {
                closeAll.unavailable(StatCollector.translateToLocalFormatted(
                        "gui.losttales.window.category.none_to_close", name));
            }
            rows.add(closeAll);
            List<WindowPage> pages = pagesOf(category);
            List<PageOption> options = everyPageOptions(pages);
            if (!options.isEmpty()) {
                rows.add(MenuWindow.Entry.separator());
            }
            for (PageOption option : options) {
                MenuWindow.Entry row = new MenuWindow.Entry(option.id,
                        option.everyPageLabel())
                        .withPicture(option.glyph.asPicture());
                if (option.kind == PageOption.Kind.ACTION
                        && !anyAvailable(pages, option.id)) {
                    row.unavailable(option.unavailable());
                }
                rows.add(row);
            }
            menu.setRows(rows);
        }

        @Override
        public boolean act(MenuWindow menu, MenuWindow.Entry entry,
                           SubWindow window, boolean back) {
            PageCategory category = (PageCategory)menu.about();
            if (CATEGORY_OPEN_ALL.equals(entry.id)) {
                WindowPage last = null;
                for (WindowPage page : closedPagesOf(category)) {
                    WindowPage opened = WindowLayout.openByHand(page, null);
                    last = opened == null ? last : opened;
                }
                if (last != null) {
                    TabMenus.this.screen.jumpToTab(last);
                }
                return false;
            }
            if (CATEGORY_CLOSE_ALL.equals(entry.id)) {
                for (WindowPage page : closablePagesOf(category)) {
                    TabMenus.this.screen.closeTab(page);
                }
                return false;
            }
            List<WindowPage> pages = pagesOf(category);
            for (PageOption option : everyPageOptions(pages)) {
                if (!option.id.equals(entry.id)) {
                    continue;
                }
                if (option.kind == PageOption.Kind.PICK) {
                    TabMenus.this.menus.show(SubWindowKind.CATEGORY_PICK,
                            new CategoryPicking(category, option.id),
                            WindowMenus.besideWindow(window), true);
                    return true;
                }
                for (WindowPage page : pages) {
                    PageOption own = optionOf(page, option.id);
                    if (own != null && own.isAvailable()) {
                        page.takeOption(own.id);
                    }
                }
                return false;
            }
            return false;
        }
    }

    private static List<WindowPage> closablePagesOf(PageCategory category) {
        List<WindowPage> pages = new ArrayList<WindowPage>();
        for (WindowPage page : openPagesOf(category)) {
            if (WindowLayout.isClosable(page)) {
                pages.add(page);
            }
        }
        return pages;
    }

    private static boolean anyAvailable(List<WindowPage> pages, String optionId) {
        for (WindowPage page : pages) {
            PageOption option = optionOf(page, optionId);
            if (option != null && option.isAvailable()) {
                return true;
            }
        }
        return false;
    }

    private static final class CategoryPicking {
        final PageCategory category;
        final String optionId;

        CategoryPicking(PageCategory category, String optionId) {
            this.category = category;
            this.optionId = optionId;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof CategoryPicking
                    && ((CategoryPicking)other).category == this.category
                    && ((CategoryPicking)other).optionId.equals(this.optionId);
        }

        @Override
        public int hashCode() {
            return this.category.hashCode() * 31 + this.optionId.hashCode();
        }
    }

    private final class CategoryPickSource extends WindowMenus.Source {
        @Override
        public boolean stillStands(MenuWindow menu) {
            return menu.about() instanceof CategoryPicking;
        }

        @Override
        public void rebuild(MenuWindow menu) {
            CategoryPicking picking = (CategoryPicking)menu.about();
            List<WindowPage> pages = pagesOf(picking.category);
            PageOption first = null;
            for (WindowPage page : pages) {
                first = first != null ? first : optionOf(page, picking.optionId);
            }
            List<MenuWindow.Entry> rows = new ArrayList<MenuWindow.Entry>();
            if (first != null) {
                menu.setTitle(first.everyPageLabel(), first.glyph.sprite());
                for (PageOption word : first.choices()) {
                    rows.add(word.row(everyPageReads(pages, picking.optionId,
                            word.id)));
                }
            }
            menu.setRows(rows);
        }

        @Override
        public boolean act(MenuWindow menu, MenuWindow.Entry entry,
                           SubWindow window, boolean back) {
            CategoryPicking picking = (CategoryPicking)menu.about();
            for (WindowPage page : pagesOf(picking.category)) {
                if (optionOf(page, picking.optionId) != null) {
                    page.takeOption(entry.id);
                }
            }
            return true;
        }
    }

    static boolean everyPageReads(List<WindowPage> pages,
                                          String optionId, String wordId) {
        boolean any = false;
        for (WindowPage page : pages) {
            PageOption option = optionOf(page, optionId);
            if (option == null) {
                continue;
            }
            for (PageOption word : option.choices()) {
                if (word.id.equals(wordId)) {
                    if (!word.on) {
                        return false;
                    }
                    any = true;
                }
            }
        }
        return any;
    }

    private final class SearchSource extends WindowMenus.Source {
        private final boolean switcher;

        SearchSource(SubWindowKind kind) {
            this.switcher = kind == SubWindowKind.SWITCHER;
        }

        @Override
        public void prepare(MenuWindow menu) {
            menu.openField(StatCollector.translateToLocal(this.switcher
                            ? "gui.losttales.window.switcher.prompt"
                            : "gui.losttales.window.search.prompt"),
                    this.switcher ? WindowKeys.withCommand(Keyboard.KEY_K)
                            : WindowKeys.withCommand(Keyboard.KEY_LSHIFT,
                                    Keyboard.KEY_A),
                    LostTalesUiSheet.SEARCH, MenuWindow.MAX_FILTER_LENGTH,
                    false);
        }

        @Override
        public void rebuild(MenuWindow menu) {
            menu.setTitle(null, LostTalesUiSheet.SEARCH);
            menu.setRows(searchRows(menu.filter(), this.switcher));
        }

        @Override
        public boolean readsAsTyped() {
            return true;
        }

        @Override
        public MenuWindow.Entry firstFound(MenuWindow menu) {
            return WindowMenus.firstTyped(menu);
        }

        @Override
        public boolean act(MenuWindow menu, MenuWindow.Entry entry,
                           SubWindow window, boolean back) {
            if (entry.id.startsWith(ENTRY_OPEN_PREFIX)) {
                TabMenus.this.screen.jumpToTab(WindowPage.fromId(
                        entry.id.substring(ENTRY_OPEN_PREFIX.length())));
            } else if (entry.id.startsWith(ENTRY_FIND_PREFIX)) {
                showFound((String)menu.about(), entry.id.substring(
                        ENTRY_FIND_PREFIX.length()));
            } else {
                openFromNewPage((String)menu.about(), entry);
            }
            return false;
        }
    }

    private void showFound(String windowId, String pageAndId) {
        int colon = pageAndId.indexOf(':');
        if (colon >= 0) {
            this.screen.showOnPage(pageAndId.substring(0, colon),
                    pageAndId.substring(colon + 1), windowId);
        }
    }
}
