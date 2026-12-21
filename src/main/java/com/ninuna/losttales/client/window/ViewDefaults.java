package com.ninuna.losttales.client.window;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ViewDefaults {
    public static final String CHAT = "chat";
    public static final String FELLOWSHIP_CHATS = "fellowship_chats";

    public interface Pages {
        List<? extends WindowPage> pages();
    }

    static final class Defaults {
        final Pages pages;
        final boolean locked;
        final Window.ScreenFill place;

        Defaults(Pages pages, boolean locked, Window.ScreenFill place) {
            this.pages = pages;
            this.locked = locked;
            this.place = place;
        }
    }

    private static final Map<String, Pages> NAMED = new HashMap<String, Pages>();
    private static Map<String, ViewFile> files;

    private ViewDefaults() {}

    public static synchronized void addPages(String name, Pages pages) {
        if (name != null && pages != null) {
            NAMED.put(name, pages);
        }
    }

    static synchronized boolean isSet(String name) {
        return name != null && NAMED.containsKey(name);
    }

    static synchronized void use(List<ViewFile> found) {
        Map<String, ViewFile> byView = new LinkedHashMap<String, ViewFile>();
        if (found != null) {
            for (ViewFile file : found) {
                byView.put(file.view, file);
            }
        }
        files = Collections.unmodifiableMap(byView);
    }

    static synchronized void forget() {
        files = null;
    }

    static synchronized ViewFile fileOf(String view) {
        return files().get(view);
    }

    static synchronized Defaults of(View view) {
        ViewFile file = fileOf(view);
        return file == null ? null : defaultsOf(file);
    }

    static synchronized Window.ScreenFill placeOf(View view) {
        ViewFile file = fileOf(view);
        return file == null ? Window.ScreenFill.NONE : file.fill();
    }

    public static synchronized boolean isStage(View view) {
        ViewFile file = fileOf(view);
        return file != null && file.stage;
    }

    private static ViewFile fileOf(View view) {
        return view == null ? null : files().get(view.isCustom()
                ? ViewFile.CUSTOM
                : view.category() == null ? "" : view.category().id());
    }

    private static Map<String, ViewFile> files() {
        if (files == null) {
            use(ViewFiles.classpathFiles());
        }
        return files;
    }

    private static Defaults defaultsOf(ViewFile file) {
        final List<Pages> sets = new ArrayList<Pages>();
        for (ViewFile.Entry entry : file.pages) {
            sets.add(pagesOf(entry, file.category()));
        }
        return new Defaults(new Pages() {
            @Override
            public List<? extends WindowPage> pages() {
                List<WindowPage> pages = new ArrayList<WindowPage>();
                for (Pages set : sets) {
                    pages.addAll(set.pages());
                }
                return pages;
            }
        }, file.locked, file.fill());
    }

    private static Pages pagesOf(ViewFile.Entry entry, PageCategory category) {
        switch (entry.kind) {
            case SET:
                return named(entry.name);
            case CATEGORY:
                return category(category);
            default:
                return page(entry.name);
        }
    }

    private static Pages page(final String id) {
        return new Pages() {
            @Override
            public List<? extends WindowPage> pages() {
                OtherPage page = WindowPages.tab(id);
                return page == null ? Collections.<WindowPage>emptyList()
                        : Collections.singletonList(page);
            }
        };
    }

    private static Pages category(final PageCategory category) {
        return new Pages() {
            @Override
            public List<? extends WindowPage> pages() {
                return category == null ? Collections.<WindowPage>emptyList()
                        : WindowLayout.pagesOf(category);
            }
        };
    }

    private static Pages named(final String name) {
        return new Pages() {
            @Override
            public List<? extends WindowPage> pages() {
                Pages pages;
                synchronized (ViewDefaults.class) {
                    pages = NAMED.get(name);
                }
                return pages == null ? Collections.<WindowPage>emptyList()
                        : new ArrayList<WindowPage>(pages.pages());
            }
        };
    }
}
