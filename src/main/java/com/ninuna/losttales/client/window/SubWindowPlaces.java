package com.ninuna.losttales.client.window;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SubWindowPlaces {
    static final int MAX_SIZE = 4096;
    static final double MAX_DISTANCE = 4096.0D;

    static final class Placement {
        final boolean fromRight;
        final boolean fromBottom;
        final double dx;
        final double dy;
        final int width;
        final int height;

        Placement(boolean fromRight, boolean fromBottom, double dx, double dy,
                  int width, int height) {
            this.fromRight = fromRight;
            this.fromBottom = fromBottom;
            this.dx = clampDistance(dx);
            this.dy = clampDistance(dy);
            boolean sized = width > 0 && height > 0;
            this.width = sized ? Math.min(MAX_SIZE, width) : 0;
            this.height = sized ? Math.min(MAX_SIZE, height) : 0;
        }

        boolean isSized() {
            return this.width > 0;
        }

        double x(double roomWidth, int width) {
            return this.fromRight ? roomWidth - width - this.dx : this.dx;
        }

        double y(double roomHeight, int height) {
            return this.fromBottom ? roomHeight - height - this.dy : this.dy;
        }

        String corner() {
            return (this.fromBottom ? "b" : "t") + (this.fromRight ? "r" : "l");
        }
    }

    public static final class Reopening {
        public final SubWindowKind kind;
        final String key;
        public final Object state;
        final String parentId;
        final double x;
        final double y;
        final int width;
        final int height;
        final boolean sized;
        final double homeX;
        final double homeY;
        final int homeWidth;
        final int homeHeight;

        Reopening(SubWindowKind kind, String key, Object state,
                  String parentId, double x, double y, int width, int height,
                  boolean sized, double homeX, double homeY, int homeWidth,
                  int homeHeight) {
            this.kind = kind;
            this.key = key;
            this.state = state;
            this.parentId = parentId;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.sized = sized;
            this.homeX = homeX;
            this.homeY = homeY;
            this.homeWidth = homeWidth;
            this.homeHeight = homeHeight;
        }
    }

    private static final Map<SubWindowKind, Placement> PLACED =
            new HashMap<SubWindowKind, Placement>();
    private static final List<Reopening> OPEN_AT_CLOSE =
            new ArrayList<Reopening>();

    private SubWindowPlaces() {}

    static synchronized Placement of(SubWindowKind kind) {
        return PLACED.get(kind);
    }

    static void remember(SubWindowKind kind, double x, double y,
                         int width, int height, boolean sized,
                         double roomWidth, double roomHeight) {
        synchronized (SubWindowPlaces.class) {
            PLACED.put(kind, placementOf(x, y, width, height, sized,
                    roomWidth, roomHeight));
        }
        WindowLayout.persist();
    }

    static void forget(SubWindowKind kind) {
        boolean forgot;
        synchronized (SubWindowPlaces.class) {
            forgot = PLACED.remove(kind) != null;
        }
        if (forgot) {
            WindowLayout.persist();
        }
    }

    static Placement placementOf(double x, double y, int width, int height,
                                 boolean sized, double roomWidth,
                                 double roomHeight) {
        boolean fromRight = x + width / 2.0D > roomWidth / 2.0D;
        boolean fromBottom = y + height / 2.0D > roomHeight / 2.0D;
        return new Placement(fromRight, fromBottom,
                fromRight ? roomWidth - width - x : x,
                fromBottom ? roomHeight - height - y : y,
                sized ? width : 0, sized ? height : 0);
    }

    static synchronized void load(Map<SubWindowKind, Placement> placed) {
        PLACED.clear();
        if (placed != null) {
            PLACED.putAll(placed);
        }
    }

    static synchronized Map<SubWindowKind, Placement> all() {
        Map<SubWindowKind, Placement> all =
                new LinkedHashMap<SubWindowKind, Placement>();
        for (SubWindowKind kind : SubWindowKind.all()) {
            Placement placement = PLACED.get(kind);
            if (placement != null) {
                all.put(kind, placement);
            }
        }
        return Collections.unmodifiableMap(all);
    }

    public static synchronized void rememberOpen(List<Reopening> windows) {
        OPEN_AT_CLOSE.clear();
        OPEN_AT_CLOSE.addAll(windows);
    }

    public static synchronized List<Reopening> openAtClose() {
        return new ArrayList<Reopening>(OPEN_AT_CLOSE);
    }

    public static synchronized void forgetOpen() {
        OPEN_AT_CLOSE.clear();
    }

    private static double clampDistance(double value) {
        return Double.isNaN(value) ? 0.0D
                : Math.max(-MAX_DISTANCE, Math.min(MAX_DISTANCE, value));
    }
}
