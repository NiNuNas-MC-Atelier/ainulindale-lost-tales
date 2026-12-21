package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.input.LostTalesKeyPress;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.lwjgl.input.Keyboard;

public final class WindowMenus implements MenuWindow.Owner {
    private static final long REFRESH_NANOS = 500L * 1000000L;

    public abstract static class Source {
        public boolean stillStands(MenuWindow menu) {
            return true;
        }

        public void prepare(MenuWindow menu) {}

        public abstract void rebuild(MenuWindow menu);

        public abstract boolean act(MenuWindow menu, MenuWindow.Entry entry,
                                    SubWindow window, boolean back);

        public boolean act(MenuWindow menu, MenuWindow.Entry entry,
                           String part, SubWindow window, boolean back) {
            return act(menu, entry, window, back);
        }

        public boolean readsAsTyped() {
            return false;
        }

        public MenuWindow.Entry firstFound(MenuWindow menu) {
            return null;
        }

        public boolean takesBack() {
            return false;
        }

        public boolean capturesKey(MenuWindow menu, SubWindow window,
                                   LostTalesKeyPress press) {
            return false;
        }
    }

    public interface FirstPlace {
        String windowId();

        LostTalesUiHitBox contentBox(MenuWindow menu, LostTalesUiHitBox room);
    }

    private static final Map<SubWindowKind, Source> SHARED =
            new LinkedHashMap<SubWindowKind, Source>();

    private final Map<SubWindowKind, Source> sources =
            new LinkedHashMap<SubWindowKind, Source>();
    private final Map<SubWindowKind, MenuWindow> menus =
            new LinkedHashMap<SubWindowKind, MenuWindow>();
    private final SubWindows windows;
    private long refreshedNanos;

    WindowMenus(SubWindows windows) {
        this.windows = windows;
    }

    public void register(SubWindowKind kind, Source source) {
        if (kind != null && source != null) {
            this.sources.put(kind, source);
        }
    }

    public static synchronized void registerShared(SubWindowKind kind,
                                                   Source source) {
        if (kind != null && source != null) {
            SHARED.put(kind, source);
        }
    }

    private Source sourceOf(SubWindowKind kind) {
        Source own = this.sources.get(kind);
        if (own != null) {
            return own;
        }
        synchronized (WindowMenus.class) {
            return SHARED.get(kind);
        }
    }

    public boolean isOpen(SubWindowKind kind) {
        SubWindow window = this.windows.find(kind, "");
        return window != null && window.isOpen();
    }

    public boolean isOpenFor(SubWindowKind kind, Object about) {
        return isOpen(kind) && sameAbout(menu(kind).about(), about);
    }

    public MenuWindow menu(SubWindowKind kind) {
        MenuWindow menu = this.menus.get(kind);
        if (menu == null) {
            menu = new MenuWindow(kind, this);
            this.menus.put(kind, menu);
        }
        return menu;
    }

    public SubWindow windowOf(SubWindowKind kind) {
        SubWindow window = this.windows.find(kind, "");
        return window != null && window.isOpen() ? window : null;
    }

    static boolean sameAbout(Object one, Object other) {
        return one == null ? other == null : one.equals(other);
    }

    public void refresh() {
        long now = System.nanoTime();
        if (now - this.refreshedNanos < REFRESH_NANOS) {
            return;
        }
        this.refreshedNanos = now;
        for (MenuWindow menu : new ArrayList<MenuWindow>(this.menus.values())) {
            SubWindow window = windowOf(menu.kind);
            Source source = sourceOf(menu.kind);
            if (window == null || source == null) {
                continue;
            }
            if (!source.stillStands(menu)) {
                this.windows.close(window);
                continue;
            }
            source.rebuild(menu);
            if (menu.entries().isEmpty()) {
                this.windows.close(window);
            }
        }
    }

    public boolean restore(SubWindowPlaces.Reopening open) {
        if (!(open.state instanceof MenuWindow)) {
            return false;
        }
        MenuWindow menu = (MenuWindow)open.state;
        Source source = sourceOf(menu.kind);
        if (menu.kind != open.kind || source == null) {
            return false;
        }
        if (!source.stillStands(menu)) {
            return true;
        }
        menu.setOwner(this);
        this.menus.put(menu.kind, menu);
        source.rebuild(menu);
        if (!menu.entries().isEmpty()) {
            this.windows.reopen(open, menu);
        }
        return true;
    }

    public void rebuildIfOpen(SubWindowKind kind) {
        Source source = sourceOf(kind);
        if (isOpen(kind) && source != null) {
            source.rebuild(menu(kind));
        }
    }

    @Override
    public void take(MenuWindow menu, MenuWindow.Entry entry, String part,
                     boolean back) {
        SubWindow window = windowOf(menu.kind);
        Source source = sourceOf(menu.kind);
        if (window == null || source == null || entry == null
                || !entry.isTakeable() || (back && !source.takesBack())) {
            return;
        }
        if (!source.stillStands(menu)) {
            this.windows.close(window);
            return;
        }
        if (source.act(menu, entry, part, window, back)) {
            if (window.isOpen()) {
                source.rebuild(menu);
                menu.releaseKeys();
            }
        } else {
            this.windows.close(window);
        }
    }

