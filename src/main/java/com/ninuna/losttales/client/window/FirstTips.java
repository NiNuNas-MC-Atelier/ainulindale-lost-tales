package com.ninuna.losttales.client.window;

public final class FirstTips {
    public enum Tip {
        LOCK("lock"),
        PLUS("plus"),
        IDENTITY("identity"),
        SWITCHER("switcher");

        public final String id;

        Tip(String id) {
            this.id = id;
        }
    }

    static final String LINE = "tips";
    private static final String SEEN = "seen=";

    private static int seen;
    private static boolean showing;

    private FirstTips() {}

    static synchronized void load(int gone) {
        seen = Math.max(0, Math.min(Tip.values().length, gone));
        showing = false;
    }

    static synchronized int seen() {
        return seen;
    }

    public static synchronized Tip current() {
        return showing && seen < Tip.values().length
                ? Tip.values()[seen] : null;
    }

    static synchronized void chatOpened() {
        showing = seen < Tip.values().length;
    }

    static synchronized void screenClosed() {
        showing = false;
    }

    static boolean dismiss() {
        String line;
        synchronized (FirstTips.class) {
            if (current() == null) {
                return false;
            }
            seen++;
            if (seen >= Tip.values().length) {
                showing = false;
            }
            line = describe();
        }
        WindowLayoutStore.saveLine(LINE, line);
        return true;
    }

    static synchronized String describe() {
        return LINE + " " + SEEN + seen;
    }

    static int read(String[] parts) {
        if (parts.length != 2 || !LINE.equals(parts[0])
                || !parts[1].startsWith(SEEN)) {
            return -1;
        }
        try {
            return Integer.parseInt(parts[1].substring(SEEN.length()));
        } catch (NumberFormatException unreadable) {
            return -1;
        }
    }
}
