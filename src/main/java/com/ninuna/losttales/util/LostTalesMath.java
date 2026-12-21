package com.ninuna.losttales.util;

public final class LostTalesMath {

    private LostTalesMath() {}

    // Held at Long#MAX_VALUE instead of overflowing, so a deadline never wraps into the past.
    public static long saturatingAdd(long left, long right) {
        if (right > 0L && left > Long.MAX_VALUE - right) {
            return Long.MAX_VALUE;
        }
        return left + right;
    }
}
