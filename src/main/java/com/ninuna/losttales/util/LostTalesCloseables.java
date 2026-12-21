package com.ninuna.losttales.util;

import java.io.Closeable;
import java.io.IOException;

public final class LostTalesCloseables {

    private LostTalesCloseables() {}

    public static void closeQuietly(Closeable closeable) {
        if (closeable == null) {
            return;
        }
        try {
            closeable.close();
        } catch (IOException ignored) {
            // Nothing left to do with it.
        }
    }
}
