package com.ninuna.losttales.util;

import java.util.Locale;

public final class LostTalesIdentifiers {

    private LostTalesIdentifiers() {}

    public static String normalize(String id) {
        return id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
    }
}