    @Override
    public void keyTyped(MenuWindow menu, LostTalesKeyPress press) {
        Source source = sourceOf(menu.kind);
        if (source == null || menu.serveList(press)) {
            return;
        }
        if (press.is(Keyboard.KEY_RETURN) || press.is(Keyboard.KEY_NUMPADENTER)) {
            MenuWindow.Entry found = source.firstFound(menu);
            if (found != null) {
                take(menu, found, null, false);
            }
            return;
        }
        if (menu.edit(press) && source.readsAsTyped()) {
            source.rebuild(menu);
        }
    }

    public boolean capture(SubWindow window, LostTalesKeyPress press) {
        if (window == null || !(window.content instanceof MenuWindow)) {
            return false;
        }
        MenuWindow menu = (MenuWindow)window.content;
        Source source = sourceOf(menu.kind);
        if (source == null || !source.capturesKey(menu, window, press)) {
            return false;
        }
        if (window.isOpen()) {
            source.rebuild(menu);
        }
        return true;
    }

    public static MenuWindow.Entry firstTyped(MenuWindow menu) {
        if (menu.filter().length() == 0) {
            return null;
        }
        for (MenuWindow.Entry entry : menu.entries()) {
            if (entry.isTakeable() && !entry.header) {
                return entry;
            }
        }
        return null;
    }

    public static boolean matchesFilter(String name, String filter) {
        return filter.length() == 0 || name.toLowerCase(Locale.ROOT)
                .contains(filter.toLowerCase(Locale.ROOT));
    }

    public static void addSection(List<MenuWindow.Entry> entries,
                                  String header,
                                  List<MenuWindow.Entry> rows) {
        if (rows.isEmpty()) {
            return;
        }
        entries.add(MenuWindow.Entry.header(header));
        entries.addAll(rows);
    }

    public void show(SubWindowKind kind, Object about, FirstPlace place,
                     boolean toggle) {
        Source source = sourceOf(kind);
        if (source == null) {
            return;
        }
        MenuWindow menu = menu(kind);
        SubWindow window = this.windows.find(kind, "");
        boolean out = window != null && window.isOpen();
        String parent = parentFor(place);
        boolean elsewhere = out && place != null && !window.belongsTo(parent);
        if (out && !elsewhere && sameAbout(menu.about(), about)) {
            if (toggle) {
                this.windows.close(window);
            } else {
                this.windows.focus(window);
            }
            return;
        }
        if (!out && place == null) {
            return;
        }
        menu.setAbout(about);
        menu.restart();
        menu.closeField();
        source.prepare(menu);
        source.rebuild(menu);
        if (menu.entries().isEmpty()) {
            if (out) {
                this.windows.close(window);
            }
            return;
        }
        if (out && !elsewhere) {
            this.windows.focus(window);
            this.windows.refit(window);
            return;
        }
        boolean fading = window != null;
        SubWindow opened = this.windows.open(kind, "", menu, parent,
                place.contentBox(menu, this.windows.roomOf(parent)));
        if (fading) {
            this.windows.refit(opened);
        }
    }

    private String parentFor(FirstPlace place) {
        String windowId = place == null ? null : place.windowId();
        return windowId != null && this.windows.roomOf(windowId) != null
                ? windowId : null;
    }

    public static FirstPlace hangingFrom(final SubWindowAnchor anchor) {
        return anchor == null ? null : new FirstPlace() {
            @Override
            public String windowId() {
                return anchor.windowId;
            }

            @Override
            public LostTalesUiHitBox contentBox(MenuWindow menu,
                                                LostTalesUiHitBox room) {
                return menu.firstContentBox(anchor, room);
            }
        };
    }

    public static FirstPlace besideWindow(final SubWindow window) {
        return new FirstPlace() {
            @Override
            public String windowId() {
                return window.parentId;
            }

            @Override
            public LostTalesUiHitBox contentBox(MenuWindow menu,
                                                LostTalesUiHitBox room) {
                return menu.firstContentBoxBeside(window.box(), room);
            }
        };
    }

    public static FirstPlace centredIn(final String windowId) {
        return new FirstPlace() {
            @Override
            public String windowId() {
                return windowId;
            }

            @Override
            public LostTalesUiHitBox contentBox(MenuWindow menu,
                                                LostTalesUiHitBox room) {
                return menu.firstContentBoxCentred(room);
            }
        };
    }

    public static SubWindowAnchor inPlaceOf(SubWindow window) {
        int left = (int)Math.round(window.left);
        int top = (int)Math.round(window.top) - SubWindowAnchor.REACH;
        return new SubWindowAnchor(left, top, left, top, true, false,
                window.parentId);
    }
}
