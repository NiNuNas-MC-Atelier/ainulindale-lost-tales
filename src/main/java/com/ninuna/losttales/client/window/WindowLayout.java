package com.ninuna.losttales.client.window;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class WindowLayout {
    public static final int MIN_WINDOW_SIZE = 40;
    public static final int MAX_WINDOW_SIZE = 4096;
    private static final int HEADLESS_SCREEN_WIDTH = 427;
    private static final int HEADLESS_SCREEN_HEIGHT = 240;
    private static final String ID_PREFIX = "w";

    private static final List<Window> WINDOWS = new ArrayList<Window>();
    private static final List<Window> WINDOWS_VIEW =
            Collections.unmodifiableList(WINDOWS);
    private static final List<String> STACK = new ArrayList<String>();
    private static int nextWindowNumber = 1;
    private static Runnable changeListener;
    private static Runnable defaults;
    private static final Map<WindowPage, WindowPage> REPLACED =
            new HashMap<WindowPage, WindowPage>();

    public interface ViewPages {
        List<? extends WindowPage> pagesOf(PageCategory category);
    }

    private static final List<ViewPages> VIEW_PAGES = new ArrayList<ViewPages>();

    public static synchronized void addViewPages(ViewPages pages) {
        if (pages != null && !VIEW_PAGES.contains(pages)) {
            VIEW_PAGES.add(pages);
        }
    }

    static synchronized List<WindowPage> pagesOf(PageCategory category) {
        List<WindowPage> pages = new ArrayList<WindowPage>();
        for (ViewPages source : VIEW_PAGES) {
            for (WindowPage page : source.pagesOf(category)) {
                if (page != null && !pages.contains(page)) {
                    pages.add(page);
                }
            }
        }
        return pages;
    }

    static {
        reset();
    }

    private WindowLayout() {}

    public static synchronized void setChangeListener(Runnable listener) {
        changeListener = listener;
    }

    public static synchronized void reset() {
        REPLACED.clear();
        WINDOWS.clear();
        STACK.clear();
        nextWindowNumber = 1;
        if (defaults != null) {
            defaults.run();
        }
    }

    public static synchronized void setDefaults(Runnable filler) {
        defaults = filler;
    }

    public static synchronized Window addWindow(List<? extends WindowPage> tabs,
                                                WindowPage active) {
        List<WindowPage> fresh = new ArrayList<WindowPage>();
        if (tabs != null) {
            for (WindowPage tab : tabs) {
                if (tab != null && !holds(tab) && !fresh.contains(tab)) {
                    fresh.add(tab);
                }
            }
        }
        if (fresh.isEmpty()) {
            return null;
        }
        Window window = newWindow();
        window.tabs().addAll(fresh);
        window.setActiveTab(active);
        window.setView(Views.of(window.getActiveTab().category()));
        window.setLocked(true);
        WINDOWS.add(window);
        return window;
    }

    public static View viewOf(Window window) {
        if (window.getView() != null) {
            return window.getView();
        }
        WindowPage front = window.getActiveTab();
        return Views.of(front == null ? null : front.category());
    }

    public static synchronized boolean hasWindowIn(View view) {
        for (Window window : WINDOWS) {
            if (viewOf(window) == view) {
                return true;
            }
        }
        return false;
    }

    public static synchronized boolean buildView(View view) {
        ViewDefaults.Defaults defaults = ViewDefaults.of(view);
        if (defaults == null || hasWindowIn(view)) {
            return false;
        }
        List<WindowPage> tabs = new ArrayList<WindowPage>();
        for (WindowPage page : defaults.pages.pages()) {
            WindowPage placed = page == null ? null : placeable(page);
            if (placed != null && !tabs.contains(placed)) {
                tabs.add(placed);
            }
        }
        if (tabs.isEmpty()) {
            return false;
        }
        Window window = newWindow();
        window.setView(view);
        window.tabs().addAll(tabs);
        window.setActiveTab(tabs.get(0));
        window.setLocked(defaults.locked);
        window.setFill(defaults.place);
        WINDOWS.add(window);
        raise(window.getId());
        changed();
        return true;
    }

    public static synchronized void resetView(View view) {
        if (view == null) {
            return;
        }
        dropWindowsOf(view);
        buildView(view);
        changed();
    }

    static synchronized void forgetView(View view) {
        if (view != null && dropWindowsOf(view)) {
            changed();
        }
    }

    private static boolean dropWindowsOf(View view) {
        boolean dropped = false;
        Iterator<Window> windows = WINDOWS.iterator();
        while (windows.hasNext()) {
            Window window = windows.next();
            if (viewOf(window) == view) {
                windows.remove();
                STACK.remove(window.getId());
                dropped = true;
            }
        }
        return dropped;
    }

    public static synchronized Window showPage(OtherPage page) {
        return bringForward(openByHand(page, null));
    }

    public static synchronized Window showView(OtherPage page) {
        return bringForward(openInView(page,
                page == null ? null : Views.of(page.category())));
    }

    public static synchronized WindowPage openInView(WindowPage tab,
                                                     View view) {
        if (tab == null || view == null) {
            return null;
        }
        buildView(view);
        return openIn(tab, view, null);
    }

    public static synchronized Window openOver(WindowPage tab, View view) {
        if (tab == null || view == null) {
            return null;
        }
        Window window = windowOf(tab);
        if (window == null) {
            window = newWindow();
            window.setView(view);
            window.tabs().add(tab);
            window.setLocked(true);
            window.setFill(ViewDefaults.placeOf(view));
            WINDOWS.add(window);
        }
        window.setActiveTab(tab);
        raise(window.getId());
        changed();
        return window;
    }

    private static Window bringForward(WindowPage shown) {
        if (shown == null) {
            return null;
        }
        Window holding = windowOf(shown);
        holding.setActiveTab(shown);
        raise(holding.getId());
        changed();
        return holding;
    }

    public static synchronized WindowPage openByHand(WindowPage tab,
                                                     String askedWindowId) {
        return openIn(tab, tab == null ? null : WindowView.handView(tab),
                askedWindowId);
    }

    private static WindowPage openIn(WindowPage tab, View view,
                                     String askedWindowId) {
        if (tab == null) {
            return null;
        }
        WindowPage open = lastUsedIn(tab, view);
        if (open != null) {
            return open;
        }
        WindowPage placed = placeable(tab);
        return placed == null ? lastUsed(tab)
                : placeIn(placed, view, askedWindowId);
    }

    public static synchronized WindowPage openCopy(WindowPage tab,
                                                   String askedWindowId) {
        WindowPage copy = freshCopy(tab);
        return copy == null ? openByHand(tab, askedWindowId)
                : placeIn(copy, WindowView.handView(copy), askedWindowId);
    }

    private static WindowPage placeable(WindowPage tab) {
        return holds(tab) ? freshCopy(tab) : tab;
    }

    public static synchronized WindowPage openCopyIn(WindowPage tab,
                                                     String windowId) {
        Window window = window(windowId);
        WindowPage copy = freshCopy(tab);
        if (window == null || copy == null) {
            return null;
        }
        if (!takes(window, Collections.singletonList(copy))) {
            return placeIn(copy, viewOf(window), window.getId());
        }
        window.tabs().add(copy);
        window.setActiveTab(copy);
        changed();
        return copy;
    }

    public static synchronized WindowPage duplicate(WindowPage tab) {
        Window window = exactWindowOf(tab);
        if (window == null || !tab.opensMoreThanOnce()) {
            return null;
        }
        WindowPage copy = freshCopy(tab);
        if (copy == null) {
            return null;
        }
        copy.duplicatedFrom(tab);
        if (!takes(window, Collections.singletonList(copy))) {
            return placeIn(copy, viewOf(window), window.getId());
        }
        window.tabs().add(window.tabs().indexOf(tab) + 1, copy);
        window.setActiveTab(copy);
        settleSplits(window);
        changed();
        return copy;
    }

    public static synchronized WindowPage replaceTab(WindowPage old,
                                                     WindowPage page) {
        Window window = old == null ? null : exactWindowOf(old);
        WindowPage copy = freshCopy(page);
        if (window == null || window.isLocked() || copy == null) {
            return null;
        }
        int index = window.tabs().indexOf(old);
        window.tabs().set(index, copy);
        for (int at = 0; at < window.splits().size(); at++) {
            WindowSplit split = window.splits().get(at);
            if (old.equals(split.first()) || old.equals(split.second())) {
                window.splits().set(at, split.replacing(old, copy));
            }
        }
        window.setActiveTab(copy);
        settleSplits(window);
        Iterator<Map.Entry<WindowPage, WindowPage>> kept =
                REPLACED.entrySet().iterator();
        while (kept.hasNext()) {
            Map.Entry<WindowPage, WindowPage> entry = kept.next();
            if (holds(entry.getValue()) || !holds(entry.getKey())) {
                kept.remove();
            }
        }
        REPLACED.put(copy, old);
        changed();
        return copy;
    }

    static synchronized WindowPage replacedBy(WindowPage tab) {
        WindowPage old = tab == null ? null : REPLACED.get(tab);
        return old == null || holds(old) ? null : old;
    }

    private static WindowPage freshCopy(WindowPage tab) {
        if (tab == null) {
            return null;
        }
        WindowPage first = tab.firstInstance();
        if (!first.opensMoreThanOnce()) {
            return holds(first) ? null : first;
        }
        for (int instance = 1; instance <= WindowPage.MAX_INSTANCE; instance++) {
            WindowPage copy = first.withInstance(instance);
            if (copy != null && !holds(copy)) {
                copy.forgetCopy();
                WindowSearch.forget(copy);
                return copy;
            }
        }
        return null;
    }

    private static WindowPage placeIn(WindowPage tab, View view,
                                      String askedWindowId) {
        Window asked = window(askedWindowId);
        Window window = receivingWindow(
                asked != null && viewOf(asked) == view ? asked : null, tab,
                view);
        if (window == null) {
            Window own = newWindow();
            own.setView(view);
            own.tabs().add(tab);
            own.setActiveTab(tab);
            WINDOWS.add(own);
            raise(own.getId());
            changed();
            return tab;
        }
        window.tabs().add(tab);
        if (window.getActiveTab() == null) {
            window.setActiveTab(tab);
        }
        changed();
        return tab;
    }

    public static synchronized boolean showsPage(Window window) {
        return window != null && window.getActiveTab() instanceof OtherPage;
    }

    public static synchronized boolean setPinnedToHud(String windowId,
                                                      boolean pinned) {
        Window window = window(windowId);
        if (window == null || window.isPinnedToHud() == pinned) {
            return false;
        }
        window.setPinnedToHud(pinned);
        changed();
        return true;
    }

    public static synchronized boolean setPinnedToGui(String windowId,
                                                      boolean pinned) {
        Window window = window(windowId);
        if (window == null || window.isPinnedToGui() == pinned) {
            return false;
        }
        window.setPinnedToGui(pinned);
        changed();
        return true;
    }

    public static synchronized List<Window> hudWindows() {
        List<Window> result = new ArrayList<Window>();
        for (Window window : stacked()) {
            if (window.isPinnedToHud()) {
                result.add(window);
            }
        }
        return result;
    }

    public static synchronized boolean isOnHud(WindowPage tab) {
        Window window = windowOf(tab);
        return window != null && window.isPinnedToHud() && staysPut(tab);
    }

    public static synchronized boolean isOnGui(WindowPage tab) {
        Window window = windowOf(tab);
        return window != null && window.isPinnedToGui() && staysPut(tab);
    }

    static boolean staysPut(WindowPage tab) {
        return tab != null && !(tab instanceof OtherPage
                && ((OtherPage)tab).page().opensByGame());
    }

    public static synchronized Window windowOf(WindowPage tab) {
        Window exact = exactWindowOf(tab);
        if (exact != null || tab == null) {
            return exact;
        }
        WindowPage copy = lastUsed(tab);
        return copy == null ? null : exactWindowOf(copy);
    }

    private static Window exactWindowOf(WindowPage tab) {
        if (tab == null) {
            return null;
        }
        for (int index = 0; index < WINDOWS.size(); index++) {
            if (WINDOWS.get(index).contains(tab)) {
                return WINDOWS.get(index);
            }
        }
        return null;
    }

    public static synchronized boolean isOpen(WindowPage tab) {
        return windowOf(tab) != null;
    }

    public static synchronized boolean holds(WindowPage tab) {
        return exactWindowOf(tab) != null;
    }

    public static synchronized WindowPage lastUsed(WindowPage tab) {
        return lastUsedIn(tab, null);
    }

    public static synchronized WindowPage lastUsedIn(WindowPage tab, View view) {
        if (tab == null) {
            return null;
        }
        for (Window window : byRecency()) {
            if (view != null && viewOf(window) != view) {
                continue;
            }
            WindowPage active = window.getActiveTab();
            if (active != null && active.isCopyOf(tab)) {
                return active;
            }
            for (WindowPage held : window.tabs()) {
                if (held.isCopyOf(tab)) {
                    return held;
                }
            }
        }
        return null;
    }

    public static synchronized List<WindowPage> copiesOf(WindowPage tab) {
        List<WindowPage> copies = new ArrayList<WindowPage>();
        if (tab == null) {
            return copies;
        }
        for (Window window : WINDOWS) {
            for (WindowPage held : window.tabs()) {
                if (held.isCopyOf(tab)) {
                    copies.add(held);
                }
            }
        }
        return copies;
    }

    private static WindowPage resolved(WindowPage tab) {
        if (holds(tab)) {
            return tab;
        }
        WindowPage open = lastUsed(tab);
        return open == null ? tab : open;
    }

    public static synchronized List<WindowPage> order() {
        List<WindowPage> result = new ArrayList<WindowPage>();
        for (int index = 0; index < WINDOWS.size(); index++) {
            result.addAll(WINDOWS.get(index).tabs());
        }
        return result;
    }

    public static synchronized boolean isClosable(WindowPage tab) {
        Window window = windowOf(tab);
        return window != null && !window.isLocked();
    }

    public static synchronized boolean close(WindowPage tab) {
        if (!isClosable(tab)) {
            return false;
        }
        WindowPage held = resolved(tab);
        removeTab(exactWindowOf(held), held);
        changed();
        return true;
    }

    public static synchronized boolean closeWindow(String windowId) {
        Window window = window(windowId);
        if (window == null || window.isLocked()) {
            return false;
        }
        window.tabs().clear();
        window.setActiveTab(null);
        dropWindow(window);
        changed();
        return true;
    }

    public interface TabFilter {
        boolean matches(WindowPage tab);
    }

    public static synchronized List<WindowPage> removeTabs(TabFilter filter) {
        List<WindowPage> removed = new ArrayList<WindowPage>();
        Iterator<Window> iterator = WINDOWS.iterator();
        while (iterator.hasNext()) {
            Window window = iterator.next();
            WindowPage active = window.getActiveTab();
            int activeIndex = window.tabs().indexOf(active);
            int before = 0;
            List<WindowPage> taken = new ArrayList<WindowPage>();
            for (int index = 0; index < window.tabs().size(); index++) {
                WindowPage tab = window.tabs().get(index);
                if (filter.matches(tab)) {
                    taken.add(tab);
                    if (index < activeIndex) {
                        before++;
                    }
                }
            }
            if (taken.isEmpty()) {
                continue;
            }
            window.tabs().removeAll(taken);
            removed.addAll(taken);
            if (window.tabs().isEmpty()) {
                iterator.remove();
            } else if (taken.contains(active)) {
                window.setActiveTab(successor(window.tabs(),
                        activeIndex - before));
            }
            settleSplits(window);
        }
        return removed;
    }

    static WindowPage successor(List<WindowPage> tabs, int index) {
        if (tabs.isEmpty()) {
            return null;
        }
        int from = Math.max(0, Math.min(index, tabs.size()));
        for (int right = from; right < tabs.size(); right++) {
            if (WindowView.isShown(tabs.get(right))) {
                return tabs.get(right);
            }
        }
        for (int left = from - 1; left >= 0; left--) {
            if (WindowView.isShown(tabs.get(left))) {
                return tabs.get(left);
            }
        }
        return tabs.get(Math.min(from, tabs.size() - 1));
    }

    private static Window receivingWindow(Window preferred, WindowPage tab) {
        return receivingWindow(preferred, tab, Views.of(tab.category()));
    }

    private static Window receivingWindow(Window preferred, WindowPage tab,
                                          View view) {
        List<WindowPage> candidate = Collections.singletonList(tab);
        boolean asked = preferred != null && WINDOWS.contains(preferred);
        if (asked && takes(preferred, candidate)) {
            return preferred;
        }
        Window kin = null;
        for (Window window : byRecency()) {
            if (window != preferred && viewOf(window) == view) {
                if (kin == null) {
                    kin = window;
                }
                if (takes(window, candidate)) {
                    return window;
                }
            }
        }
        if (!asked && kin == null) {
            return null;
        }
        Window created = newWindow();
        created.setView(view);
        cascadeFrom(created, asked ? preferred : kin);
        WINDOWS.add(created);
        raise(created.getId());
        return created;
    }

    private static boolean takes(Window window,
                                 List<? extends WindowPage> tabs) {
        return !window.isLocked() && hasRoomFor(window, tabs);
    }

    private static boolean hasRoomFor(Window window,
                                      List<? extends WindowPage> tabs) {
        try {
            return TabRow.rowHasRoomFor(
                    net.minecraft.client.Minecraft.getMinecraft(), window,
                    tabs);
        } catch (RuntimeException unavailable) {
            return true;
        } catch (LinkageError unavailable) {
            return true;
        }
    }

    public static synchronized WindowPage openTab(WindowPage tab,
                                                 String preferredWindowId) {
        if (tab == null) {
            return null;
        }
        WindowPage open = lastUsed(tab);
        if (open != null) {
            Window existing = exactWindowOf(open);
            return existing.getTabs().get(existing.getTabs().indexOf(open));
        }
        Window window = receivingWindow(window(preferredWindowId), tab);
        if (window == null) {
            return null;
        }
        window.tabs().add(tab);
        if (window.getActiveTab() == null) {
            window.setActiveTab(tab);
        }
        changed();
        return tab;
    }

    public static synchronized boolean moveTab(WindowPage tab,
                                               String targetWindowId,
                                               int index) {
        return moveTabs(Collections.singletonList(tab), targetWindowId,
                index);
    }

    public static synchronized boolean moveTabs(List<? extends WindowPage> tabs,
                                                String targetWindowId,
                                                int index) {
        return moveTabs(tabs, targetWindowId, index, true);
    }

    public static synchronized boolean moveTabs(List<? extends WindowPage> tabs,
                                                String targetWindowId,
                                                int index, boolean persist) {
        List<WindowPage> moved = sameWindowTabs(tabs);
        Window target = window(targetWindowId);
        if (moved.isEmpty() || target == null || target.isLocked()) {
            return false;
        }
        Window source = windowOf(moved.get(0));
        if (source.isLocked()) {
            return false;
        }
        WindowPage active = source.getActiveTab();
        List<WindowPage> list = source.tabs();
        if (source == target) {
            List<WindowPage> reordered = new ArrayList<WindowPage>(list);
            reordered.removeAll(moved);
            reordered.addAll(Math.max(0,
                    Math.min(reordered.size(), index)), moved);
            if (reordered.equals(list)) {
                return false;
            }
            list.clear();
            list.addAll(reordered);
            source.setActiveTab(active);
            settleSplits(source);
            if (persist) {
                changed();
            }
            return true;
        }
        if (!hasRoomFor(target, moved)) {
            return false;
        }
        int activeIndex = list.indexOf(active);
        int before = countBefore(moved, source, activeIndex);
        List<WindowSplit> carried = splitsWhollyIn(source, moved);
        list.removeAll(moved);
        if (list.isEmpty()) {
            dropWindow(source);
        } else if (active != null && moved.contains(active)) {
            source.setActiveTab(successor(list, activeIndex - before));
        }
        settleSplits(source);
        int to = Math.max(0, Math.min(target.tabs().size(), index));
        target.tabs().addAll(to, moved);
        target.splits().addAll(carried);
        target.setActiveTab(moved.get(moved.size() - 1));
        settleSplits(target);
        if (persist) {
            changed();
        }
        return true;
    }

    private static List<WindowSplit> splitsWhollyIn(Window window, List<WindowPage> tabs) {
        List<WindowSplit> whole = new ArrayList<WindowSplit>();
        for (WindowSplit split : window.splits()) {
            if (tabs.contains(split.first()) && tabs.contains(split.second())) {
                whole.add(split);
            }
        }
        return whole;
    }

    private static void settleSplits(Window window) {
        Set<WindowPage> taken = new HashSet<WindowPage>();
        Iterator<WindowSplit> splits = window.splits().iterator();
        while (splits.hasNext()) {
            WindowSplit split = splits.next();
            if (!window.contains(split.first()) || !window.contains(split.second())
                    || taken.contains(split.first()) || taken.contains(split.second())) {
                splits.remove();
                continue;
            }
            taken.add(split.first());
            taken.add(split.second());
            List<WindowPage> tabs = window.tabs();
            tabs.remove(split.second());
            tabs.add(tabs.indexOf(split.first()) + 1, split.second());
        }
    }

    public static synchronized boolean split(WindowPage first, WindowPage second) {
        first = resolved(first);
        second = resolved(second);
        Window window = exactWindowOf(first);
        Window from = exactWindowOf(second);
        if (window == null || from == null || first.equals(second)
                || window.isLocked() || from.isLocked()
                || window.splitOf(first) != null || from.splitOf(second) != null) {
            return false;
        }
        if (from != window && !moveTabs(Collections.singletonList(second),
                window.getId(), window.tabs().indexOf(first) + 1, false)) {
            return false;
        }
        window.splits().add(new WindowSplit(first, second, false, 0.5D));
        settleSplits(window);
        window.setActiveTab(second);
        changed();
        return true;
    }

    private static Window splitWindow(WindowPage tab, boolean evenLocked) {
        Window window = exactWindowOf(tab);
        return window == null || window.splitOf(tab) == null
                || (window.isLocked() && !evenLocked) ? null : window;
    }

    public static synchronized boolean separate(WindowPage tab) {
        tab = resolved(tab);
        Window window = splitWindow(tab, false);
        if (window == null) {
            return false;
        }
        window.splits().remove(window.splitOf(tab));
        changed();
        return true;
    }

    public static synchronized boolean swapSides(WindowPage tab) {
        tab = resolved(tab);
        Window window = splitWindow(tab, false);
        if (window == null) {
            return false;
        }
        replaceSplit(window, window.splitOf(tab), window.splitOf(tab).swapped());
        changed();
        return true;
    }

    public static synchronized boolean turnSplit(WindowPage tab, boolean stacked) {
        tab = resolved(tab);
        Window window = splitWindow(tab, false);
        if (window == null || window.splitOf(tab).isStacked() == stacked) {
            return false;
        }
        replaceSplit(window, window.splitOf(tab), window.splitOf(tab).turned(stacked));
        changed();
        return true;
    }

    public static synchronized boolean shareSplit(WindowPage tab, double share,
                                                  boolean persist) {
        tab = resolved(tab);
        Window window = splitWindow(tab, true);
        if (window == null) {
            return false;
        }
        replaceSplit(window, window.splitOf(tab), window.splitOf(tab).sharedAt(share));
        if (persist) {
            changed();
        }
        return true;
    }

    private static void replaceSplit(Window window, WindowSplit before, WindowSplit after) {
        int index = window.splits().indexOf(before);
        window.splits().set(index, after);
        settleSplits(window);
    }

    // The window's order, never the caller's, so a group keeps the order it was shown in.
    private static List<WindowPage> sameWindowTabs(
            List<? extends WindowPage> tabs) {
        List<WindowPage> result = new ArrayList<WindowPage>();
        if (tabs == null || tabs.isEmpty()) {
            return result;
        }
        Window window = windowOf(tabs.get(0));
        if (window == null) {
            return result;
        }
        for (WindowPage tab : window.tabs()) {
            if (tabs.contains(tab)) {
                result.add(tab);
            }
        }
        return result.size() == new HashSet<WindowPage>(tabs).size()
                ? result : new ArrayList<WindowPage>();
    }

    public static synchronized Window tearOff(List<? extends WindowPage> tabs,
                                              double offsetX, double offsetY,
                                              int width, double height) {
        List<WindowPage> moved = sameWindowTabs(tabs);
        if (moved.isEmpty()) {
            return null;
        }
        Window source = windowOf(moved.get(0));
        if (source.isLocked()) {
            return null;
        }
        if (source.tabs().size() == moved.size()) {
            source.setOffsets(clampWindowPercent(offsetX),
                    clampWindowPercent(offsetY));
            changed();
            return source;
        }
        Window window = takeOut(source, moved);
        window.setOwnWidth(clampWindowWidth(width));
        window.setOwnHeight(clampWindowHeight(height));
        window.setOffsets(clampWindowPercent(offsetX),
                clampWindowPercent(offsetY));
        changed();
        return window;
    }

    private static Window takeOut(Window source, List<WindowPage> moved) {
        WindowPage active = source.getActiveTab();
        int activeIndex = source.tabs().indexOf(active);
        int before = countBefore(moved, source, activeIndex);
        source.tabs().removeAll(moved);
        if (active != null && moved.contains(active)) {
            source.setActiveTab(successor(source.tabs(),
                    activeIndex - before));
        }
        List<WindowSplit> carried = splitsWhollyIn(source, moved);
        settleSplits(source);
        Window window = newWindow();
        window.setView(viewOf(source));
        window.tabs().addAll(moved);
        window.splits().addAll(carried);
        window.setActiveTab(moved.get(moved.size() - 1));
        settleSplits(window);
        WINDOWS.add(window);
        return window;
    }

    public static synchronized boolean setActiveTab(WindowPage tab) {
        tab = resolved(tab);
        Window window = exactWindowOf(tab);
        if (window == null || tab.equals(window.getActiveTab())) {
            return false;
        }
        window.setActiveTab(tab);
        changed();
        return true;
    }

    private static void removeTab(Window window, WindowPage tab) {
        int index = window.tabs().indexOf(tab);
        window.tabs().remove(tab);
        if (window.tabs().isEmpty()) {
            dropWindow(window);
            return;
        }
        if (tab.equals(window.getActiveTab())) {
            window.setActiveTab(successor(window.tabs(), index));
        }
        settleSplits(window);
    }

    private static int countBefore(List<WindowPage> moved, Window window,
                                   int index) {
        int count = 0;
        for (int at = 0; at < index && at < window.tabs().size(); at++) {
            if (moved.contains(window.tabs().get(at))) {
                count++;
            }
        }
        return count;
    }

    static synchronized void load(List<WindowSpec> specs) {
        WINDOWS.clear();
        STACK.clear();
        Set<WindowPage> placed = new HashSet<WindowPage>();
        int highestNumber = 0;
        if (specs != null) {
            for (WindowSpec spec : specs) {
                if (spec != null) {
                    highestNumber = Math.max(highestNumber,
                            windowNumber(spec.id));
                }
            }
        }
        nextWindowNumber = highestNumber + 1;
        if (specs != null) {
            for (WindowSpec spec : specs) {
                if (spec == null) {
                    continue;
                }
                String id = spec.id;
                if (!isWindowId(id) || window(id) != null) {
                    continue;
                }
                Window window = new Window(id);
                for (WindowPage tab : spec.tabs) {
                    if (tab != null && tab.isKeptInLayout()
                            && placed.add(tab)) {
                        window.tabs().add(tab);
                    }
                }
                if (window.tabs().isEmpty()) {
                    continue;
                }
                window.setActiveTab(spec.activeTab);
                window.setView(spec.view != null ? spec.view
                        : Views.of(window.getActiveTab().category()));
                window.setOffsets(clampWindowPercent(spec.offsetX),
                        clampWindowPercent(spec.offsetY));
                window.setLocked(spec.locked);
                window.setPinnedToHud(spec.pinnedToHud);
                window.setPinnedToGui(spec.pinnedToGui);
                window.setFill(spec.fill);
                window.setOwnHeight(clampWindowHeight(spec.height));
                window.setOwnWidth(clampWindowWidth(spec.width));
                window.splits().addAll(spec.splits);
                settleSplits(window);
                WINDOWS.add(window);
            }
        }
    }

    static synchronized List<WindowSpec> describe() {
        List<WindowSpec> result = new ArrayList<WindowSpec>(WINDOWS.size());
        for (Window window : WINDOWS) {
            List<WindowPage> tabs = new ArrayList<WindowPage>();
            for (WindowPage tab : window.tabs()) {
                if (tab.isKeptInLayout()) {
                    tabs.add(tab);
                }
            }
            if (tabs.isEmpty()) {
                continue;
            }
            WindowPage active = window.getActiveTab();
            List<WindowSplit> splits = new ArrayList<WindowSplit>();
            for (WindowSplit split : window.splits()) {
                if (tabs.contains(split.first()) && tabs.contains(split.second())) {
                    splits.add(split);
                }
            }
            result.add(new WindowSpec(window.getId(), tabs,
                    active != null && active.isKeptInLayout() ? active : null,
                    window.isLocked(),
                    window.isPinnedToHud(), window.isPinnedToGui(),
                    viewOf(window), window.getOffsetX(),
                    window.getOffsetY(), window.getOwnHeight(),
                    window.getOwnWidth(), window.getFill(), splits));
        }
        return result;
    }

    public static final class WindowSpec {
        final String id;
        final List<WindowPage> tabs;
        final WindowPage activeTab;
        final boolean locked;
        final boolean pinnedToHud;
        final boolean pinnedToGui;
        final View view;
        final double offsetX;
        final double offsetY;
        final double height;
        final int width;
        final Window.ScreenFill fill;
        final List<WindowSplit> splits;

        public WindowSpec(String id, List<? extends WindowPage> tabs,
                          WindowPage activeTab, boolean locked,
                          boolean pinnedToHud,
                          boolean pinnedToGui, View view, double offsetX,
                          double offsetY,
                          double height, int width, Window.ScreenFill fill,
                          List<WindowSplit> splits) {
            this.id = id;
            List<WindowPage> kept = new ArrayList<WindowPage>();
            if (tabs != null) {
                for (WindowPage tab : tabs) {
                    if (tab != null) {
                        kept.add(tab);
                    }
                }
            }
            this.tabs = kept;
            this.activeTab = activeTab;
            this.locked = locked;
            this.pinnedToHud = pinnedToHud;
            this.pinnedToGui = pinnedToGui;
            this.view = view;
            this.offsetX = offsetX;
            this.offsetY = offsetY;
            this.height = clampWindowHeight(height);
            this.width = clampWindowWidth(width);
            this.fill = fill == null ? Window.ScreenFill.NONE : fill;
            this.splits = splits == null ? new ArrayList<WindowSplit>()
                    : new ArrayList<WindowSplit>(splits);
        }
    }

    public static synchronized boolean addTab(String windowId, WindowPage tab) {
        Window window = window(windowId);
        if (tab == null || window == null || window.isLocked()
                || holds(tab)) {
            return false;
        }
        window.tabs().add(tab);
        window.setActiveTab(tab);
        settleSplits(window);
        changed();
        return true;
    }

    public static synchronized void appendTabs(Window window,
                                               List<? extends WindowPage> tabs) {
        if (window == null || tabs == null || !WINDOWS.contains(window)) {
            return;
        }
        for (WindowPage tab : tabs) {
            if (tab != null && !holds(tab)) {
                window.tabs().add(tab);
            }
        }
    }

    public static synchronized boolean setWindowWidth(String windowId,
                                                      int width,
                                                      boolean persist) {
        Window window = window(windowId);
        if (window == null) {
            return false;
        }
        window.setOwnWidth(clampWindowWidth(width));
        if (persist) {
            changed();
        }
        return true;
    }

    static int clampWindowWidth(int width) {
        if (width <= 0) {
            return 0;
        }
        return Math.max(MIN_WINDOW_SIZE, Math.min(MAX_WINDOW_SIZE, width));
    }

    public static synchronized List<Window> windows() {
        return WINDOWS_VIEW;
    }

    public static synchronized List<Window> stacked() {
        List<Window> result = new ArrayList<Window>(WINDOWS.size());
        for (int index = 0; index < WINDOWS.size(); index++) {
            if (!STACK.contains(WINDOWS.get(index).getId())) {
                result.add(WINDOWS.get(index));
            }
        }
        for (int index = 0; index < STACK.size(); index++) {
            Window window = window(STACK.get(index));
            if (window != null) {
                result.add(window);
            }
        }
        return result;
    }

    public static synchronized void lower(String windowId) {
        if (window(windowId) == null) {
            return;
        }
        List<Window> order = stacked();
        STACK.clear();
        for (int index = 0; index < order.size(); index++) {
            String id = order.get(index).getId();
            if (!id.equals(windowId)) {
                STACK.add(id);
            }
        }
        STACK.add(0, windowId);
    }

    public static synchronized void raise(String windowId) {
        Window raised = window(windowId);
        if (raised == null) {
            return;
        }
        STACK.remove(windowId);
        STACK.add(windowId);
        Iterator<String> iterator = STACK.iterator();
        while (iterator.hasNext()) {
            if (window(iterator.next()) == null) {
                iterator.remove();
            }
        }
    }

    public static synchronized boolean isEmpty() {
        return WINDOWS.isEmpty();
    }

    public static synchronized Window window(String id) {
        for (int index = 0; index < WINDOWS.size(); index++) {
            if (WINDOWS.get(index).getId().equals(id)) {
                return WINDOWS.get(index);
            }
        }
        return null;
    }

    private static List<Window> byRecency() {
        List<Window> result = new ArrayList<Window>(WINDOWS.size());
        for (int index = STACK.size() - 1; index >= 0; index--) {
            Window window = window(STACK.get(index));
            if (window != null) {
                result.add(window);
            }
        }
        for (int index = 0; index < WINDOWS.size(); index++) {
            if (!STACK.contains(WINDOWS.get(index).getId())) {
                result.add(WINDOWS.get(index));
            }
        }
        return result;
    }

    public static synchronized boolean setLocked(String windowId,
                                                 boolean locked) {
        Window window = window(windowId);
        if (window == null || window.isLocked() == locked) {
            return false;
        }
        window.setLocked(locked);
        changed();
        return true;
    }

    public static synchronized boolean resetWindow(String windowId) {
        Window window = window(windowId);
        if (window == null || window.isLocked()) {
            return false;
        }
        window.setOwnWidth(0);
        window.setOwnHeight(0.0D);
        window.setFill(ViewDefaults.placeOf(viewOf(window)));
        window.setPinnedToHud(false);
        window.setPinnedToGui(false);
        window.splits().clear();
        window.setLocked(true);
        changed();
        return true;
    }

    public static void takeFill(Window window, Window.ScreenFill fill) {
        if (window == null) {
            return;
        }
        raise(window.getId());
        setFill(window.getId(), fill, true);
    }

    public static synchronized boolean setFill(String windowId,
                                               Window.ScreenFill fill,
                                               boolean persist) {
        Window window = window(windowId);
        Window.ScreenFill wanted = fill == null
                ? Window.ScreenFill.NONE : fill;
        if (window == null || window.getFill().equals(wanted)) {
            return false;
        }
        window.setFill(wanted);
        if (persist) {
            changed();
        }
        return true;
    }

    public static synchronized boolean setPosition(String windowId,
                                                   double offsetX,
                                                   double offsetY,
                                                   boolean persist) {
        Window window = window(windowId);
        if (window == null) {
            return false;
        }
        window.setOffsets(clampWindowPercent(offsetX),
                clampWindowPercent(offsetY));
        if (persist) {
            changed();
        }
        return true;
    }

    public static synchronized boolean setWindowHeight(String windowId,
                                                       double height,
                                                       boolean persist) {
        Window window = window(windowId);
        if (window == null) {
            return false;
        }
        window.setOwnHeight(clampWindowHeight(height));
        if (persist) {
            changed();
        }
        return true;
    }

    static double clampWindowHeight(double height) {
        if (!(height > 0.0D)) {
            return 0.0D;
        }
        return Math.max(MIN_WINDOW_SIZE, Math.min(MAX_WINDOW_SIZE, height));
    }

    public static synchronized void persist() {
        changed();
    }

    private static Window newWindow() {
        Window window = new Window(ID_PREFIX + nextWindowNumber++);
        window.setOffsets(50.0D, 50.0D);
        return window;
    }

    private static void cascadeFrom(Window created, Window reference) {
        if (reference == null) {
            return;
        }
        net.minecraft.client.Minecraft minecraft = clientMinecraft();
        int screenWidth = HEADLESS_SCREEN_WIDTH;
        int screenHeight = HEADLESS_SCREEN_HEIGHT;
        if (minecraft != null) {
            try {
                net.minecraft.client.gui.ScaledResolution resolution =
                        new net.minecraft.client.gui.ScaledResolution(minecraft,
                                minecraft.displayWidth, minecraft.displayHeight);
                screenWidth = resolution.getScaledWidth();
                screenHeight = resolution.getScaledHeight();
            } catch (RuntimeException unavailable) {
                minecraft = null;
            }
        }
        WindowPlacement.Box from = WindowPlacement.restingBounds(
                reference, minecraft, screenWidth, screenHeight);
        created.setOwnWidth(clampWindowWidth(from.width));
        created.setOwnHeight(clampWindowHeight(from.height));
        int width = WindowPlacement.windowWidth(created, minecraft);
        double height = WindowPlacement.currentHeight(created, minecraft);
        WindowCascade.Corner corner = WindowCascade.place(
                from.x, from.y, width, height, screenWidth, screenHeight,
                WindowPlacement.EDGE_MARGIN, WindowCascade.STEP);
        double baseline = WindowPlacement.baselineForRowTop(
                created, minecraft, corner.y);
        created.setOffsets(
                clampWindowPercent(WindowPlacement.windowPercentX(
                        created, corner.x, minecraft, screenWidth)),
                clampWindowPercent(WindowPlacement.windowPercentY(
                        created, baseline, minecraft, screenHeight)));
    }

    private static net.minecraft.client.Minecraft clientMinecraft() {
        try {
            return net.minecraft.client.Minecraft.getMinecraft();
        } catch (RuntimeException unavailable) {
            return null;
        } catch (LinkageError unavailable) {
            return null;
        }
    }

    private static void dropWindow(Window window) {
        WINDOWS.remove(window);
    }

    private static void changed() {
        Runnable listener = changeListener;
        if (listener != null) {
            listener.run();
        }
    }

    static boolean isWindowId(String id) {
        return windowNumber(id) > 0;
    }

    private static int windowNumber(String id) {
        if (id == null || !id.startsWith(ID_PREFIX)
                || id.length() <= ID_PREFIX.length()
                || id.length() > ID_PREFIX.length() + 6) {
            return -1;
        }
        try {
            int number = Integer.parseInt(id.substring(ID_PREFIX.length()));
            return number > 0 ? number : -1;
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    static double clampWindowPercent(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return 0.0D;
        }
        return Math.max(-100.0D, Math.min(200.0D, value));
    }

}
