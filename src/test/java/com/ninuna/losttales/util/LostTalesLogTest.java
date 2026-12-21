package com.ninuna.losttales.util;

import org.junit.Test;

public final class LostTalesLogTest {

    @Test
    public void aWarningOutsideAGameIsDroppedQuietly() {
        LostTalesLog.warning("Fellowship data uses unsupported version %d, so it stays read-only",
                Integer.valueOf(3));
        LostTalesLog.warning("No arguments at all");
        LostTalesLog.warning("A null argument: %s", (Object) null);
        LostTalesLog.warning("Null arguments", (Object[]) null);
    }
}
