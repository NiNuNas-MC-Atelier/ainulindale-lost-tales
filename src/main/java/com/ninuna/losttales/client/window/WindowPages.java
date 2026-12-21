package com.ninuna.losttales.client.window;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

public final class WindowPages {
    public interface Factory {
        PageContent create();
    }

    public static final class Page {
        public final String id;
        private final String titleKey;
        private final ItemStack icon;
        private final KeyBinding key;
        private final PageCategory category;
        private final Factory factory;
        private final boolean byGame;
        private final boolean once;
        private final OtherPage tab;
        private final Map<Integer, PageContent> contents =
                new HashMap<Integer, PageContent>();

        Page(String id, String titleKey, ItemStack icon, KeyBinding key,
             PageCategory category, Factory factory, boolean byGame,
             boolean once) {
            this.id = id;
            this.titleKey = titleKey;
            this.icon = icon;
            this.key = key;
            this.category = category;
            this.factory = factory;
            this.byGame = byGame;
            this.once = once;
            this.tab = new OtherPage(this, 1);
        }

        public PageCategory category() {
            return this.category;
        }

        public boolean opensByGame() {
            return this.byGame;
        }

        boolean opensMoreThanOnce() {
            return !this.byGame && !this.once;
        }

        boolean hasKey(int keyCode) {
            return this.key != null && keyCode > 0
                    && this.key.getKeyCode() == keyCode;
        }

        public OtherPage tab() {
            return this.tab;
        }

        OtherPage tab(int instance) {
            return instance <= 1 || !opensMoreThanOnce() ? this.tab
                    : new OtherPage(this, Math.min(instance, WindowPage.MAX_INSTANCE));
        }

        public OtherPage lastUsed() {
            WindowPage used = WindowLayout.lastUsed(this.tab);
            return used instanceof OtherPage ? (OtherPage)used : this.tab;
        }

        public String title() {
            return StatCollector.translateToLocal(this.titleKey);
        }

        public ItemStack icon() {
            return this.icon;
        }

        public PageContent content() {
            return lastUsed().content();
        }

        synchronized PageContent content(int instance) {
            Integer key = Integer.valueOf(instance);
            PageContent content = this.contents.get(key);
            if (content == null) {
                content = this.factory.create();
                content.attach(tab(instance));
                this.contents.put(key, content);
            }
            return content;
        }

        synchronized List<PageContent> madeContents() {
            return new ArrayList<PageContent>(this.contents.values());
        }

        synchronized void forgetCopy(int instance) {
            if (instance > 1) {
                this.contents.remove(Integer.valueOf(instance));
            }
        }

        synchronized void forgetContent() {
            this.contents.clear();
        }
    }

    private static final Map<String, Page> PAGES =
            new LinkedHashMap<String, Page>();

    static {
        WindowPage.addReader(new WindowPage.Reader() {
            @Override
            public WindowPage read(String id) {
                return id.startsWith(OtherPage.ID_PREFIX)
                        ? tab(id.substring(OtherPage.ID_PREFIX.length())) : null;
            }
        });
        WindowLayout.addViewPages(new WindowLayout.ViewPages() {
            @Override
            public List<? extends WindowPage> pagesOf(PageCategory category) {
                List<OtherPage> pages = new ArrayList<OtherPage>();
                for (Page page : all()) {
                    if (page.category().home() == category && isOffered(page)) {
                        pages.add(page.tab());
                    }
                }
                return pages;
            }
        });
    }

    private WindowPages() {}

    public static synchronized void register(String id, String titleKey,
                                             ItemStack icon, KeyBinding key,
                                             PageCategory category,
                                             Factory factory) {
        add(new Page(id, titleKey, icon, key, category, factory, false, false));
    }

    public static synchronized void registerOnce(String id, String titleKey,
                                                 ItemStack icon, KeyBinding key,
                                                 PageCategory category,
                                                 Factory factory) {
        add(new Page(id, titleKey, icon, key, category, factory, false, true));
    }

    public static synchronized void registerGamePage(String id,
                                                     String titleKey,
                                                     ItemStack icon,
                                                     PageCategory category,
                                                     Factory factory) {
        add(new Page(id, titleKey, icon, null, category, factory, true, true));
    }

    private static void add(Page page) {
        if (page.id == null || !page.id.matches("[a-z0-9_]{1,24}")
                || page.titleKey == null || page.icon == null
                || page.category == null || page.factory == null
                || PAGES.containsKey(page.id)) {
            throw new IllegalArgumentException("Not a page, or listed twice: "
                    + page.id);
        }
        PAGES.put(page.id, page);
    }

    static boolean isOffered(Page page) {
        return !page.opensByGame() && page.tab().isAvailable();
    }

    public static void closeGamePages() {
        final List<OtherPage> bound = new ArrayList<OtherPage>();
        for (Page page : all()) {
            if (page.opensByGame() && WindowLayout.isOpen(page.tab())) {
                bound.add(page.tab());
            }
        }
        if (bound.isEmpty()) {
            return;
        }
        WindowLayout.removeTabs(new WindowLayout.TabFilter() {
            @Override
            public boolean matches(WindowPage tab) {
                return bound.contains(tab);
            }
        });
    }

    public static synchronized Page byId(String id) {
        return id == null ? null : PAGES.get(id);
    }

    public static synchronized OtherPage tab(String id) {
        Page page = byId(id);
        return page == null ? null : page.tab();
    }

    public static synchronized OtherPage tabForKey(int keyCode) {
        for (Page page : PAGES.values()) {
            if (page.hasKey(keyCode)) {
                return page.tab();
            }
        }
        return null;
    }

    public static boolean answerOnPage(String key, String words) {
        if (key == null || key.length() == 0) {
            return false;
        }
        for (Page page : all()) {
            for (PageContent content : page.madeContents()) {
                if (content.answersLine(key) && content.tab().isShown()) {
                    content.answerLine(key, words);
                    return true;
                }
            }
        }
        return false;
    }

    public static PageContent contentOf(WindowPage tab) {
        return tab instanceof OtherPage ? ((OtherPage)tab).content() : null;
    }

    public static synchronized List<Page> all() {
        return new ArrayList<Page>(PAGES.values());
    }

    public static synchronized void forgetContents() {
        for (Page page : PAGES.values()) {
            page.forgetContent();
        }
    }
}
