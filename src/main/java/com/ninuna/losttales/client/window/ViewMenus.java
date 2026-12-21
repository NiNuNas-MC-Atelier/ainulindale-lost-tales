package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.input.LostTalesKeyPress;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.StatCollector;
import org.lwjgl.input.Keyboard;

final class ViewMenus {
    static final SubWindowKind MENU = SubWindowKind.register("view",
            "gui.losttales.window.sub.view");
    static final SubWindowKind KEY = SubWindowKind.register("view_key",
            "gui.losttales.window.sub.view_key");
    private static final String ROW_RENAME = "view:rename";
    private static final String ROW_KEY = "view:key";
    private static final String ROW_RESET = "view:reset";
    private static final String ROW_DELETE = "view:delete";
    private static final String ROW_KEY_NONE = "view:key_none";

    private final WindowScreen screen;
    private final WindowMenus menus;
    private final Map<View, String> refusals = new HashMap<View, String>();

    ViewMenus(WindowScreen screen, WindowMenus menus) {
        this.screen = screen;
        this.menus = menus;
        menus.register(MENU, new MenuSource());
        menus.register(KEY, new KeySource());
    }

    void show(View view, SubWindowAnchor anchor) {
        if (view != null) {
            this.menus.show(MENU, view, WindowMenus.hangingFrom(anchor), true);
        }
    }

    private static String word(String key) {
        return StatCollector.translateToLocal(key);
    }

    private static String keyWords(View view) {
        return view.key() > 0 ? Views.keyName(view.key())
                : word("gui.losttales.window.views.key.none");
    }

    private final class MenuSource extends WindowMenus.Source {
        @Override
        public boolean stillStands(MenuWindow menu) {
            return menu.about() instanceof View
                    && Views.all().contains(menu.about());
        }

        @Override
        public void rebuild(MenuWindow menu) {
            View view = (View)menu.about();
            menu.setTitle(view.title(), null);
            List<MenuWindow.Entry> rows = new ArrayList<MenuWindow.Entry>();
            if (view.isCustom()) {
                rows.add(new MenuWindow.Entry(ROW_RENAME,
                        word("gui.losttales.window.views.rename")));
                rows.add(new MenuWindow.Entry(ROW_KEY,
                        word("gui.losttales.window.views.set_key"))
                        .withValue(keyWords(view)));
                rows.add(MenuWindow.Entry.separator());
            }
            rows.add(new MenuWindow.Entry(ROW_RESET,
                    word("gui.losttales.window.views.reset"))
                    .withSprite(LostTalesUiSheet.RESET,
                            LostTalesUiSheet.RESET_DISCARD, false));
            if (view.isCustom()) {
                rows.add(new MenuWindow.Entry(ROW_DELETE,
                        word("gui.losttales.window.views.delete"))
                        .withSprite(LostTalesUiSheet.TRASH,
                                LostTalesUiSheet.TRASH_LIT, false));
            }
            menu.setRows(rows);
        }

        @Override
        public boolean act(MenuWindow menu, MenuWindow.Entry entry,
                           SubWindow window, boolean back) {
            View view = (View)menu.about();
            if (ROW_RENAME.equals(entry.id)) {
                rename(view, window);
                return true;
            }
            if (ROW_KEY.equals(entry.id)) {
                ViewMenus.this.refusals.remove(view);
                ViewMenus.this.menus.show(KEY, view,
                        WindowMenus.besideWindow(window), false);
                return true;
            }
            if (ROW_RESET.equals(entry.id)) {
                ViewMenus.this.screen.askResetView(view);
            } else if (ROW_DELETE.equals(entry.id)) {
                ViewMenus.this.screen.askDeleteView(view);
            }
            return false;
        }
    }

    private void rename(final View view, SubWindow menuWindow) {
        String key = "view:" + view.id();
        if (this.screen.isNaming(key, view)) {
            this.screen.stopNaming(key);
            return;
        }
        NamingWindow naming = this.screen.naming(key).ask(
                word("gui.losttales.window.views.rename"), view.name(),
                View.MAX_NAME_LENGTH, NamingWindow.ANY, new NamingWindow.Keeper() {
                    @Override
                    public void keep(String name) {
                        if (!Views.all().contains(view)) {
                            return;
                        }
                        Views.rename(view, name);
                        ViewMenus.this.screen.viewsChanged();
                        ViewMenus.this.menus.rebuildIfOpen(MENU);
                    }
                }).prompt(view.ownTitle()).about(view);
        this.screen.nameBeside(menuWindow, key, naming);
    }

    private final class KeySource extends WindowMenus.Source {
        @Override
        public boolean stillStands(MenuWindow menu) {
            return menu.about() instanceof View
                    && Views.all().contains(menu.about());
        }

        @Override
        public void rebuild(MenuWindow menu) {
            View view = (View)menu.about();
            menu.setTitle(null, null);
            List<MenuWindow.Entry> rows = new ArrayList<MenuWindow.Entry>(4);
            rows.add(MenuWindow.Entry.note(StatCollector.translateToLocalFormatted(
                    "gui.losttales.window.views.key.press", view.title())));
            String refused = ViewMenus.this.refusals.get(view);
            if (refused != null) {
                rows.add(MenuWindow.Entry.note(refused));
            }
            rows.add(MenuWindow.Entry.passive(
                    word("gui.losttales.window.views.key")).withValue(
                    keyWords(view)));
            MenuWindow.Entry none = new MenuWindow.Entry(ROW_KEY_NONE,
                    word("gui.losttales.window.views.key.clear"))
                    .withKeys(PageKeys.keysOf(Keyboard.KEY_BACK));
            rows.add(view.key() > 0 ? none : none.unavailable(
                    word("gui.losttales.window.views.key.none_set")));
            menu.setRows(rows);
        }

        @Override
        public boolean capturesKey(MenuWindow menu, SubWindow window,
                                   LostTalesKeyPress press) {
            View view = (View)menu.about();
            if (press.is(Keyboard.KEY_ESCAPE)) {
                return false;
            }
            int key = press.key == Keyboard.KEY_BACK
                    || press.key == Keyboard.KEY_DELETE ? 0 : press.key;
            String refusal = Views.keyRefusal(view, key);
            if (refusal != null) {
                ViewMenus.this.refusals.put(view, refusal);
                return true;
            }
            ViewMenus.this.refusals.remove(view);
            Views.setKey(view, key);
            ViewMenus.this.screen.viewsChanged();
            ViewMenus.this.menus.rebuildIfOpen(MENU);
            ViewMenus.this.screen.subWindows().close(window);
            return true;
        }

        @Override
        public boolean act(MenuWindow menu, MenuWindow.Entry entry,
                           SubWindow window, boolean back) {
            if (ROW_KEY_NONE.equals(entry.id)) {
                Views.setKey((View)menu.about(), 0);
                ViewMenus.this.screen.viewsChanged();
                ViewMenus.this.menus.rebuildIfOpen(MENU);
            }
            return false;
        }
    }
}
