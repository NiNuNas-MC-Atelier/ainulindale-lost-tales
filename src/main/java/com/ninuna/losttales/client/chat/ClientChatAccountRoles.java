package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatAccountRole;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;

public final class ClientChatAccountRoles {
    private static final int MAX_REMEMBERED = 256;
    private static final LinkedHashMap<String, Integer> ROLES =
            new LinkedHashMap<String, Integer>();

    private ClientChatAccountRoles() {}

    public static synchronized void remember(String name, int mask) {
        if (name == null || name.trim().length() == 0
                || !ChatAccountRole.isValidMask(mask)) {
            return;
        }
        ROLES.put(name.trim().toLowerCase(Locale.ROOT),
                Integer.valueOf(mask));
        while (ROLES.size() > MAX_REMEMBERED) {
            Iterator<String> oldest = ROLES.keySet().iterator();
            oldest.next();
            oldest.remove();
        }
    }

    public static synchronized int rolesOf(String name) {
        Integer mask = name == null ? null
                : ROLES.get(name.trim().toLowerCase(Locale.ROOT));
        return mask == null ? 0 : mask.intValue();
    }

    public static synchronized int colorOf(String name) {
        ChatAccountRole primary = ChatAccountRole.primary(rolesOf(name));
        return primary.isNone() ? -1 : primary.getColor();
    }

    public static synchronized void clear() {
        ROLES.clear();
    }
}
