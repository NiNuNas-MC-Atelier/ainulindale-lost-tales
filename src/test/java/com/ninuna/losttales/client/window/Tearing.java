package com.ninuna.losttales.client.window;

import java.util.Collections;
import java.util.List;

public final class Tearing {
    public static final int WIDTH = 300;
    public static final double HEIGHT = 200.0D;

    private Tearing() {}

    public static Window off(WindowPage tab, double x, double y) {
        return off(Collections.singletonList(tab), x, y);
    }

    public static Window off(List<? extends WindowPage> tabs, double x,
                             double y) {
        return WindowLayout.tearOff(tabs, x, y, WIDTH, HEIGHT);
    }
}
