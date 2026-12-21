package com.ninuna.losttales.client.window;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

public final class Borderless {
    private static final Map<String, WindowPage> FILLED =
            new LinkedHashMap<String, WindowPage>();

    private Borderless() {}

    public static synchronized boolean enter(Window window) {
        WindowPage front = window == null ? null : window.getActiveTab();
        if (front == null) {
            return false;
        }
        FILLED.put(window.getId(), front);
        return true;
    }

    public static synchronized boolean leave(Window window) {
        return window != null && FILLED.remove(window.getId()) != null;
    }

    public static synchronized void leaveAll() {
        FILLED.clear();
    }

    public static synchronized boolean isOn(Window window) {
        return window != null && FILLED.containsKey(window.getId());
    }

    public static Window.ScreenFill fillOf(Window window) {
        return isOn(window) || WindowView.inPinnedPass()
                ? Window.ScreenFill.CONTENT : window.getFill();
    }

    static synchronized void follow() {
        Iterator<Map.Entry<String, WindowPage>> each =
                FILLED.entrySet().iterator();
        while (each.hasNext()) {
            Map.Entry<String, WindowPage> entry = each.next();
            Window window = WindowLayout.window(entry.getKey());
            if (window == null
                    || !entry.getValue().equals(window.getActiveTab())) {
                each.remove();
            }
        }
    }
}
