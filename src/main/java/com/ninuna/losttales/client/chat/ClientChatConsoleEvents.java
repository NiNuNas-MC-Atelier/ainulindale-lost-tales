package com.ninuna.losttales.client.chat;

import java.util.Iterator;
import java.util.LinkedHashSet;

final class ClientChatConsoleEvents {
    private static final int MAX_REMEMBERED = 1024;
    private static final LinkedHashSet<Long> SHOWN = new LinkedHashSet<Long>();

    private ClientChatConsoleEvents() {}

    static synchronized boolean noteShown(long eventId) {
        if (!SHOWN.add(Long.valueOf(eventId))) {
            return false;
        }
        while (SHOWN.size() > MAX_REMEMBERED) {
            Iterator<Long> oldest = SHOWN.iterator();
            oldest.next();
            oldest.remove();
        }
        return true;
    }

    static synchronized void clear() {
        SHOWN.clear();
    }
}
