package com.ninuna.losttales.client.window;

public final class WorldPageWatch {
    public interface Watched {
        void watch();
    }

    private static final ScreenPart.Maker MAKER = new ScreenPart.Maker() {
        @Override
        public ScreenPart make(WindowScreen screen) {
            return new Part(screen);
        }
    };

    private WorldPageWatch() {}

    public static void install() {
        WindowScreen.addPart(MAKER);
    }

    public static void close(OtherPage tab, String notice) {
        if (tab == null) {
            return;
        }
        WindowScreen screen = WindowScreen.current();
        Window window = WindowLayout.windowOf(tab);
        if (screen != null) {
            if (window != null && notice != null && notice.length() > 0) {
                screen.showNotice(window.getId(), notice);
            }
            if (window != null && !window.isLocked()) {
                screen.closeTab(tab);
            }
        }
        if (WindowLayout.isOpen(tab)) {
            final OtherPage closing = tab;
            WindowLayout.removeTabs(new WindowLayout.TabFilter() {
                @Override
                public boolean matches(WindowPage open) {
                    return closing.equals(open);
                }
            });
        }
    }

    private static final class Part extends ScreenPart {
        Part(WindowScreen screen) {
            super(screen);
        }

        @Override
        public void tick() {
            for (WindowPages.Page page : WindowPages.all()) {
                if (!page.opensByGame()) {
                    continue;
                }
                OtherPage tab = page.tab();
                Window window = WindowLayout.windowOf(tab);
                if (window == null || tab.equals(window.getActiveTab())) {
                    continue;
                }
                PageContent content = tab.content();
                if (content instanceof Watched) {
                    ((Watched)content).watch();
                }
            }
        }
    }
}
