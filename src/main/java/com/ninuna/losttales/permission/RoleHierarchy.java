package com.ninuna.losttales.permission;

import com.ninuna.losttales.chat.ChatAccountRole;
import com.ninuna.losttales.chat.ChatRoleCatalog;

public final class RoleHierarchy {

    public static final int ABOVE_EVERY_ROLE = Integer.MIN_VALUE;
    public static final int BELOW_EVERY_ROLE = Integer.MAX_VALUE;

    private RoleHierarchy() {}

    public static ChatAccountRole highestOf(int roleMask, ChatRoleCatalog catalog) {
        if (roleMask == 0 || catalog == null) {
            return null;
        }
        for (ChatAccountRole role : catalog.roles()) {
            if (!role.isLocked() && (roleMask & role.bit()) != 0) {
                return role;
            }
        }
        return null;
    }

    public static int placeOf(int roleMask, ChatRoleCatalog catalog) {
        ChatAccountRole highest = highestOf(roleMask, catalog);
        return highest == null ? BELOW_EVERY_ROLE : highest.getRank();
    }

    public static boolean manages(int place, int rank) {
        return place != BELOW_EVERY_ROLE && rank > place;
    }
}
