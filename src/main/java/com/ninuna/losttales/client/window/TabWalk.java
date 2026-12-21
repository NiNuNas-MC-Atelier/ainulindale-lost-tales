package com.ninuna.losttales.client.window;

import java.util.ArrayList;
import java.util.List;

final class TabWalk {
    private TabWalk() {}

    static List<WindowPage> everyTab(List<Window> windows) {
        List<WindowPage> order = new ArrayList<WindowPage>();
        for (Window window : windows) {
            List<WindowPage> shown = WindowFrame.visibleTabs(window);
            WindowPage front = WindowFrame.activeTab(window, shown);
            for (WindowPage tab : shown) {
                if (isStop(window, tab, front)) {
                    order.add(tab);
                }
            }
        }
        return order;
    }

    private static boolean isStop(Window window, WindowPage tab, WindowPage front) {
        WindowSplit split = window.splitOf(tab);
        if (split == null || !WindowDrawing.shows(split, tab)) {
            return true;
        }
        return split.holds(front) ? tab.equals(front) : tab.equals(split.first());
    }

    static WindowPage step(List<WindowPage> order, WindowPage from, int step) {
        if (order.isEmpty()) {
            return null;
        }
        int at = order.indexOf(from);
        if (at < 0) {
            return order.get(step >= 0 ? 0 : order.size() - 1);
        }
        int size = order.size();
        return order.get(((at + step) % size + size) % size);
    }

    static WindowPage ordinal(List<WindowPage> row, int ordinal) {
        if (ordinal < 1 || row.isEmpty()) {
            return null;
        }
        int index = ordinal >= 9 ? row.size() - 1 : ordinal - 1;
        return index < row.size() ? row.get(index) : null;
    }
}
